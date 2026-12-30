package id.universal.keyboard.core

import java.security.MessageDigest

/** Large-text integrity: checksum, counters, chunking. Pure logic, unit-tested. */
object TextIntegrity {
    const val MAX_CLIPBOARD_BYTES = 5 * 1024 * 1024 // 5 MB hard cap per item
    const val CHUNK_CHARS = 8_000

    fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun verify(text: String, expectedSha256: String): Boolean =
        sha256(text).equals(expectedSha256, ignoreCase = true)

    fun byteSize(text: String): Int = text.toByteArray(Charsets.UTF_8).size

    fun charCount(text: String): Int = text.codePointCount(0, text.length)

    fun wordCount(text: String): Int =
        text.split(Regex("\\s+")).count { it.isNotEmpty() }

    fun lineCount(text: String): Int = if (text.isEmpty()) 0 else text.count { it == '\n' } + 1

    fun isTooLarge(text: String): Boolean = byteSize(text) > MAX_CLIPBOARD_BYTES

    /** Split without breaking surrogate pairs (emoji) at chunk boundaries. */
    fun chunks(text: String, chunkChars: Int = CHUNK_CHARS): List<String> {
        require(chunkChars > 0)
        if (text.length <= chunkChars) return listOf(text)
        val out = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + chunkChars, text.length)
            if (end < text.length && Character.isHighSurrogate(text[end - 1])) end--
            if (end <= start) end = minOf(start + chunkChars, text.length)
            out += text.substring(start, end)
            start = end
        }
        return out
    }

    fun preview(text: String, maxChars: Int = 280): String {
        val flat = text.replace("\n", " ⏎ ")
        return if (flat.length <= maxChars) flat else flat.take(maxChars) + "…"
    }

    fun humanSize(bytes: Int): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
        else -> "%.2f MB".format(bytes / (1024.0 * 1024.0))
    }
}

/** Macro expansion with simple placeholders: {{date}} {{time}} {{clipboard}} */
object MacroEngine {
    fun expand(template: String, clipboard: String = "", nowMs: Long = System.currentTimeMillis()): String {
        val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(nowMs))
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(nowMs))
        return template
            .replace("{{date}}", date)
            .replace("{{time}}", time)
            .replace("{{clipboard}}", clipboard)
    }

    fun validate(name: String, body: String): String? = when {
        name.isBlank() -> "Nama macro tidak boleh kosong"
        body.isEmpty() -> "Isi macro tidak boleh kosong"
        TextIntegrity.isTooLarge(body) -> "Macro melebihi batas 5 MB"
        else -> null
    }
}
