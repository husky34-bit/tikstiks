package com.tikstick.app.core.tiktok

import android.content.Context
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Manages TikTok session cookies to allow a single login that persists across app sessions.
 */
object TikTokSessionManager {

    private const val TAG = "TikTokSessionManager"
    private const val PREFS_FILE = "tiktok_session_prefs"
    private const val KEY_COOKIES = "session_cookies"
    private const val KEY_SESSION_TIMESTAMP = "session_timestamp"
    private const val KEY_USER_ID = "tiktok_user_id"

    // Session expires after 30 days of inactivity
    private const val SESSION_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000

    val TIKTOK_DOMAINS = listOf(
        "https://www.tiktok.com",
        "https://tiktok.com",
        "https://api.tiktok.com",
        "https://api16-normal-c-useast1a.tiktokv.com",
        "https://m.tiktok.com"
    )

    private fun getPrefs(context: Context) = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        Log.w(TAG, "Encrypted prefs unavailable, using regular: ${e.message}")
        context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
    }

    /**
     * Inspects a cookie string to check if it contains any valid authenticated TikTok session token.
     */
    fun hasValidLoginCookies(cookieStr: String?): Boolean {
        if (cookieStr.isNullOrBlank()) return false
        val keys = listOf("sessionid=", "sessionid_ss=", "sid_tt=", "uid_tt=", "sid_guard=", "passport_csrf_token=")
        return keys.any { cookieStr.contains(it, ignoreCase = true) }
    }

    /**
     * Checks if the active WebView cookies or saved preferences have a valid session.
     */
    fun isSessionActive(context: Context): Boolean {
        // Check live CookieManager first
        val liveCookie = CookieManager.getInstance().getCookie("https://www.tiktok.com")
        if (hasValidLoginCookies(liveCookie)) {
            return true
        }

        // Check saved preferences
        val prefs = getPrefs(context)
        val cookies = prefs.getString(KEY_COOKIES, null) ?: return false
        val timestamp = prefs.getLong(KEY_SESSION_TIMESTAMP, 0L)
        val age = System.currentTimeMillis() - timestamp
        return cookies.isNotBlank() && age < SESSION_MAX_AGE_MS && hasValidLoginCookies(cookies)
    }

    /**
     * Saves all TikTok domain cookies from the WebView to storage.
     */
    fun saveSessionFromWebView(context: Context, webView: WebView? = null) {
        val cookieManager = CookieManager.getInstance()
        cookieManager.flush()
        val allCookies = StringBuilder()

        for (domain in TIKTOK_DOMAINS) {
            val domainCookies = cookieManager.getCookie(domain) ?: continue
            if (domainCookies.isNotBlank()) {
                allCookies.append("$domain:::$domainCookies\n")
            }
        }

        val wwwCookies = cookieManager.getCookie("https://www.tiktok.com") ?: ""
        val userIdMatch = Regex("(?:uid|user_id|uid_tt)=([^;]+)").find(wwwCookies)
        val userId = userIdMatch?.groupValues?.get(1) ?: ""

        getPrefs(context).edit()
            .putString(KEY_COOKIES, allCookies.toString())
            .putLong(KEY_SESSION_TIMESTAMP, System.currentTimeMillis())
            .putString(KEY_USER_ID, userId)
            .apply()

        Log.d(TAG, "TikTok Session saved. Extracted User ID: $userId, HasSession: ${hasValidLoginCookies(allCookies.toString())}")
    }

    /**
     * Restores cookies from encrypted storage into the WebView CookieManager.
     */
    fun restoreSessionToWebView(context: Context) {
        val prefs = getPrefs(context)
        val cookieData = prefs.getString(KEY_COOKIES, null) ?: return

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)

        for (line in cookieData.lines()) {
            if (line.isBlank()) continue
            val parts = line.split(":::", limit = 2)
            if (parts.size == 2) {
                val domain = parts[0]
                val cookies = parts[1]
                for (cookie in cookies.split(";")) {
                    val trimmed = cookie.trim()
                    if (trimmed.isNotEmpty()) {
                        cookieManager.setCookie(domain, trimmed)
                        // Also broadcast session cookies to all relevant TikTok domains
                        cookieManager.setCookie("https://www.tiktok.com", "$trimmed; Domain=.tiktok.com; Path=/")
                        cookieManager.setCookie("https://tiktok.com", "$trimmed; Domain=.tiktok.com; Path=/")
                        cookieManager.setCookie("https://m.tiktok.com", "$trimmed; Domain=.tiktok.com; Path=/")
                    }
                }
            }
        }
        cookieManager.flush()
        Log.d(TAG, "TikTok Session restored to WebView across domains")
    }

    fun getCookieHeader(context: Context, domain: String = "https://www.tiktok.com"): String? {
        restoreSessionToWebView(context)
        return CookieManager.getInstance().getCookie(domain)?.takeIf { it.isNotBlank() }
    }

    fun clearSession(context: Context) {
        getPrefs(context).edit().clear().apply()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        Log.d(TAG, "TikTok Session cleared")
    }

    fun touchSession(context: Context) {
        val prefs = getPrefs(context)
        if (prefs.getString(KEY_COOKIES, null) != null) {
            prefs.edit().putLong(KEY_SESSION_TIMESTAMP, System.currentTimeMillis()).apply()
        }
    }
}
