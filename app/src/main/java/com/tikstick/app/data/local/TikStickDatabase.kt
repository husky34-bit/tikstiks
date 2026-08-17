package com.tikstick.app.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.tikstick.app.domain.model.Sticker
import com.tikstick.app.domain.model.StickerPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class TikStickDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    private val _databaseUpdates = MutableStateFlow(System.currentTimeMillis())

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sticker_packs (
                identifier TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                publisher TEXT NOT NULL,
                tray_image_file_name TEXT NOT NULL,
                publisher_email TEXT,
                publisher_website TEXT,
                privacy_policy_website TEXT,
                license_agreement_website TEXT,
                is_animated INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS stickers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                pack_identifier TEXT NOT NULL,
                image_file_name TEXT NOT NULL,
                emojis TEXT NOT NULL,
                size_in_bytes INTEGER NOT NULL DEFAULT 0,
                order_index INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY (pack_identifier) REFERENCES sticker_packs(identifier) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS stickers")
        db.execSQL("DROP TABLE IF EXISTS sticker_packs")
        onCreate(db)
    }

    private fun notifyChanged() {
        _databaseUpdates.value = System.currentTimeMillis()
    }

    suspend fun getAllPacks(): List<StickerPack> = withContext(Dispatchers.IO) {
        val packs = mutableListOf<StickerPack>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM sticker_packs ORDER BY created_at DESC", null)
        cursor.use { c ->
            while (c.moveToNext()) {
                val packId = c.getString(c.getColumnIndexOrThrow("identifier"))
                val stickers = getStickersForPack(packId, db)
                packs.add(readPackFromCursor(c, stickers))
            }
        }
        packs
    }

    fun getAllPacksFlow(): Flow<List<StickerPack>> {
        return _databaseUpdates.asStateFlow().map {
            getAllPacks()
        }
    }

    suspend fun getPack(identifier: String): StickerPack? = withContext(Dispatchers.IO) {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT * FROM sticker_packs WHERE identifier = ? LIMIT 1",
            arrayOf(identifier)
        )
        cursor.use { c ->
            if (c.moveToNext()) {
                val stickers = getStickersForPack(identifier, db)
                return@withContext readPackFromCursor(c, stickers)
            }
        }
        null
    }

    fun getPackFlow(identifier: String): Flow<StickerPack?> {
        return _databaseUpdates.asStateFlow().map {
            getPack(identifier)
        }
    }

    private fun getStickersForPack(packId: String, db: SQLiteDatabase): List<Sticker> {
        val list = mutableListOf<Sticker>()
        val cursor = db.rawQuery(
            "SELECT * FROM stickers WHERE pack_identifier = ? ORDER BY order_index ASC",
            arrayOf(packId)
        )
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(readStickerFromCursor(c))
            }
        }
        return list
    }

    suspend fun getStickersByPack(packId: String): List<Sticker> = withContext(Dispatchers.IO) {
        val db = readableDatabase
        getStickersForPack(packId, db)
    }

    suspend fun insertPack(pack: StickerPack) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("identifier", pack.identifier)
            put("name", pack.name)
            put("publisher", pack.publisher)
            put("tray_image_file_name", pack.trayImageFileName)
            put("publisher_email", pack.publisherEmail)
            put("publisher_website", pack.publisherWebsite)
            put("privacy_policy_website", pack.privacyPolicyWebsite)
            put("license_agreement_website", pack.licenseAgreementWebsite)
            put("is_animated", if (pack.isAnimated) 1 else 0)
            put("created_at", pack.createdAt)
        }
        db.insertWithOnConflict(
            "sticker_packs",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
        notifyChanged()
    }

    suspend fun updatePackIsAnimated(identifier: String, isAnimated: Boolean) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("is_animated", if (isAnimated) 1 else 0)
        }
        db.update("sticker_packs", values, "identifier = ?", arrayOf(identifier))
        notifyChanged()
    }

    suspend fun deletePack(identifier: String) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.delete("stickers", "pack_identifier = ?", arrayOf(identifier))
        db.delete("sticker_packs", "identifier = ?", arrayOf(identifier))
        notifyChanged()
    }

    suspend fun insertSticker(sticker: Sticker): Long = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("pack_identifier", sticker.packIdentifier)
            put("image_file_name", sticker.imageFileName)
            put("emojis", sticker.emojis.joinToString("||"))
            put("size_in_bytes", sticker.sizeInBytes)
            put("order_index", sticker.orderIndex)
        }
        val id = db.insert("stickers", null, values)
        notifyChanged()
        id
    }

    suspend fun deleteSticker(id: Long) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.delete("stickers", "id = ?", arrayOf(id.toString()))
        notifyChanged()
    }

    private fun readPackFromCursor(cursor: Cursor, stickers: List<Sticker>): StickerPack {
        return StickerPack(
            identifier = cursor.getString(cursor.getColumnIndexOrThrow("identifier")),
            name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
            publisher = cursor.getString(cursor.getColumnIndexOrThrow("publisher")),
            trayImageFileName = cursor.getString(cursor.getColumnIndexOrThrow("tray_image_file_name")),
            publisherEmail = cursor.getString(cursor.getColumnIndexOrThrow("publisher_email")) ?: "",
            publisherWebsite = cursor.getString(cursor.getColumnIndexOrThrow("publisher_website")) ?: "",
            privacyPolicyWebsite = cursor.getString(cursor.getColumnIndexOrThrow("privacy_policy_website")) ?: "",
            licenseAgreementWebsite = cursor.getString(cursor.getColumnIndexOrThrow("license_agreement_website")) ?: "",
            isAnimated = cursor.getInt(cursor.getColumnIndexOrThrow("is_animated")) == 1,
            createdAt = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
            stickers = stickers
        )
    }

    private fun readStickerFromCursor(cursor: Cursor): Sticker {
        val rawEmojis = cursor.getString(cursor.getColumnIndexOrThrow("emojis")) ?: ""
        val emojis = if (rawEmojis.isNotBlank()) rawEmojis.split("||") else listOf("✨")
        return Sticker(
            id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
            packIdentifier = cursor.getString(cursor.getColumnIndexOrThrow("pack_identifier")),
            imageFileName = cursor.getString(cursor.getColumnIndexOrThrow("image_file_name")),
            emojis = emojis,
            sizeInBytes = cursor.getLong(cursor.getColumnIndexOrThrow("size_in_bytes")),
            orderIndex = cursor.getInt(cursor.getColumnIndexOrThrow("order_index"))
        )
    }

    companion object {
        const val DATABASE_NAME = "tikstick_database.db"
        const val DATABASE_VERSION = 1

        @Volatile
        private var INSTANCE: TikStickDatabase? = null

        fun getInstance(context: Context): TikStickDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = TikStickDatabase(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
