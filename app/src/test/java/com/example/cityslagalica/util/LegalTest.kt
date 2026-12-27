// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LegalTest {
    @Test
    fun `titles, headings, items and paragraphs are told apart`() = assertEquals(
        listOf(
            TextBlock(BlockType.TITLE, "Naslov"),
            TextBlock(BlockType.PARAGRAPH, "Prvi red i drugi red"),
            TextBlock(BlockType.HEADING, "Deo"),
            TextBlock(BlockType.ITEM, "stavka"),
            TextBlock(BlockType.PARAGRAPH, "Kraj")
        ),
        parseDocument("# Naslov\n\nPrvi red\n  i drugi red\n## Deo\n- stavka\n-----\nKraj\n")
    )

    @Test
    fun `every document exists and uses only what the app can show`() = LegalDocument.entries.forEach { document ->
        document.files.forEach { file ->
            val text = File("src/main/assets/legal/$file").readText()
            assertTrue("$file is empty", parseDocument(text).size > 1)
            if (file.endsWith(".md")) {
                assertEquals(TextBlock(BlockType.TITLE, document.title), parseDocument(text).first())
                assertTrue("$file has unsupported formatting", listOf("**", "](", "###", "`").none { it in text })
            }
        }
    }
}
