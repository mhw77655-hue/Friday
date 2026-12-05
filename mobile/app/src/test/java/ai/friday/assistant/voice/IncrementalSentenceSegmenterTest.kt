package ai.friday.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IncrementalSentenceSegmenterTest {
    @Test fun emitsSentenceAsSoonAsPunctuationAndFollowingSpaceArrive() {
        val segmenter = IncrementalSentenceSegmenter()
        assertTrue(segmenter.append("Hello ").isEmpty())
        assertEquals(listOf("Hello world."), segmenter.append("world. Next"))
        assertEquals("Next", segmenter.finish())
    }

    @Test fun handlesArabicSentencePunctuation() {
        val segmenter = IncrementalSentenceSegmenter()
        assertTrue(segmenter.append("أهلاً بك").isEmpty())
        assertEquals(listOf("أهلاً بك؟"), segmenter.append("؟ كيف حالك"))
        assertEquals("كيف حالك", segmenter.finish())
    }

    @Test fun doesNotSplitDecimalNumbers() {
        val segmenter = IncrementalSentenceSegmenter()
        assertEquals(listOf("The value is 3.14."), segmenter.append("The value is 3.14. Next"))
        assertEquals("Next", segmenter.finish())
    }

    @Test fun flushesLongUnpunctuatedTextAtAWordBoundary() {
        val segmenter = IncrementalSentenceSegmenter()
        val text = (1..40).joinToString(" ") { "word" }
        val chunks = segmenter.append(text)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.first().length >= 80)
        assertTrue(segmenter.finish().orEmpty().isNotEmpty())
    }
}
