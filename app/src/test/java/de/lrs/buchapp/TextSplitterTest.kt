package de.lrs.buchapp

import de.lrs.buchapp.epub.EpubParser
import de.lrs.buchapp.epub.TextSplitter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TextSplitterTest {
    @Test
    fun splitsAndAttachesPunctuation() {
        val words = TextSplitter.split("„Hallo“ sagte  sie – und ging.\n» Weiter")
        assertEquals(listOf("„Hallo“", "sagte", "sie –", "und", "ging.", "»Weiter"), words)
    }

    @Test
    fun sentenceEnd() {
        assertTrue(TextSplitter.endsSentence("ging."))
        assertTrue(TextSplitter.endsSentence("wirklich?“"))
    }

    @Test
    fun parsesMinimalEpub() {
        val bytes = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                fun put(name: String, text: String) {
                    zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry()
                }
                put("mimetype", "application/epub+zip")
                put(
                    "META-INF/container.xml",
                    """<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
                )
                put(
                    "OEBPS/content.opf",
                    """<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>Testbuch</dc:title><dc:creator>Anna Autorin</dc:creator></metadata><manifest><item id="c2" href="text/kap%202.xhtml" media-type="application/xhtml+xml"/><item id="c1" href="text/kap1.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="c1"/><itemref idref="c2"/></spine></package>""",
                )
                put("OEBPS/text/kap1.xhtml", "<html><head><title>X</title></head><body><h1>Kapitel</h1><p>Es war<br/>einmal.</p></body></html>")
                put("OEBPS/text/kap 2.xhtml", "<html><body><p>Ende<ruby>漢<rt>かん</rt></ruby></p></body></html>")
            }
        }.toByteArray()
        val book = EpubParser.parse(ByteArrayInputStream(bytes), "fallback")
        assertEquals("Testbuch", book.title)
        assertEquals("Anna Autorin", book.author)
        assertEquals(listOf("Kapitel", "Es", "war", "einmal.", "Ende漢"), book.words)
    }
}
