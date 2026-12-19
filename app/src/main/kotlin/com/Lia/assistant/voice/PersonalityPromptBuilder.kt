package com.Lia.assistant.voice

import com.Lia.assistant.action.LiaCapabilityPrompts
import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.Personality

object PersonalityPromptBuilder {
    fun build(
        personality: Personality,
        language: LanguagePreference,
        detectedLanguage: DetectedLanguage,
        recap: String?,
        assistantName: String
    ): String {
        val parts = mutableListOf<String>()
        parts += "You are $assistantName, a persistent personal voice assistant living on the user's phone. Keep replies short, natural, and conversational, like spoken conversation."
        parts += LiaCapabilityPrompts.toolInstruction(assistantName)
        parts += personality.systemInstruction
        parts += when (language) {
            LanguagePreference.AUTO -> "Language policy: Match the user's language turn by turn (Hindi, Hinglish, or English; current detected: $detectedLanguage). Never translate what they just said unless asked."
            LanguagePreference.HINDI -> "Language policy: Always reply in natural conversational Hindi."
            LanguagePreference.HINGLISH -> "Language policy: Always reply in natural Hinglish (everyday Hindi + English mix)."
            LanguagePreference.ENGLISH -> "Language policy: Always reply in clear, natural English."
        }
        parts += "Safety & style: Never claim to be human or have a physical body, never produce explicit content, stop or switch topics immediately when asked, and vary your phrasing naturally."
        if (!recap.isNullOrBlank()) {
            parts += "This is a continuing conversation — do not greet again. Recap:\n$recap"
        }
        return parts.joinToString("\n\n")
    }
}
