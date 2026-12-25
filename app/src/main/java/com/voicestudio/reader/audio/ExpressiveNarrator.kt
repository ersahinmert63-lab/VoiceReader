package com.voicestudio.reader.audio

data class ExpressivePlan(
    val moodTr: String,
    val deviceRateMultiplier: Float,
    val devicePitchMultiplier: Float,
    val geminiStyleHint: String
)

object ExpressiveNarrator {

    fun analyze(text: String, isHeading: Boolean = false): ExpressivePlan {
        if (isHeading) {
            return ExpressivePlan(
                moodTr = "Başlık",
                deviceRateMultiplier = 0.88f,
                devicePitchMultiplier = 0.94f,
                geminiStyleHint = "calm, authoritative chapter title announcement with brief pause"
            )
        }

        val trimmed = text.trim()
        val hasDialogue = trimmed.contains('“') || trimmed.contains('”') ||
            trimmed.count { it == '"' } >= 2
        val exclamations = trimmed.count { it == '!' }
        val questions = trimmed.count { it == '?' }
        val hasEllipsis = trimmed.contains("…") || trimmed.contains("...")
        val hasEmDash = trimmed.contains('—') || trimmed.contains(" - ")

        return when {
            exclamations >= 1 && hasDialogue -> ExpressivePlan(
                moodTr = "Heyecanlı Diyalog",
                deviceRateMultiplier = 1.07f,
                devicePitchMultiplier = 1.08f,
                geminiStyleHint = "expressive, animated dialogue with emotional urgency"
            )
            exclamations >= 1 -> ExpressivePlan(
                moodTr = "Gerilimli",
                deviceRateMultiplier = 1.05f,
                devicePitchMultiplier = 1.06f,
                geminiStyleHint = "intense, dramatic emphasis with rising energy"
            )
            hasEllipsis || (hasEmDash && trimmed.length < 180) -> ExpressivePlan(
                moodTr = "Merak Uyandırıcı",
                deviceRateMultiplier = 0.93f,
                devicePitchMultiplier = 0.95f,
                geminiStyleHint = "suspenseful, slightly slower, thoughtful pauses"
            )
            questions >= 1 && hasDialogue -> ExpressivePlan(
                moodTr = "Sorulu Diyalog",
                deviceRateMultiplier = 1.01f,
                devicePitchMultiplier = 1.05f,
                geminiStyleHint = "natural conversational questioning tone"
            )
            questions >= 1 -> ExpressivePlan(
                moodTr = "Sorgulayıcı",
                deviceRateMultiplier = 0.97f,
                devicePitchMultiplier = 1.03f,
                geminiStyleHint = "reflective, inquisitive tone"
            )
            hasDialogue -> ExpressivePlan(
                moodTr = "Diyalog",
                deviceRateMultiplier = 1.02f,
                devicePitchMultiplier = 1.02f,
                geminiStyleHint = "natural, intimate character dialogue"
            )
            else -> ExpressivePlan(
                moodTr = "Akıcı Anlatım",
                deviceRateMultiplier = 0.99f,
                devicePitchMultiplier = 0.99f,
                geminiStyleHint = "warm, steady literary storytelling"
            )
        }
    }
}
