package com.tikstick.app.core.whatsapp

import com.tikstick.app.domain.model.Sticker
import com.tikstick.app.domain.model.StickerPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StickerPackValidatorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testPackWithLessThanThreeStickersIsInvalid() {
        val packDir = tempFolder.newFolder("pack_1")
        val trayFile = File(packDir, "tray_icon.png").apply { writeBytes(ByteArray(100)) }

        val sticker1 = Sticker(1, "pack_1", "s1.webp", listOf("🔥"), 2048, 0)
        val sticker2 = Sticker(2, "pack_1", "s2.webp", listOf("🚀"), 2048, 1)

        File(packDir, "s1.webp").writeBytes(ByteArray(2048))
        File(packDir, "s2.webp").writeBytes(ByteArray(2048))

        val pack = StickerPack(
            identifier = "pack_1",
            name = "Test Pack",
            publisher = "TikStick",
            trayImageFileName = "tray_icon.png",
            stickers = listOf(sticker1, sticker2)
        )

        assertFalse("Pack with 2 stickers should not be exportable", pack.canExportToWhatsApp)
        val result = StickerPackValidator.validatePack(pack, packDir)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("al menos 3 stickers") })
    }

    @Test
    fun testPackLimits() {
        assertEquals(3, StickerPackValidator.MIN_STICKERS_PER_PACK)
        assertEquals(30, StickerPackValidator.MAX_STICKERS_PER_PACK)
        assertEquals(100 * 1024L, StickerPackValidator.MAX_STATIC_STICKER_SIZE_BYTES)
        assertEquals(500 * 1024L, StickerPackValidator.MAX_ANIMATED_STICKER_SIZE_BYTES)
        assertEquals(50 * 1024L, StickerPackValidator.MAX_TRAY_ICON_SIZE_BYTES)
    }

    @Test
    fun testAnimatedWebpDetection() {
        // Create mock static WebP bytes
        val staticWebp = ByteArray(100).apply {
            this[0] = 'R'.code.toByte()
            this[1] = 'I'.code.toByte()
            this[2] = 'F'.code.toByte()
            this[3] = 'F'.code.toByte()
            this[8] = 'W'.code.toByte()
            this[9] = 'E'.code.toByte()
            this[10] = 'B'.code.toByte()
            this[11] = 'P'.code.toByte()
            // VP8 chunk
            this[12] = 'V'.code.toByte()
            this[13] = 'P'.code.toByte()
            this[14] = '8'.code.toByte()
            this[15] = ' '.code.toByte()
            this[16] = 20 // size
        }
        assertFalse(StickerPackValidator.isAnimatedWebpBytes(staticWebp))

        // Create mock animated WebP bytes (ANIM chunk)
        val animWebp = ByteArray(100).apply {
            this[0] = 'R'.code.toByte()
            this[1] = 'I'.code.toByte()
            this[2] = 'F'.code.toByte()
            this[3] = 'F'.code.toByte()
            this[8] = 'W'.code.toByte()
            this[9] = 'E'.code.toByte()
            this[10] = 'B'.code.toByte()
            this[11] = 'P'.code.toByte()
            // ANIM chunk
            this[12] = 'A'.code.toByte()
            this[13] = 'N'.code.toByte()
            this[14] = 'I'.code.toByte()
            this[15] = 'M'.code.toByte()
            this[16] = 6 // size
        }
        assertTrue(StickerPackValidator.isAnimatedWebpBytes(animWebp))

        // Create mock animated WebP bytes (VP8X with anim flag bit 1)
        val vp8xAnimWebp = ByteArray(100).apply {
            this[0] = 'R'.code.toByte()
            this[1] = 'I'.code.toByte()
            this[2] = 'F'.code.toByte()
            this[3] = 'F'.code.toByte()
            this[8] = 'W'.code.toByte()
            this[9] = 'E'.code.toByte()
            this[10] = 'B'.code.toByte()
            this[11] = 'P'.code.toByte()
            // VP8X chunk
            this[12] = 'V'.code.toByte()
            this[13] = 'P'.code.toByte()
            this[14] = '8'.code.toByte()
            this[15] = 'X'.code.toByte()
            this[16] = 10 // size
            this[20] = 0x02 // Animation bit set
        }
        assertTrue(StickerPackValidator.isAnimatedWebpBytes(vp8xAnimWebp))
    }

    @Test
    fun testAnimatedPackFailsWithStaticSticker() {
        val packDir = tempFolder.newFolder("pack_anim_mixed")
        File(packDir, "tray_icon.png").writeBytes(ByteArray(100))

        val staticWebp = ByteArray(100).apply {
            this[0] = 'R'.code.toByte()
            this[1] = 'I'.code.toByte()
            this[2] = 'F'.code.toByte()
            this[3] = 'F'.code.toByte()
            this[8] = 'W'.code.toByte()
            this[9] = 'E'.code.toByte()
            this[10] = 'B'.code.toByte()
            this[11] = 'P'.code.toByte()
            this[12] = 'V'.code.toByte()
            this[13] = 'P'.code.toByte()
            this[14] = '8'.code.toByte()
            this[15] = ' '.code.toByte()
        }

        File(packDir, "s1.webp").writeBytes(staticWebp)
        File(packDir, "s2.webp").writeBytes(staticWebp)
        File(packDir, "s3.webp").writeBytes(staticWebp)

        val pack = StickerPack(
            identifier = "pack_anim_mixed",
            name = "Anim Mixed",
            publisher = "TikStick",
            trayImageFileName = "tray_icon.png",
            isAnimated = true,
            stickers = listOf(
                Sticker(1, "pack_anim_mixed", "s1.webp", listOf("🔥"), 100, 0),
                Sticker(2, "pack_anim_mixed", "s2.webp", listOf("🔥"), 100, 1),
                Sticker(3, "pack_anim_mixed", "s3.webp", listOf("🔥"), 100, 2)
            )
        )

        val result = StickerPackValidator.validatePack(pack, packDir)
        assertFalse("Animated pack with static stickers must fail validation", result.isValid)
        assertTrue(result.errors.any { it.contains("pack animado") })
    }
}
