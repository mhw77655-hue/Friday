package ai.friday.assistant.remoteadb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteAdbInputTextEncoderTest {
    @Test
    fun ordinaryTextAndSpacesUseOneInputCommand() {
        assertEquals(
            listOf("input text 'hello%sworld%stoday'"),
            RemoteAdbInputTextEncoder.commands("hello world today")
        )
    }

    @Test
    fun literalPercentSIsNotConvertedIntoASpace() {
        assertEquals(
            listOf(
                "input text 'before'",
                "input text '%'",
                "input text 's'",
                "input text '%safter'"
            ),
            RemoteAdbInputTextEncoder.commands("before%s after")
        )
    }

    @Test
    fun shellMetacharactersAndQuotesRemainInsideSingleQuotedArguments() {
        assertEquals(
            listOf("input text 'a'" + "\\\\''" + ";%stouch%s/tmp/nope%s&&%secho'"),
            RemoteAdbInputTextEncoder.commands("a'; touch /tmp/nope && echo")
        )
    }

    @Test
    fun lineBreaksAndTabsAreNormalizedToSpaces() {
        assertEquals(
            listOf("input text 'one%stwo%sthree'"),
            RemoteAdbInputTextEncoder.commands("one\ntwo\tthree")
        )
    }

    @Test
    fun unicodeIsPreservedWithoutSplittingSurrogatePairsIntoShellCalls() {
        assertEquals(
            listOf("input text 'مرحبا%s😀'"),
            RemoteAdbInputTextEncoder.commands("مرحبا 😀")
        )
    }

    @Test
    fun emptyAndOversizedTextAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbInputTextEncoder.commands("")
        }
        assertThrows(IllegalArgumentException::class.java) {
            RemoteAdbInputTextEncoder.commands("x".repeat(RemoteAdbInputTextEncoder.MAX_TEXT_CHARS + 1))
        }
    }

    @Test
    fun shellCommandUsesOneAdbInvocationForTheWholeTextEntry() {
        assertEquals(
            "input text 'first%spart' && input text '%' && input text 's' && input text '%slast'",
            RemoteAdbInputTextEncoder.shellCommand("first part%s last")
        )
    }
}
