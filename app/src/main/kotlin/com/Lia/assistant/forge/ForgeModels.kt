package com.Lia.assistant.forge

import java.io.File

enum class ForgePhase {
    IDLE, BUILDING, DONE, FAILED, CANCELLED
}

enum class ForgeStage(val label: String, val index: Int) {
    ARCHITECTING("Architecting layout...", 0),
    HEAD("Setting up fonts & palette...", 1),
    STYLING("Styling layout & surfaces...", 2),
    BUILDING_SECTIONS("Building page sections...", 3),
    MOTION("Adding 3D & animations...", 4),
    FINISHING("Polishing & verifying...", 5)
}

data class ForgeMetrics(
    val chars: Int = 0,
    val sections: Int = 0,
    val elapsedSec: Int = 0,
    val tokensPerSec: Int = 0
)

data class ForgeUiState(
    val phase: ForgePhase = ForgePhase.IDLE,
    val prompt: String = "",
    val isEdit: Boolean = false,
    val stage: ForgeStage = ForgeStage.ARCHITECTING,
    val progress: Float = 0f,
    val metrics: ForgeMetrics = ForgeMetrics(),
    val sections: List<String> = emptyList(),
    val log: List<String> = emptyList(),
    val logSeq: Long = 0L,
    val buildId: Long = 0L,
    val file: File? = null,
    val error: String? = null
)

sealed interface ForgeStartResult {
    data class Started(val message: String) : ForgeStartResult
    data class MissingKey(val message: String) : ForgeStartResult
    data class Offline(val message: String) : ForgeStartResult
    data class Busy(val message: String) : ForgeStartResult
    data class NothingToEdit(val message: String) : ForgeStartResult
}

object ForgeStageDetector {
    fun detect(partialHtml: String): ForgeStage {
        val lower = partialHtml.lowercase()
        val hasBody = lower.contains("<body")
        if (!hasBody) {
            return if (lower.contains("<head") || lower.contains("<title") || lower.contains("tailwind")) {
                ForgeStage.HEAD
            } else {
                ForgeStage.ARCHITECTING
            }
        }
        val hasScriptOrMotion = lower.contains("<script") &&
            (lower.contains("gsap") || lower.contains("three") || lower.contains("requestanimationframe") || lower.contains("<canvas"))
        val hasFooterOrEnd = lower.contains("<footer") || lower.contains("</html>")
        return when {
            hasFooterOrEnd -> ForgeStage.FINISHING
            hasScriptOrMotion -> ForgeStage.MOTION
            lower.contains("<section") || lower.contains("<main") -> ForgeStage.BUILDING_SECTIONS
            lower.contains("<style") || lower.contains("class=") -> ForgeStage.STYLING
            else -> ForgeStage.HEAD
        }
    }

    fun extractSectionNames(html: String): List<String> {
        val regex = Regex("""<(?:section|header|footer)\b[^>]*(?:id|aria-label|data-section)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val found = regex.findAll(html).map {
            it.groupValues[1]
                .replace('-', ' ')
                .replace('_', ' ')
                .trim()
                .replaceFirstChar { c -> c.uppercase() }
        }.distinct().toList()
        if (found.isNotEmpty()) return found
        val count = Regex("""<section\b""", RegexOption.IGNORE_CASE).findAll(html).count()
        return (1..count).map { "Section $it" }
    }
}
