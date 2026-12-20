package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val COLLECTION_LISTINGS = "skillListings"
private const val COLLECTION_METRICS = "communityMetrics"
private const val DOC_GLOBAL_METRICS = "global"

class CommunityRepository(private val db: FirebaseFirestore) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun currentDisplayName(): String {
        val raw = auth.currentUser?.displayName?.trim().orEmpty()
        return if (raw.isNotEmpty()) raw.take(80) else "Neighbor"
    }

    fun observeListings(): Flow<List<SkillListing>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(COLLECTION_LISTINGS)
                .whereEqualTo("visibility", "COMMUNITY")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            doc.toObject(
                                SkillListing::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, COLLECTION_LISTINGS)
                    }
                    throw error
                }
        )
    }

    fun observeMetrics(): Flow<CommunityMetrics> = flow {
        val uid = requireUserId()
        val path = "$COLLECTION_METRICS/$DOC_GLOBAL_METRICS"
        emitAll(
            db.collection(COLLECTION_METRICS)
                .document(DOC_GLOBAL_METRICS)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        CommunityMetrics()
                    } else {
                        val data = snapshot.data
                        CommunityMetrics(
                            id = snapshot.id,
                            scope = data?.get("scope") as? String ?: "COMMUNITY",
                            skillsShared = (data?.get("skillsShared") as? Number)?.toLong() ?: 0L,
                            formsSimplified = (data?.get("formsSimplified") as? Number)?.toLong() ?: 0L,
                            businessesHelped = (data?.get("businessesHelped") as? Number)?.toLong() ?: 0L,
                            updatedAt = snapshot.getTimestamp(
                                "updatedAt",
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addListing(
        type: ListingType,
        title: String,
        description: String,
        category: SkillCategory,
        durationMinutes: Int,
        area: String
    ): Result<Unit> {
        var docPath = COLLECTION_LISTINGS
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanDesc = description.trim().take(600)
            val cleanArea = area.trim().take(80)
            require(cleanTitle.length >= 3) { "Title must be at least 3 characters." }
            require(cleanDesc.length >= 5) { "Description must be at least 5 characters." }
            require(cleanArea.length >= 2) { "Area must be at least 2 characters." }
            require(durationMinutes in 5..180) { "Duration must be between 5 and 180 minutes." }

            val docRef = db.collection(COLLECTION_LISTINGS).document()
            docPath = docRef.path
            val payload = mapOf(
                "creatorUid" to uid,
                "creatorName" to currentDisplayName(),
                "type" to type.raw,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to category.raw,
                "durationMinutes" to durationMinutes,
                "area" to cleanArea,
                "visibility" to "COMMUNITY",
                "sample" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            incrementMetric(MetricField.SKILLS_SHARED)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteListing(listingId: String): Result<Unit> {
        val docPath = "$COLLECTION_LISTINGS/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "Invalid listing ID." }
            db.collection(COLLECTION_LISTINGS).document(listingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    enum class MetricField(val fieldName: String) {
        SKILLS_SHARED("skillsShared"),
        FORMS_SIMPLIFIED("formsSimplified"),
        BUSINESSES_HELPED("businessesHelped")
    }

    suspend fun incrementMetric(metric: MetricField): Result<Unit> {
        val docPath = "$COLLECTION_METRICS/$DOC_GLOBAL_METRICS"
        return try {
            requireUserId()
            val ref = db.collection(COLLECTION_METRICS).document(DOC_GLOBAL_METRICS)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                if (!snapshot.exists()) {
                    transaction.set(
                        ref,
                        mapOf(
                            "scope" to "COMMUNITY",
                            "skillsShared" to if (metric == MetricField.SKILLS_SHARED) 1L else 0L,
                            "formsSimplified" to if (metric == MetricField.FORMS_SIMPLIFIED) 1L else 0L,
                            "businessesHelped" to if (metric == MetricField.BUSINESSES_HELPED) 1L else 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.update(
                        ref,
                        mapOf(
                            metric.fieldName to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterListingsIfEmpty(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val starters = listOf(
                StarterSeed(
                    docId = "sample_digilocker_upi",
                    creatorName = "Karthik (College Student)",
                    type = ListingType.OFFER,
                    title = "15-min DigiLocker & UPI setup",
                    description = "Hands-on help storing Aadhaar/certificates in DigiLocker and making safe UPI payments without confusion.",
                    category = SkillCategory.DIGITAL,
                    durationMinutes = 15,
                    area = "Community Library Hall"
                ),
                StarterSeed(
                    docId = "sample_budgeting_excel",
                    creatorName = "Meenakshi (Retired Teacher)",
                    type = ListingType.OFFER,
                    title = "Basic household budgeting & Excel",
                    description = "Track daily expenses, monthly savings goals, and simple shop ledgers using easy phone spreadsheet formulas.",
                    category = SkillCategory.FINANCE,
                    durationMinutes = 30,
                    area = "Ward 4 Park Gazebo"
                ),
                StarterSeed(
                    docId = "sample_stitching_basics",
                    creatorName = "Ravi (Local Tailor)",
                    type = ListingType.OFFER,
                    title = "Basic stitching measurements",
                    description = "Learn how to take accurate blouse, kurta, and alteration measurements and avoid common fabric cutting mistakes.",
                    category = SkillCategory.CRAFT,
                    durationMinutes = 25,
                    area = "Main Bazaar Corner"
                ),
                StarterSeed(
                    docId = "sample_phone_scam_safety",
                    creatorName = "Ananya (Volunteer)",
                    type = ListingType.OFFER,
                    title = "Spotting fake calls & OTP scams",
                    description = "Simple checklist for seniors and families to recognize fraud links, protect bank OTPs, and block spam callers.",
                    category = SkillCategory.DIGITAL,
                    durationMinutes = 20,
                    area = "Senior Citizens Center"
                ),
                StarterSeed(
                    docId = "sample_pickle_packaging",
                    creatorName = "Lakshmi (Home Baker)",
                    type = ListingType.REQUEST,
                    title = "Label printing & jar packaging tips",
                    description = "Looking for guidance on low-cost waterproof labels and clean packaging ideas for homemade pickle jars.",
                    category = SkillCategory.CRAFT,
                    durationMinutes = 20,
                    area = "Temple Street"
                )
            )

            val existingSnap = db.collection(COLLECTION_LISTINGS)
                .whereEqualTo("visibility", "COMMUNITY")
                .limit(1)
                .get()
                .await()

            if (!existingSnap.isEmpty) return Result.success(Unit)

            val batch = db.batch()
            starters.forEach { seed ->
                val ref = db.collection(COLLECTION_LISTINGS).document(seed.docId)
                batch.set(
                    ref,
                    mapOf(
                        "creatorUid" to uid,
                        "creatorName" to seed.creatorName,
                        "type" to seed.type.raw,
                        "title" to seed.title,
                        "description" to seed.description,
                        "category" to seed.category.raw,
                        "durationMinutes" to seed.durationMinutes,
                        "area" to seed.area,
                        "visibility" to "COMMUNITY",
                        "sample" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COLLECTION_LISTINGS)
            Result.failure(e)
        }
    }

    private data class StarterSeed(
        val docId: String,
        val creatorName: String,
        val type: ListingType,
        val title: String,
        val description: String,
        val category: SkillCategory,
        val durationMinutes: Int,
        val area: String
    )
}
