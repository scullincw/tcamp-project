package com.scullincw.tcalendar.ics

internal object IcsText {

    fun unfold(input: String): List<String> {
        // Accept both CRLF and LF input; emit logical lines without CRLF.
        val physical = input
            .replace("\r\n", "\n")
            .split('\n')
        val out = ArrayList<String>(physical.size)
        for (line in physical) {
            if (line.isEmpty()) continue
            val first = line.firstOrNull()
            if ((first == ' ' || first == '\t') && out.isNotEmpty()) {
                out[out.lastIndex] = out.last() + line.drop(1)
            } else {
                out.add(line)
            }
        }
        return out
    }

    fun unescapeText(value: String): String {
        // Order matters: unescape escaped backslash last? Here we use a small state machine.
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                val n = value[i + 1]
                when (n) {
                    'n', 'N' -> sb.append('\n')
                    '\\' -> sb.append('\\')
                    ';' -> sb.append(';')
                    ',' -> sb.append(',')
                    else -> sb.append(n)
                }
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    fun escapeText(value: String): String {
        val sb = StringBuilder(value.length)
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                ';' -> sb.append("\\;")
                ',' -> sb.append("\\,")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    fun foldLineIfNeeded(line: String, limit: Int = 75): List<String> {
        if (line.length <= limit) return listOf(line)
        val out = ArrayList<String>()
        var idx = 0
        while (idx < line.length) {
            val end = (idx + limit).coerceAtMost(line.length)
            val chunk = line.substring(idx, end)
            if (idx == 0) out.add(chunk) else out.add(" $chunk")
            idx = end
        }
        return out
    }
}


