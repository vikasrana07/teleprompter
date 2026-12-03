package com.example.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechMatcherTest {

    @Test
    fun `empty script or spoken text returns -1`() {
        assertEquals(-1, SpeechMatcher.findBestMatchIndex("", "hello world", 0))
        assertEquals(-1, SpeechMatcher.findBestMatchIndex("hello world", "", 0))
        assertEquals(-1, SpeechMatcher.findBestMatchIndex("   ", "hello", 0))
    }

    @Test
    fun `matches phrase inside local window ignoring punctuation and case`() {
        val script = "Welcome back to the channel! Today we are breaking down three habits."
        val index = SpeechMatcher.findBestMatchIndex(
            scriptContent = script,
            spokenText = "today we are breaking down",
            currentIndex = 0
        )
        // "Today" is at index 5
        assertEquals(5, index)
    }

    @Test
    fun `falls back to global search when speaker jumps far ahead`() {
        val filler = (1..100).joinToString(" ") { "word$it" }
        val script = "$filler final conclusion summary now"
        val index = SpeechMatcher.findBestMatchIndex(
            scriptContent = script,
            spokenText = "final conclusion summary now",
            currentIndex = 0
        )
        assertEquals(100, index)
    }

    @Test
    fun `unmatched speech returns -1`() {
        val script = "Hello everyone and welcome to this tutorial"
        val index = SpeechMatcher.findBestMatchIndex(
            scriptContent = script,
            spokenText = "completely unrelated random words here",
            currentIndex = 0
        )
        assertEquals(-1, index)
    }
}
