package com.tikstick.app.core.whatsapp

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import com.tikstick.app.domain.model.StickerPack
import com.tikstick.app.domain.model.StickerValidationResult
import java.io.File

object WhatsAppExporter {

    private const val TAG = "WhatsAppExporter"

    const val EXTRA_STICKER_PACK_ID = "sticker_pack_id"
    const val EXTRA_STICKER_PACK_AUTHORITY = "sticker_pack_authority"
    const val EXTRA_STICKER_PACK_NAME = "sticker_pack_name"

    const val ACTION_ENABLE_STICKER_PACK = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
    const val ACTION_ENABLE_STICKER_PACK_W4B = "com.whatsapp.w4b.intent.action.ENABLE_STICKER_PACK"

    const val PACKAGE_WHATSAPP = "com.whatsapp"
    const val PACKAGE_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    const val ADD_PACK_REQUEST_CODE = 200

    enum class WhatsAppTarget(
        val title: String,
        val packageName: String,
        val primaryAction: String,
        val fallbackAction: String
    ) {
        WHATSAPP(
            title = "WhatsApp",
            packageName = PACKAGE_WHATSAPP,
            primaryAction = ACTION_ENABLE_STICKER_PACK,
            fallbackAction = ACTION_ENABLE_STICKER_PACK
        ),
        WHATSAPP_BUSINESS(
            title = "WhatsApp Business",
            packageName = PACKAGE_WHATSAPP_BUSINESS,
            primaryAction = ACTION_ENABLE_STICKER_PACK_W4B,
            fallbackAction = ACTION_ENABLE_STICKER_PACK
        )
    }

    sealed class ExportResult {
        data object Success : ExportResult()
        data class ValidationError(val errors: List<String>, val warnings: List<String>) : ExportResult()
        data class TargetNotInstalled(val target: WhatsAppTarget) : ExportResult()
        data class Error(val message: String, val throwable: Throwable? = null) : ExportResult()
    }

    fun isWhatsAppInstalled(context: Context): Boolean {
        return isPackageInstalled(context, PACKAGE_WHATSAPP)
    }

    fun isWhatsAppBusinessInstalled(context: Context): Boolean {
        return isPackageInstalled(context, PACKAGE_WHATSAPP_BUSINESS)
    }

    fun isTargetInstalled(context: Context, target: WhatsAppTarget): Boolean {
        return isPackageInstalled(context, target.packageName)
    }

    fun getInstalledTargets(context: Context): List<WhatsAppTarget> {
        val targets = mutableListOf<WhatsAppTarget>()
        if (isWhatsAppInstalled(context)) {
            targets.add(WhatsAppTarget.WHATSAPP)
        }
        if (isWhatsAppBusinessInstalled(context)) {
            targets.add(WhatsAppTarget.WHATSAPP_BUSINESS)
        }
        return targets
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            val pm = context.packageManager
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_ACTIVITIES.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_ACTIVITIES)
            }
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        } catch (e: Exception) {
            Log.w(TAG, "Error checking package info for $packageName", e)
            false
        }
    }

    fun createExportIntent(
        pack: StickerPack,
        target: WhatsAppTarget = WhatsAppTarget.WHATSAPP,
        useFallbackAction: Boolean = false
    ): Intent {
        val action = if (useFallbackAction) target.fallbackAction else target.primaryAction
        return Intent().apply {
            this.action = action
            `package` = target.packageName
            putExtra(EXTRA_STICKER_PACK_ID, pack.identifier)
            putExtra(EXTRA_STICKER_PACK_AUTHORITY, StickerContentProvider.AUTHORITY)
            putExtra(EXTRA_STICKER_PACK_NAME, pack.name)
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
    }

    /**
     * Validates sticker pack according to WhatsApp specifications and launches export intent.
     */
    fun exportToWhatsApp(
        activity: Activity,
        pack: StickerPack,
        target: WhatsAppTarget = WhatsAppTarget.WHATSAPP
    ): ExportResult {
        val packDir = File(activity.filesDir, "stickers/${pack.identifier}")

        // 1. Validate pack
        val validation = StickerPackValidator.validatePack(pack, packDir)
        if (!validation.isValid) {
            Log.e(TAG, "Pack validation failed: ${validation.errors.joinToString(", ")}")
            return ExportResult.ValidationError(validation.errors, validation.warnings)
        }

        // 2. Check if selected target app is installed
        if (!isTargetInstalled(activity, target)) {
            Log.w(TAG, "${target.title} is not installed on this device")
            return ExportResult.TargetNotInstalled(target)
        }

        // 3. Launch export intent (with fallback action if needed)
        try {
            val intent = createExportIntent(pack, target, useFallbackAction = false)
            activity.startActivityForResult(intent, ADD_PACK_REQUEST_CODE)
            return ExportResult.Success
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Primary action failed for ${target.title}, trying fallback action...", e)
            try {
                val fallbackIntent = createExportIntent(pack, target, useFallbackAction = true)
                activity.startActivityForResult(fallbackIntent, ADD_PACK_REQUEST_CODE)
                return ExportResult.Success
            } catch (fallbackEx: ActivityNotFoundException) {
                Log.e(TAG, "Both export actions failed for ${target.title}", fallbackEx)
                return ExportResult.Error("No se pudo iniciar la integración con ${target.title}.", fallbackEx)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error exporting to ${target.title}", e)
            return ExportResult.Error(e.localizedMessage ?: "Error desconocido al exportar.", e)
        }
    }
}
