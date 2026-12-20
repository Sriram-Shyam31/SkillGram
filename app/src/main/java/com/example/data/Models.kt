package com.example.data

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ListingType(val raw: String) {
    OFFER("OFFER"),
    REQUEST("REQUEST");

    companion object {
        fun fromRaw(value: String?): ListingType =
            entries.firstOrNull { it.raw == value } ?: OFFER
    }
}

enum class SkillCategory(val raw: String) {
    DIGITAL("DIGITAL"),
    FINANCE("FINANCE"),
    CRAFT("CRAFT"),
    LANGUAGE("LANGUAGE"),
    REPAIR("REPAIR"),
    OTHER("OTHER");

    companion object {
        fun fromRaw(value: String?): SkillCategory =
            entries.firstOrNull { it.raw == value } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class SkillListing(
    @DocumentId val id: String = "",
    val creatorUid: String = "",
    val creatorName: String = "",
    val type: String = "OFFER",
    val title: String = "",
    val description: String = "",
    val category: String = "OTHER",
    val durationMinutes: Int = 15,
    val area: String = "",
    val visibility: String = "COMMUNITY",
    val sample: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val listingType: ListingType get() = ListingType.fromRaw(type)
    val skillCategory: SkillCategory get() = SkillCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class CommunityMetrics(
    @DocumentId val id: String = "global",
    val scope: String = "COMMUNITY",
    val skillsShared: Long = 0L,
    val formsSimplified: Long = 0L,
    val businessesHelped: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- Structured Gemini AI Response Models ---

sealed interface AiResultState<out T> {
    data object Idle : AiResultState<Nothing>
    data object Loading : AiResultState<Nothing>
    data class Success<T>(val data: T) : AiResultState<T>
    data class Error(val message: String) : AiResultState<Nothing>
}

@Immutable
data class PricingResult(
    val itemName: String,
    val quantity: Int,
    val totalCost: Double,
    val unitCost: String,
    val suggestedPriceRange: String,
    val profitMargin: String,
    val summary: String,
    val tips: List<String>
) {
    fun toSpokenText(): String = buildString {
        append(itemName).append(". ")
        append(summary).append(" ")
        append(unitCost).append(". ")
        append(suggestedPriceRange).append(". ")
        append(profitMargin).append(". ")
        tips.forEachIndexed { idx, tip -> append("${idx + 1}. $tip ") }
    }
}

@Immutable
data class PromoResult(
    val whatsappStatus: String,
    val posterCaption: String,
    val googleBusinessDescription: String
) {
    fun toSpokenText(): String = "$whatsappStatus. $posterCaption. $googleBusinessDescription"
}

@Immutable
data class SkillGuideResult(
    val taskTitle: String,
    val steps: List<String>,
    val safetyReminders: List<String>
) {
    fun toSpokenText(): String = buildString {
        append(taskTitle).append(". ")
        steps.forEachIndexed { i, s -> append("${i + 1}. $s ") }
        safetyReminders.forEach { append("$it ") }
    }
}

@Immutable
data class ChecklistItem(
    val id: Int,
    val label: String,
    val checked: Boolean = false
)

@Immutable
data class FormAnalysisResult(
    val documentTitle: String,
    val plainSummary: String,
    val checklist: List<ChecklistItem>,
    val steps: List<String>,
    val privacyReminder: String
) {
    fun toSpokenText(): String = buildString {
        append(documentTitle).append(". ").append(plainSummary).append(" ")
        if (checklist.isNotEmpty()) {
            checklist.forEach { append(it.label).append(". ") }
        }
        steps.forEachIndexed { i, s -> append("${i + 1}. $s ") }
        append(privacyReminder)
    }
}

@Immutable
data class ScriptSegment(
    val minuteRange: String,
    val heading: String,
    val script: String
)

@Immutable
data class QuizQuestion(
    val question: String,
    val answer: String
)

@Immutable
data class SessionPlanResult(
    val lessonTitle: String,
    val scriptSegments: List<ScriptSegment>,
    val quickQuiz: List<QuizQuestion>
) {
    fun toSpokenText(): String = buildString {
        append(lessonTitle).append(". ")
        scriptSegments.forEach { seg ->
            append("${seg.minuteRange} ${seg.heading}. ${seg.script} ")
        }
        quickQuiz.forEachIndexed { i, q ->
            append("${i + 1}. ${q.question} ${q.answer} ")
        }
    }
}
