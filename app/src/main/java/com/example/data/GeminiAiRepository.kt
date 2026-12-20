package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiAiRepository {

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private fun buildModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private suspend fun runJsonWithFallback(
        schema: Schema,
        prompt: Content
    ): String {
        val primary = buildModel(PRIMARY_MODEL, ThinkingLevel.LOW, schema)
        val fallback = buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, schema)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { streamToString(primary, prompt) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { streamToString(fallback, prompt) }
    }

    private suspend fun streamToString(model: GenerativeModel, prompt: Content): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            chunk.text?.let { buffer.append(it) }
        }
        return buffer.toString()
    }

    // --- 1. Pricing Helper ---
    private val pricingSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "unitCost" to Schema.string("Formatted cost per unit in Indian Rupees, e.g., '₹45 per jar'"),
                "suggestedPriceRange" to Schema.string("Fair selling price range per unit, e.g., '₹65 – ₹75 per jar'"),
                "profitMargin" to Schema.string("Estimated profit margin range, e.g., '30% – 40% margin (~₹20–₹30 profit/jar)'"),
                "summary" to Schema.string("One simple encouraging sentence summarizing the calculation"),
                "tips" to Schema.array(
                    items = Schema.string(),
                    description = "Exactly 2 practical, simple tips to reduce waste or boost value"
                )
            )
        )
    }

    suspend fun analyzePricing(
        itemName: String,
        quantity: Int,
        totalCost: Double,
        language: AppLanguage
    ): PricingResult {
        val unitValue = totalCost / quantity.coerceAtLeast(1)
        val prompt = content {
            text(
                """
                You are a friendly local small-business coach aligned with SDG-4.
                Respond strictly in ${language.aiLanguageInstruction} using very simple, jargon-free words.
                Currency: Indian Rupees (₹).

                Seller details:
                - Item or service: $itemName
                - Quantity produced: $quantity
                - Total material cost: ₹${"%.2f".format(totalCost)}
                - Exact unit cost: ₹${"%.2f".format(unitValue)}

                Provide:
                1. unitCost (formatted clearly using ₹${"%.2f".format(unitValue)} per unit)
                2. suggestedPriceRange (realistic local market fair price with healthy 25%-45% profit)
                3. profitMargin (clear profit percentage and approximate rupee profit per unit)
                4. summary (1 encouraging plain-language sentence)
                5. tips (exactly 2 short, practical ways to cut waste or add value)
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(pricingSchema, prompt)
        val json = JSONObject(raw)
        val tipsArr = json.getJSONArray("tips")
        val tips = (0 until tipsArr.length()).map { tipsArr.getString(it) }
        return PricingResult(
            itemName = itemName,
            quantity = quantity,
            totalCost = totalCost,
            unitCost = json.getString("unitCost"),
            suggestedPriceRange = json.getString("suggestedPriceRange"),
            profitMargin = json.getString("profitMargin"),
            summary = json.getString("summary"),
            tips = tips
        )
    }

    // --- 2. Promo Studio (Multimodal) ---
    private val promoSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "whatsappStatus" to Schema.string("Warm, catchy WhatsApp Status message with 1-2 suitable emojis and clear call to action"),
                "posterCaption" to Schema.string("Short punchy poster headline/caption (under 15 words)"),
                "googleBusinessDescription" to Schema.string("Exactly 2 crisp, welcoming sentences for a Google Business listing")
            )
        )
    }

    suspend fun generatePromoPack(
        description: String,
        photo: Bitmap?,
        language: AppLanguage
    ): PromoResult {
        val prompt = content {
            if (photo != null) image(photo)
            text(
                """
                You are a friendly neighborhood marketing helper for small shopkeepers and homemakers.
                Respond strictly in ${language.aiLanguageInstruction} using simple, warm, natural wording.
                ${if (photo != null) "Inspect the attached product/service photo closely and highlight real visual details." else ""}
                ${if (description.isNotBlank()) "Seller notes: $description" else "Infer the product or service from the photo."}

                Create:
                - whatsappStatus: catchy, neighborly WhatsApp Status update ready to post
                - posterCaption: short memorable poster caption
                - googleBusinessDescription: a friendly 2-line Google Business description
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(promoSchema, prompt)
        val json = JSONObject(raw)
        return PromoResult(
            whatsappStatus = json.getString("whatsappStatus"),
            posterCaption = json.getString("posterCaption"),
            googleBusinessDescription = json.getString("googleBusinessDescription")
        )
    }

    // --- 3. Skill Guide (Multimodal) ---
    private val skillGuideSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "taskTitle" to Schema.string("Clear short name of the tool, craft, or repair task"),
                "steps" to Schema.array(
                    items = Schema.string(),
                    description = "4 to 5 simple, numbered-ready beginner workflow steps"
                ),
                "safetyReminders" to Schema.array(
                    items = Schema.string(),
                    description = "1 to 2 essential safety reminders"
                )
            )
        )
    }

    suspend fun generateSkillGuide(
        question: String,
        photo: Bitmap?,
        language: AppLanguage
    ): SkillGuideResult {
        val prompt = content {
            if (photo != null) image(photo)
            text(
                """
                You are a patient vocational trainer teaching a first-time beginner.
                Respond strictly in ${language.aiLanguageInstruction} using very simple, practical, jargon-free sentences.
                ${if (photo != null) "Look carefully at the tool, craft, or repair shown in the photo." else ""}
                ${if (question.isNotBlank()) "User question: $question" else "Explain how a beginner safely uses or handles what is shown in the photo."}

                Output:
                - taskTitle: clear short title
                - steps: 4 to 5 easy beginner steps in order (do not include leading step numbers)
                - safetyReminders: 1 to 2 essential safety reminders
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(skillGuideSchema, prompt)
        val json = JSONObject(raw)
        val stepsArr = json.getJSONArray("steps")
        val safetyArr = json.getJSONArray("safetyReminders")
        return SkillGuideResult(
            taskTitle = json.getString("taskTitle"),
            steps = (0 until stepsArr.length()).map { stepsArr.getString(it) },
            safetyReminders = (0 until safetyArr.length()).map { safetyArr.getString(it) }
        )
    }

    // --- 4. Form & Portal Companion (Multimodal) ---
    private val formSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "documentTitle" to Schema.string("Short friendly title of the form, notice, slip, or portal page"),
                "plainSummary" to Schema.string("2 to 3 very simple sentences explaining what this document asks for"),
                "requiredDocuments" to Schema.array(
                    items = Schema.string(),
                    description = "Exact IDs, proofs, certificates, or details needed before starting"
                ),
                "steps" to Schema.array(
                    items = Schema.string(),
                    description = "Clear sequential steps explaining how to fill out or submit safely (without leading numbers)"
                ),
                "privacyReminder" to Schema.string("One quick, clear reminder about what personal info (e.g., OTP, PIN, full bank details) never to share unnecessarily")
            )
        )
    }

    suspend fun analyzeForm(
        pastedText: String,
        photo: Bitmap?,
        language: AppLanguage
    ): FormAnalysisResult {
        val prompt = content {
            if (photo != null) image(photo)
            text(
                """
                You are a kind digital-literacy helper assisting a first-time user with an everyday government form, bank slip, notice, or scholarship page.
                Respond strictly in ${language.aiLanguageInstruction} using plain, calm, jargon-free wording suitable for senior citizens and students.
                ${if (photo != null) "Carefully read the attached form/document image." else ""}
                ${if (pastedText.isNotBlank()) "Form text pasted by user:\n$pastedText" else ""}

                Output:
                - documentTitle: friendly document title
                - plainSummary: 2 to 3 simple sentences explaining what it actually asks for
                - requiredDocuments: list of exact IDs, proofs, photos, or details to keep ready
                - steps: numbered-ready step-by-step instructions to complete it safely (no leading numbers)
                - privacyReminder: clear reminder on what personal info never to share unnecessarily
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(formSchema, prompt)
        val json = JSONObject(raw)
        val docsArr = json.getJSONArray("requiredDocuments")
        val stepsArr = json.getJSONArray("steps")
        return FormAnalysisResult(
            documentTitle = json.getString("documentTitle"),
            plainSummary = json.getString("plainSummary"),
            checklist = (0 until docsArr.length()).map { idx ->
                ChecklistItem(id = idx, label = docsArr.getString(idx), checked = false)
            },
            steps = (0 until stepsArr.length()).map { stepsArr.getString(it) },
            privacyReminder = json.getString("privacyReminder")
        )
    }

    // --- 5. AI Session Planner ---
    private val sessionPlannerSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "lessonTitle" to Schema.string("Friendly title for this 10-minute neighborhood lesson"),
                "scriptSegments" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "minuteRange" to Schema.string("Time slot such as '0–2 min', '2–5 min', '5–8 min', '8–10 min'"),
                            "heading" to Schema.string("Short segment title such as Warm Welcome, Live Demo, Hands-on Try, Wrap-up"),
                            "script" to Schema.string("Exact simple spoken script the volunteer can read aloud to teach confidently")
                        )
                    ),
                    description = "4 timed segments covering a full 10-minute beginner teaching session"
                ),
                "quickQuiz" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string("Friendly practical check question"),
                            "answer" to Schema.string("Simple clear answer")
                        )
                    ),
                    description = "Exactly 2 quick quiz questions with answers"
                )
            )
        )
    }

    suspend fun generateSessionPlan(
        listing: SkillListing,
        language: AppLanguage
    ): SessionPlanResult {
        val prompt = content {
            text(
                """
                You are an SDG-4 community teaching coach helping a local volunteer run a confident 10-minute peer-to-peer session.
                Respond strictly in ${language.aiLanguageInstruction} using warm, simple, jargon-free words.

                Session details:
                - Title: ${listing.title}
                - Description: ${listing.description}
                - Category: ${listing.category}
                - Mode: ${listing.type}

                Create:
                - lessonTitle: friendly session title
                - scriptSegments: 4 timed segments covering 10 minutes (0–2 min, 2–5 min, 5–8 min, 8–10 min) with a ready-to-speak beginner script
                - quickQuiz: exactly 2 friendly check-for-understanding questions with short clear answers
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(sessionPlannerSchema, prompt)
        val json = JSONObject(raw)
        val segArr = json.getJSONArray("scriptSegments")
        val quizArr = json.getJSONArray("quickQuiz")
        return SessionPlanResult(
            lessonTitle = json.getString("lessonTitle"),
            scriptSegments = (0 until segArr.length()).map { i ->
                val obj = segArr.getJSONObject(i)
                ScriptSegment(
                    minuteRange = obj.getString("minuteRange"),
                    heading = obj.getString("heading"),
                    script = obj.getString("script")
                )
            },
            quickQuiz = (0 until quizArr.length()).map { i ->
                val obj = quizArr.getJSONObject(i)
                QuizQuestion(
                    question = obj.getString("question"),
                    answer = obj.getString("answer")
                )
            }
        )
    }
}
