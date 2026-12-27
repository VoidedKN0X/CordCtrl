package com.vknxworks.cordctrl.ui.chat

import androidx.compose.ui.text.input.TextFieldValue
import com.vknxworks.cordctrl.data.discord.Message
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A changed message that couldn't be saved comes back into the field, and never over what is being written by then. */
class ComposerStateTest {
    private val typed = TextFieldValue("hello @Alex")
    private val shown = listOf("@Alex" to "<@3>")

    @Test fun backIntoAnEmptyField() {
        val s = ComposerState(1)
        s.takeBack(9, typed, shown)
        assertEquals("hello @Alex", s.text.text); assertEquals(9L, s.editing); assertEquals(shown, s.tokens)
    }

    @Test fun neverOverSomethingElse() {
        val s = ComposerState(1).apply { text = TextFieldValue("half") }
        s.takeBack(9, typed, shown)
        assertEquals("half", s.text.text); assertNull(s.editing); assertEquals(0, s.tokens.size)
        val r = ComposerState(1).apply { replyTo(Message(id = 4)) }
        r.takeBack(9, typed, shown)
        assertEquals("", r.text.text); assertNull(r.editing)
        val e = ComposerState(1).apply { edit(Message(id = 4)) }
        e.takeBack(9, typed, shown)
        assertEquals(4L, e.editing)
    }
}
