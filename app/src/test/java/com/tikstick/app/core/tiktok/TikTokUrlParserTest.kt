package com.tikstick.app.core.tiktok

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokUrlParserTest {

    @Test
    fun testExtractShortUrl() {
        val text = "¡Mira este video increíble! https://vm.tiktok.com/ZMe7x8Y9z/ te va a encantar"
        val extracted = TikTokUrlParser.extractUrl(text)
        assertNotNull(extracted)
        assertEquals("https://vm.tiktok.com/ZMe7x8Y9z/", extracted)
    }

    @Test
    fun testExtractWebUrl() {
        val text = "https://www.tiktok.com/@user123/video/7123456789012345678?is_from_webapp=1"
        val extracted = TikTokUrlParser.extractUrl(text)
        assertNotNull(extracted)
        assertTrue(extracted!!.startsWith("https://www.tiktok.com/@user123/video/7123456789012345678"))
    }

    @Test
    fun testExtractVtUrl() {
        val text = "Check out https://vt.tiktok.com/ZS8yX9aBc/"
        val extracted = TikTokUrlParser.extractUrl(text)
        assertNotNull(extracted)
        assertEquals("https://vt.tiktok.com/ZS8yX9aBc/", extracted)
    }

    @Test
    fun testNoUrlReturnsNull() {
        val text = "Este texto no tiene ningún enlace de TikTok."
        val extracted = TikTokUrlParser.extractUrl(text)
        assertNull(extracted)
    }

    @Test
    fun testIsTikTokUrl() {
        assertTrue(TikTokUrlParser.isTikTokUrl("https://vm.tiktok.com/abc/"))
        assertTrue(TikTokUrlParser.isTikTokUrl("https://www.tiktok.com/@creator/video/123"))
        assertFalse(TikTokUrlParser.isTikTokUrl("https://youtube.com/watch?v=123"))
    }
}
