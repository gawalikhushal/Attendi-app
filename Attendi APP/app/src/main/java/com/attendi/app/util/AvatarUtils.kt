package com.attendi.app.util

object AvatarUtils {

    /**
     * Generates 2-letter uppercase initials from a person's full name.
     * Strips academic/honorific prefixes (Prof., Dr., Mr., Mrs., Ms.) even when joined without space,
     * splits on spaces/dots, and uses First + Last token initials:
     *  - "Khushal Gawali" -> "KG"
     *  - "Prasad Adityaraj Kameshwar" -> "PK"
     *  - "Prof.Maheshwari R. Bhalshankar" -> "MB"
     */
    fun generateInitials(name: String, fallback: String = "US"): String {
        val cleaned = name.trim()
            .replace(Regex("^(?:prof|dr|mrs|mr|ms)(?:\\.|\\s+|$)\\s*", RegexOption.IGNORE_CASE), "")
            .trim()

        val tokens = cleaned
            .split(Regex("[\\s.]+"))
            .map { it.replace(Regex("[^a-zA-Z0-9]"), "") }
            .filter { it.isNotBlank() }

        return when {
            tokens.size >= 2 -> "${tokens.first().first().uppercaseChar()}${tokens.last().first().uppercaseChar()}"
            tokens.size == 1 -> tokens[0].take(2).uppercase()
            else -> fallback
        }
    }

    /**
     * Converts Google Drive sharing links (/file/d/<ID>/view or open?id=<ID>)
     * into direct image thumbnail URLs so Coil loads them fast & reliably.
     */
    fun normalizePhotoUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()

        val fileMatch = Regex("drive\\.google\\.com/file/d/([a-zA-Z0-9_-]+)").find(trimmed)
        if (fileMatch != null) {
            val fileId = fileMatch.groupValues[1]
            return "https://drive.google.com/thumbnail?id=$fileId&sz=w400"
        }

        val openMatch = Regex("drive\\.google\\.com/(?:open|uc)\\?[^#]*[?&]?id=([a-zA-Z0-9_-]+)").find(trimmed)
        if (openMatch != null) {
            val fileId = openMatch.groupValues[1]
            return "https://drive.google.com/thumbnail?id=$fileId&sz=w400"
        }

        return trimmed
    }
}
