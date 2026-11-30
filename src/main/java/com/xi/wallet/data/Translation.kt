package com.xi.wallet.data

import java.nio.charset.StandardCharsets
import java.util.Locale

private fun decodeStrings(bytes: ByteArray): String {
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16LE)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16BE)
    }
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
        return bytes.copyOfRange(3, bytes.size).toString(StandardCharsets.UTF_8)
    }
    return bytes.toString(StandardCharsets.UTF_8)
}

fun parseStrings(bytes: ByteArray): Map<String, String> {
    val text = decodeStrings(bytes)
    val result = mutableMapOf<String, String>()

    var i = 0
    val n = text.length

    fun skipWhitespaceAndComments() {
        while (i < n) {
            when {
                text[i].isWhitespace() -> i++
                text.startsWith("/*", i) -> {
                    val end = text.indexOf("*/", i + 2)
                    i = if (end < 0) n else end + 2
                }
                text.startsWith("//", i) -> {
                    val end = text.indexOf('\n', i + 2)
                    i = if (end < 0) n else end + 1
                }
                else -> return
            }
        }
    }

    fun readQuoted(): String? {
        skipWhitespaceAndComments()
        if (i >= n || text[i] != '"') return null
        i++
        val out = StringBuilder()
        while (i < n) {
            val c = text[i]
            when (c) {
                '"' -> {
                    i++
                    return out.toString()
                }
                '\\' -> {
                    i++
                    if (i >= n) return null
                    when (val esc = text[i]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        '"' -> out.append('"')
                        '\\' -> out.append('\\')
                        else -> out.append(esc)
                    }
                    i++
                }
                '\n' -> return null
                else -> {
                    out.append(c)
                    i++
                }
            }
        }
        return null
    }

    while (i < n) {
        skipWhitespaceAndComments()
        if (i >= n) break
        val key = readQuoted() ?: break
        skipWhitespaceAndComments()
        if (i >= n || text[i] != '=') continue
        i++
        val value = readQuoted() ?: continue
        skipWhitespaceAndComments()
        if (i < n && text[i] == ';') i++
        result[key] = value
    }

    return result
}

fun buildTranslation(files: Map<String, ByteArray>): Map<String, String> {
    val tags = files.keys.mapNotNull { name ->
        if (name.endsWith(".lproj/pass.strings")) name.removeSuffix(".lproj/pass.strings") else null
    }
    val locale = Locale.getDefault()
    val full = locale.toLanguageTag().replace('_', '-')
    val tag = tags.firstOrNull { it.equals(full, ignoreCase = true) }
        ?: tags.firstOrNull { it.equals(locale.language, ignoreCase = true) }
        ?: tags.firstOrNull { it.startsWith(locale.language, ignoreCase = true) }
        ?: tags.firstOrNull { it.startsWith("en", ignoreCase = true) }
        ?: tags.firstOrNull()
        ?: return emptyMap()
    val bytes = files["$tag.lproj/pass.strings"] ?: return emptyMap()
    return parseStrings(bytes)
}
