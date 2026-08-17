package com.tikstick.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.tikstick.app.core.tiktok.TikTokUrlParser
import com.tikstick.app.core.whatsapp.WhatsAppExporter
import com.tikstick.app.ui.navigation.Screen
import com.tikstick.app.ui.navigation.TikStickNavGraph
import com.tikstick.app.ui.theme.TikStickTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            TikStickTheme(darkTheme = true) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()

                    LaunchedEffect(intent) {
                        handleIncomingIntent(intent, navController)
                    }

                    TikStickNavGraph(navController = navController)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun handleIncomingIntent(
        incomingIntent: Intent?,
        navController: androidx.navigation.NavHostController
    ) {
        if (incomingIntent == null || incomingIntent.action != Intent.ACTION_SEND) return

        val type = incomingIntent.type ?: return

        when {
            type == "text/plain" -> {
                val sharedText = incomingIntent.getStringExtra(Intent.EXTRA_TEXT) ?: return
                val tikTokUrl = TikTokUrlParser.extractUrl(sharedText)
                if (tikTokUrl != null) {
                    Toast.makeText(this, "Enlace de TikTok detectado", Toast.LENGTH_SHORT).show()
                    // If shared, user can pick or default to first pack
                }
            }
            type.startsWith("video/") -> {
                val videoUri = incomingIntent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (videoUri != null) {
                    Toast.makeText(this, "Video recibido para crear sticker", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == WhatsAppExporter.ADD_PACK_REQUEST_CODE) {
            if (resultCode == RESULT_OK) {
                Toast.makeText(this, "¡Pack añadido a WhatsApp correctamente! 🎉", Toast.LENGTH_LONG).show()
            } else if (data != null && data.hasExtra("validation_error")) {
                val error = data.getStringExtra("validation_error")
                Toast.makeText(this, "Error de validación en WhatsApp: $error", Toast.LENGTH_LONG).show()
            }
        }
    }
}
