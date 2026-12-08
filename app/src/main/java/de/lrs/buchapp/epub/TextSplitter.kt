package de.lrs.buchapp.epub

object TextSplitter {
    private val whitespace = Regex("[\\s\\u00A0\\u2007\\u202F]+")
    private val openingChars = setOf('„', '“', '"', '»', '«', '‚', '‘', '(', '[', '{', '¿', '¡')

    /**
     * Zerlegt Text in Wörter. Satzzeichen, die allein stehen (z. B. „–“ oder „»“),
     * werden an das benachbarte Wort angehängt, damit jedes Tippen ein echtes Wort zeigt.
     */
    fun split(text: String): List<String> {
        val raw = text.split(whitespace).filter { it.isNotEmpty() }
        val result = ArrayList<String>(raw.size)
        var pendingPrefix = ""
        for (token in raw) {
            val hasContent = token.any { it.isLetterOrDigit() }
            when {
                hasContent -> {
                    result.add(pendingPrefix + token)
                    pendingPrefix = ""
                }
                token.all { it in openingChars } -> pendingPrefix += token
                result.isNotEmpty() -> result[result.size - 1] = result.last() + " " + token
                else -> pendingPrefix += "$token "
            }
        }
        if (pendingPrefix.isNotBlank()) {
            if (result.isEmpty()) result.add(pendingPrefix.trim()) else result[result.size - 1] = result.last() + pendingPrefix.trimEnd()
        }
        return result
    }

    /** true, wenn das Wort einen Satz beendet. */
    fun endsSentence(word: String): Boolean {
        val trimmed = word.trimEnd('"', '“', '”', '«', '»', '’', '\'', ')', ']')
        return trimmed.endsWith('.') || trimmed.endsWith('!') || trimmed.endsWith('?') ||
            trimmed.endsWith('…') || trimmed.endsWith(':')
    }
}
