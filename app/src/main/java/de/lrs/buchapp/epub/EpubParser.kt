package de.lrs.buchapp.epub

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser
import java.io.InputStream
import java.net.URLDecoder
import java.util.zip.ZipInputStream

data class ParsedBook(
    val title: String,
    val author: String,
    val words: List<String>,
)

/**
 * Minimaler EPUB-Parser: liest container.xml, die OPF-Datei und alle Kapitel in
 * Lesereihenfolge (Spine) und wandelt deren Text in eine Wortliste um.
 */
object EpubParser {

    fun parse(input: InputStream, fallbackTitle: String): ParsedBook {
        val entries = readZip(input)
        val container = entries["META-INF/container.xml"]
            ?: throw IllegalArgumentException("Keine gültige EPUB-Datei (container.xml fehlt).")
        val containerDoc = Jsoup.parse(container.toString(Charsets.UTF_8), "", Parser.xmlParser())
        val opfPath = containerDoc.selectFirst("rootfile")?.attr("full-path")
            ?: throw IllegalArgumentException("Keine gültige EPUB-Datei (OPF fehlt).")
        val opfBytes = entries[opfPath] ?: throw IllegalArgumentException("OPF-Datei nicht gefunden: $opfPath")
        val opf = Jsoup.parse(opfBytes.toString(Charsets.UTF_8), "", Parser.xmlParser())
        val baseDir = opfPath.substringBeforeLast('/', "")

        val title = opf.metaText("dc|title", "title").ifBlank { fallbackTitle }
        val author = opf.metaText("dc|creator", "creator")

        val manifest = opf.select("manifest > item").associate { item ->
            item.attr("id") to item
        }
        val spineHrefs = opf.select("spine > itemref").mapNotNull { ref ->
            manifest[ref.attr("idref")]?.takeIf { ref.attr("linear") != "no" }?.attr("href")
        }.ifEmpty {
            manifest.values.filter { it.attr("media-type").contains("html") }.map { it.attr("href") }
        }

        val words = ArrayList<String>()
        for (href in spineHrefs) {
            val path = resolve(baseDir, href)
            val bytes = entries[path] ?: continue
            words += TextSplitter.split(extractText(bytes.toString(Charsets.UTF_8)))
        }
        return ParsedBook(title = title.trim(), author = author.trim(), words = words)
    }

    internal fun extractText(html: String): String {
        val doc = Jsoup.parse(html)
        doc.select("script, style, rt, rp, nav[epub|type=toc], head").remove()
        // Absatzumbrüche als Leerzeichen erhalten, damit Wörter nicht zusammenkleben.
        doc.select("br").after(" ")
        doc.select("p, div, h1, h2, h3, h4, h5, h6, li, blockquote, section, td").append(" ")
        return doc.body()?.text() ?: ""
    }

    private fun Document.metaText(vararg selectors: String): String {
        for (s in selectors) {
            val t = runCatching { selectFirst(s)?.text() }.getOrNull()
            if (!t.isNullOrBlank()) return t
        }
        // Fallback für Namespaces, die der Selektor nicht auflöst.
        return getAllElements().firstOrNull { el ->
            selectors.any { sel -> el.tagName().equals(sel.substringAfter('|').let { "dc:$it" }, true) }
        }?.text().orEmpty()
    }

    private fun resolve(baseDir: String, href: String): String {
        val clean = URLDecoder.decode(href.substringBefore('#'), "UTF-8")
        val parts = ArrayList<String>()
        if (baseDir.isNotEmpty()) parts += baseDir.split('/')
        for (p in clean.split('/')) {
            when (p) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
                else -> parts += p
            }
        }
        return parts.joinToString("/")
    }

    private fun readZip(input: InputStream): Map<String, ByteArray> {
        val map = HashMap<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) map[entry.name] = zip.readBytes()
            }
        }
        return map
    }
}
