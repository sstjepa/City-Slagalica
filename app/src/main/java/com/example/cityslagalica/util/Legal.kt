// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

/** Politike i uslovi. Tekstovi su u assets/legal, a iste fajlove prikazuje i GitHub. */
enum class LegalDocument(val title: String, vararg val files: String) {
    RULES("Pravila zajednice", "pravila-zajednice.md"),
    TERMS("Uslovi korišćenja", "uslovi-koriscenja.md"),
    PRIVACY("Politika privatnosti", "politika-privatnosti.md"),
    DELETION("Brisanje naloga i podataka", "brisanje-naloga.md"),
    LICENCES("Licence", "licence.md", "Inter-OFL.txt", "Lucide-LICENSE.txt", "Apache-2.0.txt")
}

enum class BlockType { TITLE, HEADING, ITEM, PARAGRAPH }

data class TextBlock(val type: BlockType, val text: String)

/** Podržava samo ono što dokumenti koriste: naslove, stavke i pasuse. Redovi jednog pasusa se spajaju. */
fun parseDocument(text: String): List<TextBlock> {
    val blocks = mutableListOf<TextBlock>()
    val paragraph = mutableListOf<String>()
    fun endParagraph() {
        if (paragraph.isNotEmpty()) blocks += TextBlock(BlockType.PARAGRAPH, paragraph.joinToString(" "))
        paragraph.clear()
    }
    for (line in text.lines().map(String::trim)) {
        val block = when {
            line.startsWith("# ") -> TextBlock(BlockType.TITLE, line.drop(2))
            line.startsWith("## ") -> TextBlock(BlockType.HEADING, line.drop(3))
            line.startsWith("- ") -> TextBlock(BlockType.ITEM, line.drop(2))
            line.all { it == '-' } -> null // prazan red ili linija
            else -> {
                paragraph += line
                continue
            }
        }
        endParagraph()
        block?.let(blocks::add)
    }
    endParagraph()
    return blocks
}
