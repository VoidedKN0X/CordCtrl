package com.vknxworks.cordctrl.data.discord

/**
 * The web client's current build number, read the way a browser gets it: the scripts discord.com serves with its app
 * page carry it. Checked at most once a day; on failure the last known (or a recent) number is used.
 */
object BuildNumber {
    /** Finds a build number in a script ("buildNumber":"123", build_number:"123", buildNumber:123). */
    fun findIn(text: String): Int? {
        for (key in listOf("build_number", "buildNumber", "BUILD_NUMBER")) {
            var from = 0
            while (true) {
                val i = text.indexOf(key, from)
                if (i < 0) break
                val start = i + key.length
                val rest = text.substring(start, minOf(text.length, start + 24))
                val gap = rest.indexOfFirst { it in '0'..'9' }.let { if (it < 0) 99 else it }
                val digits = rest.dropWhile { it !in '0'..'9' }.takeWhile { it in '0'..'9' }
                if (gap <= 4 && digits.length in 5..8) digits.toIntOrNull()?.let { return it }
                from = start
            }
        }
        return null
    }

    /** The script addresses in the app page, in order. */
    fun scriptsIn(html: String): List<String> {
        val out = mutableListOf<String>()
        for (part in html.split("<script").drop(1)) {
            val tag = part.substringBefore('>')
            val i = tag.indexOf("src=\"")
            if (i >= 0) {
                val src = tag.substring(i + 5)
                val end = src.indexOf('"')
                if (end >= 0) out += src.substring(0, end)
            }
        }
        return out
    }
}
