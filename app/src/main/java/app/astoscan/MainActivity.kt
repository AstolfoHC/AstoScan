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
 *
 * Modified by the AstoScan authors for the AstoScan fork.
 */
package app.astoscan

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.astoscan.domain.export.ExportFile
import app.astoscan.domain.export.ExportFormat
import app.astoscan.ui.Navigation
import app.astoscan.ui.Screen
import app.astoscan.ui.components.AppTab
import app.astoscan.ui.components.rememberCameraPermissionState
import app.astoscan.ui.screens.LibrariesScreen
import app.astoscan.ui.screens.about.AboutScreen
import app.astoscan.ui.screens.camera.CameraScreen
import app.astoscan.ui.screens.camera.CameraViewModel
import app.astoscan.ui.screens.crop.CropScreen
import app.astoscan.ui.screens.document.DocumentScreen
import app.astoscan.ui.screens.export.ExportEvent
import app.astoscan.ui.screens.export.ExportScreen
import app.astoscan.ui.screens.export.ExportViewModel
import app.astoscan.ui.screens.gallery.GalleryActions
import app.astoscan.ui.screens.gallery.GalleryScreen
import app.astoscan.ui.screens.gallery.GalleryViewModel
import app.astoscan.ui.screens.gallery.TextInputDialog
import app.astoscan.ui.screens.home.HomeScreen
import app.astoscan.ui.screens.ocr.OcrScreen
import app.astoscan.ui.screens.ocr.OcrViewModel
import app.astoscan.ui.screens.settings.OcrLanguagesScreen
import app.astoscan.ui.screens.settings.SettingsActions
import app.astoscan.ui.screens.settings.SettingsScreen
import app.astoscan.ui.screens.settings.SettingsViewModel
import app.astoscan.ui.theme.AstoScanTheme
import app.astoscan.ui.uriForFile
import kotlinx.coroutines.launch
import org.opencv.android.OpenCVLoader
import java.io.File

class MainActivity : ComponentActivity() {

    internal lateinit var mainViewModel: MainViewModel
    internal lateinit var cameraViewModel: CameraViewModel
    private lateinit var galleryViewModel: GalleryViewModel
    private lateinit var exportViewModel: ExportViewModel
    private lateinit var settingsViewModel: SettingsViewModel
    private lateinit var ocrViewModel: OcrViewModel
    private lateinit var sessionViewModel: SessionViewModel
    private var launchMode: LaunchMode = LaunchMode.NORMAL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initLibraries()

        val appContainer = AppContainerHolder.instance
        appContainer.ensureScanningInitialized()
        launchMode = resolveLaunchMode(intent)

        sessionViewModel = viewModels<SessionViewModel> {
            SessionViewModelFactory(application, launchMode, appContainer)
        }.value
        val session = sessionViewModel.scanSession

        mainViewModel = viewModels<MainViewModel> {
            appContainer.viewModelFactory {
                MainViewModel(session, it.documentRepository, it.logger)
            }
        }.value
        cameraViewModel = viewModels<CameraViewModel> { appContainer.cameraViewModelFactory }.value
        galleryViewModel = viewModels<GalleryViewModel> {
            appContainer.viewModelFactory { GalleryViewModel(it.documentRepository, session) }
        }.value
        exportViewModel = viewModels<ExportViewModel> {
            appContainer.viewModelFactory {
                ExportViewModel(it, session, it.documentRepository)
            }
        }.value
        settingsViewModel = viewModels<SettingsViewModel> {
            appContainer.settingsViewModelFactory
        }.value
        ocrViewModel = viewModels<OcrViewModel> {
            appContainer.viewModelFactory {
                OcrViewModel(it, session, it.documentRepository)
            }
        }.value

        lifecycleScope.launch {
            exportViewModel.cleanUpOldPreparedFiles(1000 * 3600)
        }

        enableEdgeToEdge()
        setContent {
            AstoScanContent()
        }
    }

    @Composable
    private fun AstoScanContent() {
        val context = LocalContext.current
        val navigationState by mainViewModel.navigationState.collectAsStateWithLifecycle()
        val currentScreen = navigationState.current
        val documentUiState by mainViewModel.documentUiState.collectAsStateWithLifecycle()
        val documentUiModel by mainViewModel.documentUiModel.collectAsStateWithLifecycle()
        val activeDocument by mainViewModel.activeDocument.collectAsStateWithLifecycle()
        val cropInitState by mainViewModel.cropInitState.collectAsStateWithLifecycle()
        val galleryUiState by galleryViewModel.uiState.collectAsStateWithLifecycle()
        val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
        val exportUiState by exportViewModel.uiState.collectAsStateWithLifecycle()
        val ocrUiState by ocrViewModel.uiState.collectAsStateWithLifecycle()
        val sessionPages by mainViewModel.pages.collectAsStateWithLifecycle()
        val cameraPermission = rememberCameraPermissionState()

        LaunchedEffect(galleryUiState.documents) {
            mainViewModel.refreshActiveDocument()
        }

        val darkTheme = when (settingsUiState.appearance.themeMode) {
            app.astoscan.ui.screens.settings.ThemeMode.SYSTEM -> isSystemInDarkTheme()
            app.astoscan.ui.screens.settings.ThemeMode.LIGHT -> false
            app.astoscan.ui.screens.settings.ThemeMode.DARK -> true
        }

        val navigation = Navigation(
            toHome = { mainViewModel.navigateToTab(Screen.Home) },
            toGallery = { mainViewModel.navigateToTab(Screen.Gallery) },
            toSettings = { mainViewModel.navigateToTab(Screen.Settings) },
            toCameraScreen = { mainViewModel.navigateTo(Screen.Camera) },
            toEditorScreen = { mainViewModel.navigateTo(Screen.Editor()) },
            toCropScreen = { mainViewModel.navigateTo(Screen.Crop) },
            toExportScreen = { mainViewModel.navigateTo(Screen.Export) },
            toOcrScreen = { mainViewModel.navigateTo(Screen.Ocr) },
            toAboutScreen = { mainViewModel.navigateTo(Screen.About) },
            toLibrariesScreen = { mainViewModel.navigateTo(Screen.Licenses) },
            toOcrLanguagesScreen = { mainViewModel.navigateTo(Screen.OcrLanguages) },
            back = { mainViewModel.navigateBack() },
            shouldDisplayBackButton = { true },
        )

        LaunchedEffect(Unit) {
            settingsViewModel.refreshExportDirName()
            if (launchMode == LaunchMode.EXTERNAL_SCAN_TO_PDF) {
                mainViewModel.navigateTo(Screen.Camera)
            }
        }

        val importLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.GetMultipleContents()
        ) { uris -> cameraViewModel.importPhotos(uris) }

        val directoryLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocumentTree()
        ) { uri ->
            if (uri != null) {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                try {
                    contentResolver.takePersistableUriPermission(uri, flags)
                    settingsViewModel.setExportDirUri(uri.toString())
                } catch (e: Exception) {
                    Log.e("Settings", "Failed to set export dir to $uri", e)
                    showToast(getString(R.string.error_file_picker_result))
                }
            }
        }

        val storagePermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) exportViewModel.saveTo(this)
            else showToast(getString(R.string.storage_permission_denied))
        }

        CollectCameraEvents(cameraViewModel)
        CollectExportEvents(exportViewModel) {
            val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(this, permission) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                storagePermissionLauncher.launch(permission)
            } else {
                exportViewModel.saveTo(this)
            }
        }
        CollectGalleryEvents(galleryViewModel)

        AstoScanTheme(
            darkTheme = darkTheme,
            dynamicColor = settingsUiState.appearance.dynamicColor,
        ) {
            Surface(modifier = Modifier) {
                when (currentScreen) {
                    is Screen.Home -> HomeScreen(
                        documents = galleryUiState.documents,
                        hasActiveScan = sessionPages.isNotEmpty(),
                        onScanClick = {
                            if (mainViewModel.hasPages()) {
                                mainViewModel.navigateTo(Screen.Camera)
                            } else {
                                mainViewModel.startScan(discardCurrent = true)
                            }
                        },
                        onResumeScan = { mainViewModel.navigateTo(Screen.Camera) },
                        onOpenDocument = { mainViewModel.openDocument(it) },
                        onGalleryClick = { mainViewModel.navigateToTab(Screen.Gallery) },
                        onFavoritesClick = {
                            galleryViewModel.setFavoritesOnly(true)
                            mainViewModel.navigateToTab(Screen.Gallery)
                        },
                        onFoldersClick = {
                            galleryViewModel.setFavoritesOnly(false)
                            mainViewModel.navigateToTab(Screen.Gallery)
                        },
                        onSettingsClick = { mainViewModel.navigateToTab(Screen.Settings) },
                        onTabSelected = { mainViewModel.navigateToTab(it.toScreen()) },
                    )

                    is Screen.Gallery -> GalleryScreen(
                        uiState = galleryUiState,
                        actions = GalleryActions(
                            onOpenDocument = { mainViewModel.openDocument(it) },
                            onScan = {
                                mainViewModel.startScan(discardCurrent = false)
                            },
                            onQueryChange = galleryViewModel::setQuery,
                            onSortChange = galleryViewModel::setSort,
                            onToggleViewMode = galleryViewModel::toggleViewMode,
                            onToggleFavoriteFilter = {
                                galleryViewModel.setFavoritesOnly(!galleryUiState.favoritesOnly)
                            },
                            onSelectFolder = galleryViewModel::selectFolder,
                            onToggleSelection = galleryViewModel::toggleSelection,
                            onSelectAll = galleryViewModel::selectAll,
                            onClearSelection = galleryViewModel::clearSelection,
                            onDeleteSelected = galleryViewModel::deleteSelected,
                            onDuplicateSelected = galleryViewModel::duplicateSelected,
                            onFavoriteSelected = { favorite ->
                                galleryViewModel.setFavoriteSelected(favorite)
                            },
                            onMoveSelected = galleryViewModel::moveSelectedToFolder,
                            onShareSelected = {
                                quickShare(galleryUiState.selection.toList())
                            },
                            onExportSelected = {
                                openExport(galleryUiState.selection.toList())
                            },
                            onRename = galleryViewModel::rename,
                            onDelete = galleryViewModel::delete,
                            onDuplicate = galleryViewModel::duplicate,
                            onToggleFavorite = galleryViewModel::toggleFavorite,
                            onShare = { quickShare(listOf(it)) },
                            onExport = { openExport(listOf(it)) },
                            onCreateFolder = galleryViewModel::createFolder,
                            onRenameFolder = galleryViewModel::renameFolder,
                            onDeleteFolder = galleryViewModel::deleteFolder,
                            onTabSelected = { mainViewModel.navigateToTab(it.toScreen()) },
                        ),
                    )

                    is Screen.Settings -> SettingsScreen(
                        uiState = settingsUiState,
                        actions = SettingsActions(
                            onTabSelected = { mainViewModel.navigateToTab(it.toScreen()) },
                            onDynamicColorChange = settingsViewModel::setDynamicColor,
                            onLandscapeChange = settingsViewModel::setPdfLandscape,
                            onIncludeOcrChange = settingsViewModel::setIncludeOcr,
                            onJpegQualityChange = settingsViewModel::setJpegQuality,
                            onChooseDirectory = { directoryLauncher.launch(null) },
                            onResetExportDirectory = { settingsViewModel.setExportDirUri(null) },
                            onOcrLanguagesClick = { mainViewModel.navigateTo(Screen.OcrLanguages) },
                            onAboutClick = { mainViewModel.navigateTo(Screen.About) },
                            onLicensesClick = { mainViewModel.navigateTo(Screen.Licenses) },
                            onThemeSelected = settingsViewModel::setThemeMode,
                            onFilterSelected = settingsViewModel::setDefaultColorMode,
                            onExportFormatSelected = settingsViewModel::setExportFormat,
                            onExportQualitySelected = settingsViewModel::setExportQuality,
                            onPaperSizeSelected = settingsViewModel::setPdfPaperSize,
                            onMarginSelected = settingsViewModel::setPdfMarginMm,
                            onFilenameStyleSelected = settingsViewModel::setDefaultFilenameStyle,
                            versionName = BuildConfig.VERSION_NAME,
                        ),
                    )

                    is Screen.Camera -> {
                        BackHandler { mainViewModel.navigateBack() }
                        CameraScreen(
                            viewModel = mainViewModel,
                            cameraViewModel = cameraViewModel,
                            navigation = navigation,
                            liveAnalysisState = cameraViewModel.liveAnalysisState
                                .collectAsStateWithLifecycle().value,
                            importState = cameraViewModel.importState
                                .collectAsStateWithLifecycle().value,
                            onImageAnalyzed = { image -> cameraViewModel.liveAnalysis(image) },
                            onFinalizePressed = {
                                val external = launchMode == LaunchMode.EXTERNAL_SCAN_TO_PDF
                                if (external) {
                                    exportViewModel.startExport(
                                        ids = null,
                                        pageCount = documentUiModel.pageCount(),
                                    )
                                }
                                mainViewModel.onFinalizePressed(externalMode = external)
                            },
                            cameraPermission = cameraPermission,
                            onImportClicked = {
                                cameraViewModel.onImportClicked()
                                importLauncher.launch("image/*")
                            },
                        )
                    }

                    is Screen.Editor -> {
                        var showRename by rememberSaveable { mutableStateOf(false) }
                        val document = activeDocument
                        DocumentScreen(
                            uiState = documentUiState,
                            documentName = document?.name,
                            isSaved = document != null,
                            isFavorite = document?.isFavorite ?: false,
                            navigation = navigation,
                            onSaveClick = { mainViewModel.saveToGallery() },
                            onExportClick = {
                                exportViewModel.startExport(
                                    ids = null,
                                    pageCount = documentUiModel.pageCount(),
                                )
                                mainViewModel.navigateTo(Screen.Export)
                            },
                            onAddPageClick = { mainViewModel.navigateTo(Screen.Camera) },
                            onDeleteImage = { mainViewModel.deleteCurrentPage() },
                            onRotateImage = { clockwise -> mainViewModel.rotateCurrentPage(clockwise) },
                            onColorModeSelected = { mainViewModel.setCurrentPageColorMode(it) },
                            onCropClick = { mainViewModel.onClickOnCropButton() },
                            onPageReorder = { id, index -> mainViewModel.movePage(id, index) },
                            onPageSelected = mainViewModel::onPageSelected,
                            onRenameClick = { showRename = true },
                            onExtractTextClick = { mainViewModel.navigateTo(Screen.Ocr) },
                            onShareClick = {
                                quickShare(document?.id?.let { listOf(it) })
                            },
                            onDeleteDocumentClick = {
                                document?.let { galleryViewModel.delete(it.id) }
                            },
                            onDiscardClick = mainViewModel::discardCurrentSession,
                            onToggleFavorite = {
                                document?.let { galleryViewModel.toggleFavorite(it.id) }
                            },
                        )
                        if (showRename && document != null) {
                            TextInputDialog(
                                title = getString(R.string.gallery_rename_document),
                                label = getString(R.string.gallery_document_name),
                                initial = document.name,
                                onDismiss = { showRename = false },
                                onConfirm = { name ->
                                    galleryViewModel.rename(document.id, name)
                                    showRename = false
                                },
                            )
                        }
                    }

                    is Screen.Crop -> CropScreen(
                        pageId = documentUiState.currentPage?.key?.pageId ?: "",
                        initState = cropInitState,
                        navigation = navigation,
                        onUpdatePageQuad = { quad -> mainViewModel.setCurrentPageUserQuad(quad) },
                    )

                    is Screen.Export -> ExportScreen(
                        uiState = exportUiState,
                        navigation = navigation,
                        onFormatChange = exportViewModel::setFormat,
                        onQualityChange = exportViewModel::setQuality,
                        onJpegQualityChange = exportViewModel::setJpegQuality,
                        onPaperSizeChange = exportViewModel::setPaperSize,
                        onMarginChange = exportViewModel::setMarginMm,
                        onLandscapeChange = exportViewModel::setLandscape,
                        onIncludeOcrChange = exportViewModel::setIncludeOcr,
                        onFilenameChange = exportViewModel::setFilename,
                        onPagesChange = exportViewModel::setSelectedPages,
                        onGenerate = exportViewModel::prepareExport,
                        onShare = exportViewModel::onShareClicked,
                        onSave = exportViewModel::onSaveClicked,
                        onFinish = { finishExport(exportUiState) },
                    )

                    is Screen.Ocr -> OcrScreen(
                        uiState = ocrUiState,
                        canAttach = activeDocument != null,
                        navigation = navigation,
                        onExtract = ocrViewModel::extract,
                        onAttach = ocrViewModel::attachToDocument,
                    )

                    is Screen.About -> AboutScreen(
                        navigation = navigation,
                        versionName = BuildConfig.VERSION_NAME,
                        onViewLibraries = { mainViewModel.navigateTo(Screen.Licenses) },
                        onOpenUrl = { url ->
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            } catch (_: ActivityNotFoundException) {
                                showToast(getString(R.string.error_occurred))
                            }
                        },
                    )

                    is Screen.Licenses -> LibrariesScreen(onBack = mainViewModel::navigateBack)

                    is Screen.OcrLanguages -> OcrLanguagesScreen(
                        uiState = settingsUiState,
                        onBack = mainViewModel::navigateBack,
                        onLanguageClick = settingsViewModel::onLanguageClick,
                        onRemoveLanguage = settingsViewModel::onRemoveLanguage,
                        onCancelOcrDownload = settingsViewModel::cancelOcrDownload,
                    )
                }
            }
        }
    }

    private fun openExport(ids: List<String>) {
        if (ids.isEmpty()) return
        exportViewModel.startExport(ids = ids)
        mainViewModel.navigateTo(Screen.Export)
    }

    private fun quickShare(ids: List<String>?) {
        exportViewModel.quickShare(ids)
    }

    private fun finishExport(uiState: app.astoscan.ui.screens.export.ExportUiState) {
        if (launchMode == LaunchMode.EXTERNAL_SCAN_TO_PDF) {
            val pdf = uiState.result.firstOrNull { it.mimeType == ExportFormat.PDF.mimeType }
            if (pdf != null) {
                sendActivityResult(pdf.file)
                finish()
            } else {
                showToast(getString(R.string.error_save))
            }
            return
        }
        lifecycleScope.launch {
            if (mainViewModel.activeDocument.value == null && mainViewModel.hasPages()) {
                mainViewModel.saveToGallery()
            }
            mainViewModel.navigateToTab(Screen.Gallery)
        }
    }

    @Composable
    private fun CollectCameraEvents(cameraViewModel: CameraViewModel) {
        LaunchedEffect(Unit) {
            cameraViewModel.events.collect { event ->
                when (event) {
                    is app.astoscan.ui.screens.camera.CameraEvent.ImageCaptured ->
                        mainViewModel.handleImageCaptured(event.page)
                }
            }
        }
    }

    @Composable
    private fun CollectExportEvents(
        exportViewModel: ExportViewModel,
        onRequestSave: () -> Unit,
    ) {
        LaunchedEffect(Unit) {
            exportViewModel.events.collect { event ->
                when (event) {
                    is ExportEvent.RequestSave -> onRequestSave()

                    is ExportEvent.Share -> shareFiles(event.files)
                }
            }
        }
    }

    @Composable
    private fun CollectGalleryEvents(galleryViewModel: GalleryViewModel) {
        LaunchedEffect(Unit) {
            galleryViewModel.events.collect { event ->
                val message = when (event) {
                    is app.astoscan.ui.screens.gallery.GalleryEvent.Deleted ->
                        getString(R.string.gallery_deleted, event.count)
                    is app.astoscan.ui.screens.gallery.GalleryEvent.Duplicated ->
                        getString(R.string.gallery_duplicated, event.count)
                    is app.astoscan.ui.screens.gallery.GalleryEvent.FavoritesChanged ->
                        if (event.favorite) getString(R.string.gallery_favorite_added)
                        else getString(R.string.gallery_favorite_removed)
                    is app.astoscan.ui.screens.gallery.GalleryEvent.MovedToFolder ->
                        getString(R.string.gallery_move_done)
                    is app.astoscan.ui.screens.gallery.GalleryEvent.Error -> event.message
                }
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun shareFiles(files: List<ExportFile>) {
        if (files.isEmpty()) return
        val uris = files.map { uriForFile(this, it.file) }
        val intent = Intent().apply {
            action = if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
            type = files.first().mimeType
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_SUBJECT, files.first().displayName)
            if (uris.size == 1) {
                putExtra(Intent.EXTRA_STREAM, uris[0])
            } else {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }
        val chooser = Intent.createChooser(intent, getString(R.string.share_document))
        val resolveInfos = packageManager.queryIntentActivities(chooser, PackageManager.MATCH_DEFAULT_ONLY)
        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName
            for (uri in uris) {
                grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        startActivity(chooser)
    }

    private fun sendActivityResult(file: File) {
        val uri = uriForFile(this, file)
        val resultIntent = Intent().apply {
            data = uri
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        setResult(RESULT_OK, resultIntent)
    }

    private fun resolveLaunchMode(intent: Intent?): LaunchMode =
        when (intent?.action) {
            ACTION_SCAN_TO_PDF -> LaunchMode.EXTERNAL_SCAN_TO_PDF
            Intent.ACTION_GET_CONTENT -> LaunchMode.EXTERNAL_SCAN_TO_PDF
            else -> LaunchMode.NORMAL
        }

    private fun AppTab.toScreen(): Screen = when (this) {
        AppTab.HOME -> Screen.Home
        AppTab.GALLERY -> Screen.Gallery
        AppTab.SETTINGS -> Screen.Settings
    }

    private fun showToast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private fun initLibraries() {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(applicationContext)
        if (!OpenCVLoader.initLocal()) {
            Log.e("OpenCV", "Initialization failed")
        } else {
            Log.d("OpenCV", "Initialization successful")
        }
    }

    companion object {
        // Lets other apps get a scanned PDF as activity result. Also declared as intent-filter
        // in AndroidManifest.xml.
        const val ACTION_SCAN_TO_PDF = "app.astoscan.action.SCAN_TO_PDF"
    }
}
