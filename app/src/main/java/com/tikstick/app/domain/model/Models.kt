package com.tikstick.app.domain.model

data class StickerPack(
    val identifier: String,
    val name: String,
    val publisher: String = "TikStick User",
    val trayImageFileName: String = "tray_icon.png",
    val publisherEmail: String = "",
    val publisherWebsite: String = "",
    val privacyPolicyWebsite: String = "",
    val licenseAgreementWebsite: String = "",
    val isAnimated: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val stickers: List<Sticker> = emptyList()
) {
    val totalStickers: Int get() = stickers.size
    val canExportToWhatsApp: Boolean get() = stickers.size in 3..30
}

data class Sticker(
    val id: Long = 0,
    val packIdentifier: String,
    val imageFileName: String,
    val emojis: List<String> = listOf("✨"),
    val sizeInBytes: Long = 0,
    val orderIndex: Int = 0
)

data class StickerValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
)
