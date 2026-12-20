const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validListing(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    creatorUid: uid,
    creatorName: "Asha",
    type: "OFFER",
    title: "15-min DigiLocker & UPI setup",
    description: "Learn how to store IDs safely and make your first UPI payment.",
    category: "DIGITAL",
    durationMinutes: 15,
    area: "Jayanagar",
    visibility: "COMMUNITY",
    sample: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write skillListings or communityMetrics", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("skillListings").where("visibility", "==", "COMMUNITY").get()
  );
  await assertFails(
    unauthDb.collection("skillListings").doc("post_1").set(validListing(ALICE_UID))
  );
  await assertFails(unauthDb.collection("communityMetrics").doc("global").get());
});

test("Signed-in user can create, query, update, and delete own skillListing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("skillListings").doc("post_1");

  await assertSucceeds(docRef.set(validListing(ALICE_UID)));

  // Aligned client query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("skillListings").where("visibility", "==", "COMMUNITY").get()
  );
  await assertFails(aliceDb.collection("skillListings").get());

  // Valid partial update succeeds
  await assertSucceeds(
    docRef.update({
      title: "20-min DigiLocker & UPI setup",
      durationMinutes: 20,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    docRef.update({
      verified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' key on create
  await assertFails(
    aliceDb.collection("skillListings").doc("post_2").set(
      validListing(ALICE_UID, { id: "post_2" })
    )
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("skillListings").doc("post_future").set(
      validListing(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Reject invalid category
  await assertFails(
    aliceDb.collection("skillListings").doc("post_bad_cat").set(
      validListing(ALICE_UID, { category: "INVALID" })
    )
  );

  // Own delete succeeds
  await assertSucceeds(docRef.delete());
});

test("Cross-user can read community listing but cannot edit or delete another user's post", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("skillListings").doc("alice_post").set(validListing(ALICE_UID))
  );

  await assertSucceeds(bobDb.collection("skillListings").doc("alice_post").get());
  await assertFails(
    bobDb.collection("skillListings").doc("alice_post").set(validListing(ALICE_UID))
  );
  await assertFails(
    bobDb.collection("skillListings").doc("alice_post").update({
      title: "Hijacked title",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("skillListings").doc("alice_post").delete());
});

test("Community metrics enforce bounded +1 monotonic increments and reject tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const metricsRef = aliceDb.collection("communityMetrics").doc("global");

  // Reject creating arbitrary doc ID
  await assertFails(
    aliceDb.collection("communityMetrics").doc("other").set({
      scope: "COMMUNITY",
      skillsShared: 1,
      formsSimplified: 0,
      businessesHelped: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid initial create
  await assertSucceeds(
    metricsRef.set({
      scope: "COMMUNITY",
      skillsShared: 1,
      formsSimplified: 0,
      businessesHelped: 0,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Valid +1 increment
  await assertSucceeds(
    metricsRef.update({
      formsSimplified: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject jump > +1
  await assertFails(
    metricsRef.update({
      businessesHelped: 50,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject decrement / reset
  await assertFails(
    metricsRef.update({
      skillsShared: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject delete
  await assertFails(metricsRef.delete());
});
