package com.cherryblossomdev.greywire.ui.components

import androidx.compose.ui.text.TextRange
import com.mohamedrejeb.richeditor.model.HeadingStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BioDraftTest {

    /** Types at the end, as the editor does: the Enter style follows the cursor's heading. */
    private fun BioDraft.typeAtEnd(vararg texts: String) {
        state.selection = TextRange(state.annotatedString.text.length)
        texts.forEach {
            updateEnterStyle()
            state.addTextAfterSelection(it)
        }
    }

    @Test
    fun `Enter after a heading starts a plain line`() {
        val draft = BioDraft("<h3>Title</h3>")
        draft.typeAtEnd("\n", "x")
        assertEquals("<h3>Title</h3><p>x</p>", draft.html())
    }

    @Test
    fun `the heading button works on an empty line after a heading`() {
        val draft = BioDraft("<h3>Title</h3>")
        draft.typeAtEnd("\n")
        draft.state.setHeadingStyle(HeadingStyle.H3)
        assertEquals(HeadingStyle.H3, draft.state.currentHeadingStyle)
        draft.typeAtEnd("x")
        assertEquals("<h3>Title</h3><h3>x</h3>", draft.html())
    }

    @Test
    fun `bold carries over to the next line`() {
        val draft = BioDraft("<p><b>Loud</b></p>")
        draft.typeAtEnd("\n", "x")
        assertEquals("<p><b>Loud</b></p><p><b>x</b></p>", draft.html())
    }

    @Test
    fun `an unchanged bio is saved back exactly as loaded`() {
        val original = "<p><strong>Hi</strong> there</p>"
        val draft = BioDraft(original)
        assertFalse(draft.isChanged)
        assertEquals(original, draft.html())
        draft.typeAtEnd("!")
        assertTrue(draft.isChanged)
    }
}
