package com.tikstick.app

import android.app.Application
import com.tikstick.app.data.repository.StickerPackRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TikStickApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var stickerPackRepository: StickerPackRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        stickerPackRepository = StickerPackRepository(this)

        // Preload sample pack on first run
        applicationScope.launch {
            stickerPackRepository.generateSamplePackIfEmpty()
        }
    }

    companion object {
        lateinit var instance: TikStickApplication
            private set
    }
}
