package com.tikstick.app.core.whatsapp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.BaseColumns
import android.util.Log
import com.tikstick.app.data.local.TikStickDatabase
import com.tikstick.app.domain.model.StickerPack
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileNotFoundException

class StickerContentProvider : ContentProvider() {

    companion object {
        private const val TAG = "StickerContentProvider"
        const val AUTHORITY = "com.tikstick.app.stickercontentprovider"

        // UriMatcher codes
        private const val METADATA = 1
        private const val METADATA_PACK = 2
        private const val STICKERS = 3
        private const val STICKERS_ASSET = 4
        private const val STICKERS_ASSET_PACK = 5
        private const val TRAY_ICON = 6
        private const val TRAY_ICON_SINGLE = 7

        // Metadata Cursor column names
        const val STICKER_PACK_IDENTIFIER = "sticker_pack_identifier"
        const val STICKER_PACK_NAME = "sticker_pack_name"
        const val STICKER_PACK_PUBLISHER = "sticker_pack_publisher"
        const val STICKER_PACK_ICON = "sticker_pack_icon"
        const val ANDROID_PLAY_STORE_LINK = "android_play_store_link"
        const val IOS_APP_STORE_LINK = "ios_app_store_link"
        const val PUBLISHER_EMAIL = "publisher_email"
        const val PUBLISHER_WEBSITE = "publisher_website"
        const val PRIVACY_POLICY_WEBSITE = "privacy_policy_website"
        const val LICENSE_AGREEMENT_WEBSITE = "license_agreement_website"
        const val IMAGE_DATA_VERSION = "image_data_version"
        const val AVOID_CACHE = "avoid_cache"
        const val ANIMATED_STICKER_PACK = "animated_sticker_pack"

        // Sticker Cursor column names
        const val STICKER_FILE_NAME = "sticker_file_name"
        const val STICKER_PACK_ANIMATION_DATA = "sticker_pack_animation_data"
        const val STICKER_EMOJI = "sticker_emoji"

        val AUTHORITY_URI: Uri = Uri.parse("content://$AUTHORITY")

        private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "metadata", METADATA)
            addURI(AUTHORITY, "metadata/*", METADATA_PACK)
            addURI(AUTHORITY, "stickers/*", STICKERS)
            addURI(AUTHORITY, "stickers_asset/*/*", STICKERS_ASSET)
            addURI(AUTHORITY, "stickers_asset/*", STICKERS_ASSET_PACK)
            addURI(AUTHORITY, "tray_icon/*/*", TRAY_ICON)
            addURI(AUTHORITY, "tray_icon/*", TRAY_ICON_SINGLE)
        }
    }

    private lateinit var database: TikStickDatabase

    override fun onCreate(): Boolean {
        val appContext = context?.applicationContext ?: return false
        database = TikStickDatabase.getInstance(appContext)
        Log.d(TAG, "StickerContentProvider created successfully for authority: $AUTHORITY")
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val code = uriMatcher.match(uri)
        Log.d(TAG, "query: uri=$uri, match code=$code")

        return try {
            when (code) {
                METADATA -> getAllPacksMetadataCursor()
                METADATA_PACK -> {
                    val packId = uri.lastPathSegment ?: return null
                    getPackMetadataCursor(packId)
                }
                STICKERS -> {
                    val packId = uri.lastPathSegment ?: return null
                    getStickersCursor(packId)
                }
                else -> {
                    Log.w(TAG, "Unknown URI for query: $uri")
                    null
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during query for $uri", e)
            null
        }
    }

    private fun getAllPacksMetadataCursor(): Cursor {
        val cursor = MatrixCursor(
            arrayOf(
                STICKER_PACK_IDENTIFIER,
                STICKER_PACK_NAME,
                STICKER_PACK_PUBLISHER,
                STICKER_PACK_ICON,
                ANDROID_PLAY_STORE_LINK,
                IOS_APP_STORE_LINK,
                PUBLISHER_EMAIL,
                PUBLISHER_WEBSITE,
                PRIVACY_POLICY_WEBSITE,
                LICENSE_AGREEMENT_WEBSITE,
                IMAGE_DATA_VERSION,
                AVOID_CACHE,
                ANIMATED_STICKER_PACK
            )
        )

        val packs = runBlocking {
            database.getAllPacks()
        }

        for (pack in packs) {
            addPackToCursor(pack, cursor)
        }

        return cursor
    }

    private fun getPackMetadataCursor(packId: String): Cursor {
        val cursor = MatrixCursor(
            arrayOf(
                STICKER_PACK_IDENTIFIER,
                STICKER_PACK_NAME,
                STICKER_PACK_PUBLISHER,
                STICKER_PACK_ICON,
                ANDROID_PLAY_STORE_LINK,
                IOS_APP_STORE_LINK,
                PUBLISHER_EMAIL,
                PUBLISHER_WEBSITE,
                PRIVACY_POLICY_WEBSITE,
                LICENSE_AGREEMENT_WEBSITE,
                IMAGE_DATA_VERSION,
                AVOID_CACHE,
                ANIMATED_STICKER_PACK
            )
        )

        val pack = runBlocking {
            database.getPack(packId)
        }

        if (pack != null) {
            addPackToCursor(pack, cursor)
        }

        return cursor
    }

    private fun addPackToCursor(pack: StickerPack, cursor: MatrixCursor) {
        cursor.addRow(
            arrayOf<Any>(
                pack.identifier,
                pack.name,
                pack.publisher,
                pack.trayImageFileName,
                "https://play.google.com/store/apps/details?id=com.tikstick.app",
                "",
                pack.publisherEmail,
                pack.publisherWebsite,
                pack.privacyPolicyWebsite,
                pack.licenseAgreementWebsite,
                "1",
                0,
                if (pack.isAnimated) 1 else 0
            )
        )
    }

    private fun getStickersCursor(packId: String): Cursor {
        val cursor = MatrixCursor(
            arrayOf(
                STICKER_FILE_NAME,
                STICKER_PACK_ANIMATION_DATA,
                STICKER_EMOJI
            )
        )

        val stickers = runBlocking {
            database.getStickersByPack(packId)
        }

        for (sticker in stickers) {
            val emojis = if (sticker.emojis.isNotEmpty()) sticker.emojis.take(3) else listOf("✨")
            val emojiString = emojis.joinToString(",")
            cursor.addRow(
                arrayOf(
                    sticker.imageFileName,
                    "",
                    emojiString
                )
            )
        }

        return cursor
    }

    @Throws(FileNotFoundException::class)
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val matchCode = uriMatcher.match(uri)
        val ctx = context ?: throw FileNotFoundException("Context is null for URI: $uri")

        val pathSegments = uri.pathSegments
        Log.d(TAG, "openFile: uri=$uri, matchCode=$matchCode, segments=$pathSegments")

        val file: File = when (matchCode) {
            STICKERS_ASSET -> {
                if (pathSegments.size < 3) throw FileNotFoundException("Invalid sticker asset URI: $uri")
                val packId = pathSegments[1]
                val fileName = pathSegments[2]
                File(File(ctx.filesDir, "stickers/$packId"), fileName)
            }
            STICKERS_ASSET_PACK -> {
                if (pathSegments.size < 2) throw FileNotFoundException("Invalid sticker asset pack URI: $uri")
                val packId = pathSegments[1]
                File(File(ctx.filesDir, "stickers/$packId"), "tray_icon.png")
            }
            TRAY_ICON -> {
                if (pathSegments.size < 3) throw FileNotFoundException("Invalid tray icon URI: $uri")
                val packId = pathSegments[1]
                val fileName = pathSegments[2]
                File(File(ctx.filesDir, "stickers/$packId"), fileName)
            }
            TRAY_ICON_SINGLE -> {
                if (pathSegments.size < 2) throw FileNotFoundException("Invalid single tray icon URI: $uri")
                val packId = pathSegments[1].removeSuffix(".png")
                File(File(ctx.filesDir, "stickers/$packId"), "tray_icon.png")
            }
            else -> {
                // Fallback attempt based on path segments
                if (pathSegments.size >= 2) {
                    val packId = pathSegments[pathSegments.size - 2]
                    val fileName = pathSegments.last()
                    File(File(ctx.filesDir, "stickers/$packId"), fileName)
                } else {
                    throw FileNotFoundException("Unknown URI for file access: $uri")
                }
            }
        }

        if (!file.exists() || file.length() == 0L) {
            Log.e(TAG, "Requested sticker file does not exist: ${file.absolutePath}")
            throw FileNotFoundException("File not found or empty: ${file.absolutePath}")
        }

        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String? {
        val lastSegment = uri.lastPathSegment?.lowercase() ?: ""
        return when {
            lastSegment.endsWith(".png") -> "image/png"
            lastSegment.endsWith(".webp") -> "image/webp"
            else -> when (uriMatcher.match(uri)) {
                METADATA -> "vnd.android.cursor.dir/vnd.$AUTHORITY.metadata"
                METADATA_PACK -> "vnd.android.cursor.item/vnd.$AUTHORITY.metadata"
                STICKERS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.stickers"
                STICKERS_ASSET, STICKERS_ASSET_PACK -> "image/webp"
                TRAY_ICON, TRAY_ICON_SINGLE -> "image/png"
                else -> null
            }
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
