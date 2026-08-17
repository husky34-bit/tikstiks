package com.tikstick.app.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class AnimatedWebpEncoderTest {

    @Test
    fun testExtractFrameSubChunksStripsOuterRiffAndVp8x() {
        // Construct a synthetic RIFF WebP byte array containing VP8X + ALPH + VP8
        val stream = ByteArrayOutputStream()

        // Write RIFF header
        stream.write("RIFF".toByteArray(Charsets.US_ASCII))
        val riffSizePos = stream.size()
        // Dummy 4 bytes for size
        stream.write(byteArrayOf(0, 0, 0, 0))
        stream.write("WEBP".toByteArray(Charsets.US_ASCII))

        // Write VP8X chunk (10 bytes payload)
        stream.write("VP8X".toByteArray(Charsets.US_ASCII))
        stream.write(byteArrayOf(10, 0, 0, 0)) // 10 bytes LE
        stream.write(ByteArray(10)) // 10 bytes dummy VP8X payload

        // Write ALPH chunk (4 bytes payload)
        val alphaPayload = byteArrayOf(1, 2, 3, 4)
        stream.write("ALPH".toByteArray(Charsets.US_ASCII))
        stream.write(byteArrayOf(4, 0, 0, 0)) // 4 bytes LE
        stream.write(alphaPayload)

        // Write VP8  chunk (6 bytes payload)
        val vp8Payload = byteArrayOf(10, 20, 30, 40, 50, 60)
        stream.write("VP8 ".toByteArray(Charsets.US_ASCII))
        stream.write(byteArrayOf(6, 0, 0, 0)) // 6 bytes LE
        stream.write(vp8Payload)

        val fullWebpBytes = stream.toByteArray()

        // Call extractFrameSubChunks
        val extracted = AnimatedWebpEncoder.extractFrameSubChunks(fullWebpBytes)

        // Extracted should NOT contain "RIFF" or "VP8X"
        val extractedString = String(extracted, Charsets.US_ASCII)
        assertTrue("Extracted bytes should contain ALPH chunk", extractedString.contains("ALPH"))
        assertTrue("Extracted bytes should contain VP8 chunk", extractedString.contains("VP8 "))
        assertTrue("Extracted bytes should NOT contain VP8X chunk", !extractedString.contains("VP8X"))
        assertTrue("Extracted bytes should NOT contain RIFF", !extractedString.contains("RIFF"))

        // Total expected size = (8 header + 4 ALPH) + (8 header + 6 VP8) = 26 bytes
        assertEquals(26, extracted.size)
    }

    @Test
    fun testExtractFrameSubChunksHandlesRawLosslessVp8L() {
        val stream = ByteArrayOutputStream()
        stream.write("RIFF".toByteArray(Charsets.US_ASCII))
        stream.write(byteArrayOf(0, 0, 0, 0))
        stream.write("WEBP".toByteArray(Charsets.US_ASCII))

        // VP8L chunk (8 bytes payload)
        val vp8lPayload = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        stream.write("VP8L".toByteArray(Charsets.US_ASCII))
        stream.write(byteArrayOf(8, 0, 0, 0))
        stream.write(vp8lPayload)

        val fullBytes = stream.toByteArray()
        val extracted = AnimatedWebpEncoder.extractFrameSubChunks(fullBytes)

        val extractedString = String(extracted, Charsets.US_ASCII)
        assertTrue("Extracted bytes should contain VP8L chunk", extractedString.contains("VP8L"))
        assertEquals(16, extracted.size) // 8 header + 8 payload
    }
}
