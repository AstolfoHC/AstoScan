/*
 * Copyright 2025-2026 The FairScan authors
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <https://www.gnu.org/licenses/>.
 */
package app.astoscan

import android.app.Application
import android.content.Context
import android.os.Environment
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import app.astoscan.data.DocumentRepository
import app.astoscan.data.FileLogger
import app.astoscan.data.FileManager
import app.astoscan.data.LogRepository
import app.astoscan.data.OcrLanguageRepository
import app.astoscan.data.db.AstoScanDatabase
import app.astoscan.domain.ImageSegmentationService
import app.astoscan.domain.OcrService
import app.astoscan.platform.AndroidImageLoader
import app.astoscan.platform.AndroidPdfWriter
import app.astoscan.ui.screens.camera.CameraViewModel
import app.astoscan.ui.screens.settings.SettingsRepository
import app.astoscan.ui.screens.settings.SettingsViewModel
import java.io.File

class AstoScanApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainerHolder.init(this)
    }
}

// Not a property of AstoScanApp, so that code using the AppContainer doesn't depend on which
// Application class the process runs.
object AppContainerHolder {
    lateinit var instance: AppContainer
        private set

    fun init(context: Context) {
        instance = AppContainer(context.applicationContext)
        instance.cleanOrphanSessions()
    }
}

const val THUMBNAIL_SIZE_DP = 120

private val Context.dataStore by preferencesDataStore(name = "astoscan_settings")

class AppContainer(context: Context) {
    val applicationContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cacheDir = context.cacheDir
    private val dataStore = context.dataStore
    val database = AstoScanDatabase.create(context)
    val logRepository = LogRepository(File(context.filesDir, "logs.txt"))
    val logger = FileLogger(logRepository)
    val documentRepository = DocumentRepository(database, context.filesDir, logger)
    val preparationDir = File(context.cacheDir, "pdfs")
    val ocrLanguageRepository =
        OcrLanguageRepository(dataStore, File(context.filesDir, "tesseract/tessdata"))
    val ocrService = OcrService(ocrLanguageRepository, scope)
    val fileManager = FileManager(
        preparationDir,
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        AndroidPdfWriter(ocrService::runOcr, context.assets)
    )
    val imageSegmentationService = ImageSegmentationService(context, logger)
    val imageLoader = AndroidImageLoader(context.contentResolver)
    val settingsRepository = SettingsRepository(context, dataStore, scope)

    private var scanningInitialized = false

    // Not done at construction: the process also starts for other reasons than scanning, e.g. when
    // another app reads an exported PDF through the FileProvider. Loading the LiteRT segmentation
    // model and the OCR data would be wasted work then.
    fun ensureScanningInitialized() {
        if (scanningInitialized) return
        scanningInitialized = true
        scope.launch { imageSegmentationService.initialize() }
        scope.launch { ocrService.initialize() }
    }

    @Suppress("UNCHECKED_CAST")
    inline fun <reified VM : ViewModel> viewModelFactory(
        crossinline create: (AppContainer) -> VM
    ) = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            return create(this@AppContainer) as T
        }
    }

    val cameraViewModelFactory = viewModelFactory { CameraViewModel(it) }
    val settingsViewModelFactory = viewModelFactory { SettingsViewModel(it) }

    // Runs off the calling thread: it is called during process start, on the main thread.
    fun cleanOrphanSessions() {
        scope.launch(Dispatchers.IO) {
            val sessionsRoot = sessionsRoot()
            if (!sessionsRoot.exists()) return@launch

            val now = System.currentTimeMillis()

            sessionsRoot.listFiles()
                ?.filter { it.isDirectory }
                ?.forEach { dir ->
                    if (isOldSession(dir, now)) {
                        dir.deleteRecursively()
                    }
                }
        }
    }

    fun sessionsRoot(): File = File(cacheDir, "sessions")

    private fun isOldSession(dir: File, now: Long): Boolean {
        val lastModified = dir.lastModified()
        return now - lastModified > 24 * 60 * 60 * 1000 // 24h
    }
}
