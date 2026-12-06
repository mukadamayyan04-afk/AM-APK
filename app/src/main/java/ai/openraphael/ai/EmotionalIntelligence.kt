package ai.openraphael.ai

/** Heuristic conversation signals, not a diagnosis or a claim to know someone's inner state. */
enum class EmotionSignal { NEUTRAL, POSITIVE, SADNESS, FRUSTRATION, CONFUSION, STRESS }
enum class SentimentSignal { POSITIVE, MIXED, NEGATIVE, NEUTRAL }

data class EmotionalContext(
    val emotion: EmotionSignal = EmotionSignal.NEUTRAL,
    val sentiment: SentimentSignal = SentimentSignal.NEUTRAL,
    val confidence: Float = 0f,
    val turnCount: Int = 0
)

data class EmotionalAssessment(
    val context: EmotionalContext,
    val responseStyle: String,
    val mayUseLightHumor: Boolean
)

/**
 * Lightweight, transparent phrase-based signals. This intentionally avoids claiming
 * reliable emotion detection: text alone is ambiguous and users can correct the inference.
 */
class EmotionalIntelligenceEngine {
    fun assess(text: String, previous: EmotionalContext = EmotionalContext()): EmotionalAssessment {
        val normalized = text.lowercase()
        val frustration = listOf("this is not working", "not working", "again", "fed up", "annoying", "frustrated", "useless", "waste of time", "why isn't").count { it in normalized }
        val confusion = listOf("i don't understand", "dont understand", "confused", "what do you mean", "i'm lost", "not clear", "explain again", "how?").count { it in normalized }
        val sadness = listOf("sad", "upset", "disappointed", "lonely", "rough day", "feeling low").count { it in normalized }
        val stress = listOf("stressed", "overwhelmed", "too much", "worried", "anxious", "pressure").count { it in normalized }
        val positive = listOf("thanks", "thank you", "great", "awesome", "nice", "excited", "happy", "worked").count { it in normalized }

        val candidates = listOf(
            frustration to EmotionSignal.FRUSTRATION,
            confusion to EmotionSignal.CONFUSION,
            stress to EmotionSignal.STRESS,
            sadness to EmotionSignal.SADNESS,
            positive to EmotionSignal.POSITIVE
        )
        val best = candidates.maxByOrNull { it.first } ?: (0 to EmotionSignal.NEUTRAL)
        val emotion = if (best.first == 0) EmotionSignal.NEUTRAL else best.second
        val sentiment = when {
            frustration + confusion + sadness + stress > 0 && positive > 0 -> SentimentSignal.MIXED
            frustration + confusion + sadness + stress > 0 -> SentimentSignal.NEGATIVE
            positive > 0 -> SentimentSignal.POSITIVE
            else -> SentimentSignal.NEUTRAL
        }
        val confidence = when (best.first) { 0 -> 0f; 1 -> 0.45f; else -> 0.65f }
        val context = EmotionalContext(emotion, sentiment, confidence, previous.turnCount + 1)
        val style = when (emotion) {
            EmotionSignal.FRUSTRATION -> "Be calm, acknowledge the obstacle briefly, avoid defensiveness, and give one concrete next step."
            EmotionSignal.CONFUSION -> "Slow down, explain in plain language, use a small example, and check assumptions without blaming the user."
            EmotionSignal.SADNESS -> "Use a gentle, respectful tone. Acknowledge what was said without exaggerating or pretending to feel human emotions."
            EmotionSignal.STRESS -> "Reduce cognitive load, prioritize, and present a short manageable next step."
            EmotionSignal.POSITIVE -> "Match the positive energy naturally while staying useful and grounded."
            EmotionSignal.NEUTRAL -> "Use a natural, clear, context-aware tone."
        }
        return EmotionalAssessment(context, style, mayUseLightHumor = emotion == EmotionSignal.POSITIVE && text.length < 500)
    }

    fun systemContext(assessment: EmotionalAssessment): String = buildString {
        append("Emotional cues are uncertain text-based estimates, not facts; never tell the user you know their feelings. ")
        append(assessment.responseStyle)
        if (assessment.mayUseLightHumor) append(" A little relevant, non-targeted humor is okay if it fits; never force it.")
        append(" Be conversationally consistent with the prior turns. Do not claim consciousness, human emotions, or personal attachment. Never pressure the user to keep chatting or imply they need you.")
    }
}

/** Builds a bounded, ordered context window without altering the user's source messages. */
object ConversationContextBuilder {
    fun recent(messages: List<ChatMessage>, maxMessages: Int = 40): List<ChatMessage> {
        require(maxMessages in 1..200)
        return messages.takeLast(maxMessages)
    }

    fun memoryNotes(entries: List<MemoryEntry>, query: String, maxEntries: Int = 5): String {
        if (maxEntries <= 0 || entries.isEmpty()) return ""
        val terms = query.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
        val ranked = entries.map { entry ->
            val haystack = (entry.title + " " + entry.content + " " + entry.category.name).lowercase()
            entry to terms.count { it in haystack }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(maxEntries)
        if (ranked.isEmpty()) return ""
        return ranked.joinToString("\n") { (entry, _) -> "- [${entry.category.name.lowercase()}] ${entry.title}: ${entry.content}" }
    }
}
