package com.movtery.zalithlauncher.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.*
import org.junit.Test

class CreatorCreditTest {
    @Test fun exactRequestedTextHasOnlyCreatorNameLinkedInRed() {
        val text = creatorCreditText()
        assertEquals("Made by Arif the gamer and other developer", text.text)
        val links = text.getLinkAnnotations(0, text.length)
        assertEquals(1, links.size)
        val range = links.single()
        assertEquals("Arif the gamer", text.text.substring(range.start, range.end))
        val link = range.item as LinkAnnotation.Url
        assertEquals("https://youtube.com/@arif90narif?si=nHzeFV8OpzM5A22G", link.url)
        assertEquals(Color.Red, link.styles?.style?.color)
        assertEquals(FontWeight.Bold, link.styles?.style?.fontWeight)
        assertFalse(text.text.contains("Warning"))
    }
}
