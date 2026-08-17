package com.tikstick.app.core.whatsapp

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsAppExporterTest {

    @Test
    fun testWhatsAppTargetProperties() {
        val wa = WhatsAppExporter.WhatsAppTarget.WHATSAPP
        assertEquals("WhatsApp", wa.title)
        assertEquals("com.whatsapp", wa.packageName)
        assertEquals("com.whatsapp.intent.action.ENABLE_STICKER_PACK", wa.primaryAction)
        assertEquals("com.whatsapp.intent.action.ENABLE_STICKER_PACK", wa.fallbackAction)

        val w4b = WhatsAppExporter.WhatsAppTarget.WHATSAPP_BUSINESS
        assertEquals("WhatsApp Business", w4b.title)
        assertEquals("com.whatsapp.w4b", w4b.packageName)
        assertEquals("com.whatsapp.w4b.intent.action.ENABLE_STICKER_PACK", w4b.primaryAction)
        assertEquals("com.whatsapp.intent.action.ENABLE_STICKER_PACK", w4b.fallbackAction)
    }

    @Test
    fun testConstants() {
        assertEquals("sticker_pack_id", WhatsAppExporter.EXTRA_STICKER_PACK_ID)
        assertEquals("sticker_pack_authority", WhatsAppExporter.EXTRA_STICKER_PACK_AUTHORITY)
        assertEquals("sticker_pack_name", WhatsAppExporter.EXTRA_STICKER_PACK_NAME)
        assertEquals("com.whatsapp", WhatsAppExporter.PACKAGE_WHATSAPP)
        assertEquals("com.whatsapp.w4b", WhatsAppExporter.PACKAGE_WHATSAPP_BUSINESS)
        assertEquals("com.tikstick.app.stickercontentprovider", StickerContentProvider.AUTHORITY)
    }
}
