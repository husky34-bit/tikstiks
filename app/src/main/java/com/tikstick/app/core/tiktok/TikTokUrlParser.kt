package com.tikstick.app.core.tiktok

import java.util.regex.Pattern

object TikTokUrlParser {

    private val URL_REGEX = Pattern.compile(
        "(https?://(?:www\\.|vm\\.|vt\\.|m\\.)?tiktok\\.com/[^\\s]+)",
        Pattern.CASE_INSENSITIVE
    )

    /**
     * Extracts a TikTok URL from any text (e.g. shared text from the TikTok app).
     */
    fun extractUrl(text: String): String? {
        val matcher = URL_REGEX.matcher(text)
        return if (matcher.find()) {
            val url = matcher.group(1) ?: return null
            // Strip trailing query parameters that might break parsing or punctuation
            url.trim().trimEnd('.', ',', '!', '?', ';', ')')
        } else {
            null
        }
    }

    /**
     * Checks if a URL belongs to TikTok.
     */
    fun isTikTokUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("tiktok.com/") || lower.contains("vm.tiktok.com/") || lower.contains("vt.tiktok.com/")
    }
}
