package com.example

import com.example.domain.model.AiModelOption
import com.example.domain.model.AppLanguage
import com.example.domain.model.ThemeMode
import com.example.ui.components.MarkdownBlock
import com.example.ui.components.parseMarkdownBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SifoCoreUnitTest {

    @Test
    fun parseMarkdownBlocks_parsesMixedContentAndCodeBlock() {
        val sample = """
            # Heading One
            Intro paragraph.
            - Bullet item
            1. Numbered item
            > Quoted note
            ---
            ```kotlin
            val greeting = "hello"
            ```
        """.trimIndent()

        val blocks = parseMarkdownBlocks(sample)
        assertEquals(7, blocks.size)
        assertEquals(MarkdownBlock.Heading(1, "Heading One"), blocks[0])
        assertEquals(MarkdownBlock.Paragraph("Intro paragraph."), blocks[1])
        assertEquals(MarkdownBlock.BulletItem("Bullet item"), blocks[2])
        assertEquals(MarkdownBlock.NumberedItem("1.", "Numbered item"), blocks[3])
        assertEquals(MarkdownBlock.Quote("Quoted note"), blocks[4])
        assertEquals(MarkdownBlock.Divider, blocks[5])
        assertEquals(
            MarkdownBlock.CodeBlock("kotlin", "val greeting = \"hello\""),
            blocks[6],
        )
    }

    @Test
    fun parseMarkdownBlocks_handlesUnclosedStreamingCodeFence() {
        val streaming = "Here is code:\n```python\nprint('hi')"
        val blocks = parseMarkdownBlocks(streaming)
        assertEquals(2, blocks.size)
        assertEquals(MarkdownBlock.CodeBlock("python", "print('hi')"), blocks[1])
    }

    @Test
    fun aiModelOption_resolvesSafelyAndEnforcesThinkingSupport() {
        assertEquals(AiModelOption.GEMINI_4_HYDROGEN, AiModelOption.fromId("unknown-model"))
        assertEquals(AiModelOption.GEMINI_3_8_FLASH, AiModelOption.fromId("gemini-3.8-flash"))
        assertEquals(AiModelOption.GEMINI_3_5_FLASH_LITE, AiModelOption.fromId("gemini-3.5-flash-lite"))
        assertFalse(AiModelOption.GEMINI_4_HYDROGEN.supportsMinimalThinking)
        assertFalse(AiModelOption.GEMINI_3_8_FLASH.supportsMinimalThinking)
        assertTrue(AiModelOption.GEMINI_3_5_FLASH_LITE.supportsMinimalThinking)
    }

    @Test
    fun settingsEnums_fallbackSafely() {
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromCode("ar"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromCode("fr"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
    }
}
