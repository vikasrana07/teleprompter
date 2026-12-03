package com.example.speech

/**
 * Matches spoken transcript segments against script content to locate the active word index.
 */
object SpeechMatcher {

    fun findBestMatchIndex(
        scriptContent: String,
        spokenText: String,
        currentIndex: Int
    ): Int {
        if (scriptContent.isBlank() || spokenText.isBlank()) return -1

        val words = scriptContent
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .map { it.replace(Regex("[^a-zA-Z0-9]"), "").lowercase() }

        val spokenWords = spokenText
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .map { it.replace(Regex("[^a-zA-Z0-9]"), "").lowercase() }

        if (words.isEmpty() || spokenWords.isEmpty()) return -1

        val lastSpokenCount = minOf(6, spokenWords.size)
        val recentSpoken = spokenWords.takeLast(lastSpokenCount)
        if (words.size < recentSpoken.size) return -1

        val safeCurrentIndex = currentIndex.coerceAtLeast(0)
        val windowStart = (safeCurrentIndex - 20).coerceAtLeast(0)
        val windowEnd = (safeCurrentIndex + 80).coerceAtMost(words.size - recentSpoken.size)

        var bestIndex = -1
        var bestMatchScore = 0
        val minLocalThreshold = (recentSpoken.size / 2).coerceAtLeast(1)

        if (windowEnd >= windowStart) {
            for (i in windowStart..windowEnd) {
                var matches = 0
                for (j in recentSpoken.indices) {
                    if (words[i + j] == recentSpoken[j]) {
                        matches++
                    }
                }
                if (matches > bestMatchScore && matches >= minLocalThreshold) {
                    bestMatchScore = matches
                    bestIndex = i
                }
            }
        }

        if (bestIndex == -1) {
            val minGlobalThreshold = (recentSpoken.size * 0.7f).coerceAtLeast(2f)
            for (i in 0..(words.size - recentSpoken.size)) {
                var matches = 0
                for (j in recentSpoken.indices) {
                    if (words[i + j] == recentSpoken[j]) {
                        matches++
                    }
                }
                if (matches > bestMatchScore && matches >= minGlobalThreshold) {
                    bestMatchScore = matches
                    bestIndex = i
                }
            }
        }

        return bestIndex
    }
}
