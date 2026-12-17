package com.universalfiles.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.universalfiles.app.compat.DocumentUriHelper
import com.universalfiles.app.compat.StorageTarget
import com.universalfiles.app.compat.SystemFileManagerLauncher
import com.universalfiles.app.ui.UniversalFilesViewModel
import com.universalfiles.app.ui.about.AboutScreen
import com.universalfiles.app.ui.browser.SafBrowserScreen
import com.universalfiles.app.ui.components.NoticeDialog
import com.universalfiles.app.ui.home.HomeScreen
import com.universalfiles.app.ui.storageinfo.StorageInfoScreen
import com.universalfiles.app.ui.theme.UniversalFilesTheme

private object Routes {
    const val HOME = "home"
    const val BROWSER = "browser"
    const val STORAGE_INFO = "storage_info"
    const val ABOUT = "about"
}

class MainActivity : ComponentActivity() {

    private val viewModel: UniversalFilesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            UniversalFilesTheme(themePreference = uiState.themePreference) {
                UniversalFilesApp(
                    viewModel = viewModel,
                    launcher = (application as UniversalFilesApplication).createLauncher(this)
                )
            }
        }
    }
}

@Composable
private fun UniversalFilesApp(
    viewModel: UniversalFilesViewModel,
    launcher: SystemFileManagerLauncher
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current

    val openTreeLauncher = rememberLauncherForActivityResult(
        contract = object : ActivityResultContracts.OpenDocumentTree() {
            override fun createIntent(context: Context, input: Uri?): Intent {
                return super.createIntent(context, input).apply {
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input != null) {
                        putExtra(DocumentsContract.EXTRA_INITIAL_URI, input)
                    }
                }
            }
        }
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            viewModel.onTreeUriSelected(uri, flags)
            navController.navigate(Routes.BROWSER) {
                launchSingleTop = true
            }
        }
    }

    val openFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onDocumentsSelected(uris, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        viewModel.onDocumentCreated(uri)
    }

    fun safeLaunchTreePicker(initialTarget: StorageTarget? = null) {
        val initialUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            initialTarget != null &&
            !initialTarget.isRestrictedPath
        ) {
            DocumentUriHelper.buildInitialTreeUri(initialTarget)
        } else {
            null
        }
        try {
            openTreeLauncher.launch(initialUri)
        } catch (_: ActivityNotFoundException) {
            viewModel.showNotice(
                title = "System file picker unavailable",
                message = "No Storage Access Framework folder picker activity was found on this device."
            )
        }
    }

    fun safeLaunchFilePicker() {
        try {
            openFilesLauncher.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            viewModel.showNotice(
                title = "Document picker unavailable",
                message = "No Storage Access Framework document picker was found on this device."
            )
        }
    }

    fun safeLaunchCreateDocument() {
        try {
            createDocumentLauncher.launch("document.txt")
        } catch (_: ActivityNotFoundException) {
            viewModel.showNotice(
                title = "Create document unavailable",
                message = "No Storage Access Framework document creation handler was found on this device."
            )
        }
    }

    fun openFileInExternalViewer(uri: Uri, mimeType: String?) {
        val viewIntent = launcher.buildViewFileIntent(uri, mimeType)
        try {
            context.startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            viewModel.showNotice(
                title = "No app available",
                message = "No installed application can open files of type \"$mimeType\"."
            )
        } catch (_: SecurityException) {
            viewModel.showNotice(
                title = "Access expired",
                message = "Permission to read this file is no longer valid. Please select it again."
            )
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                uiState = uiState,
                onOpenTarget = { target ->
                    val result = launcher.openTarget(target)
                    viewModel.handleLaunchResult(result)
                },
                onSelectFolder = { safeLaunchTreePicker() },
                onSelectFile = { safeLaunchFilePicker() },
                onCreateDocument = { safeLaunchCreateDocument() },
                onOpenStorageInfo = {
                    viewModel.refreshAll()
                    navController.navigate(Routes.STORAGE_INFO)
                },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                onOpenPersistedFolder = { folder ->
                    viewModel.openTreeBrowser(folder.uri, folder.displayName)
                    navController.navigate(Routes.BROWSER)
                },
                onOpenSelectedFile = { file ->
                    openFileInExternalViewer(file.uri, file.mimeType)
                },
                onRefresh = { viewModel.refreshAll() },
                onCycleTheme = { viewModel.cycleThemePreference() },
                onDismissBanner = { viewModel.dismissStatusBanner() }
            )
        }

        composable(Routes.BROWSER) {
            SafBrowserScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onNavigateUp = { viewModel.navigateBrowserUp() },
                onNavigateToCrumb = { index -> viewModel.navigateBrowserToCrumb(index) },
                onOpenDirectory = { item -> viewModel.navigateIntoSubfolder(item) },
                onOpenFile = { item -> openFileInExternalViewer(item.uri, item.mimeType) },
                onRefresh = { viewModel.refreshBrowserDirectory() },
                onCreateFolder = { name -> viewModel.createSubfolderInBrowser(name) },
                onCreateFile = { name -> viewModel.createFileInBrowser(name) },
                onRenameItem = { item, newName -> viewModel.renameBrowserItem(item, newName) },
                onDeleteItem = { item -> viewModel.deleteBrowserItem(item) }
            )
        }

        composable(Routes.STORAGE_INFO) {
            StorageInfoScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onRefresh = { viewModel.refreshAll() },
                onOpenTarget = { target ->
                    val result = launcher.openTarget(target)
                    viewModel.handleLaunchResult(result)
                },
                onOpenPersistedFolder = { folder ->
                    viewModel.openTreeBrowser(folder.uri, folder.displayName)
                    navController.navigate(Routes.BROWSER)
                },
                onRevokePersistedFolder = { folder ->
                    viewModel.releasePersistedFolder(folder.uri)
                }
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(
                themePreference = uiState.themePreference,
                onSelectTheme = { viewModel.setThemePreference(it) },
                onBack = { navController.popBackStack() }
            )
        }
    }

    uiState.dialogNotice?.let { notice ->
        NoticeDialog(
            notice = notice,
            onDismiss = { viewModel.dismissNotice() },
            onOpenSafFallback = if (notice.offerSafFallback) {
                { safeLaunchTreePicker(notice.fallbackTarget) }
            } else {
                null
            }
        )
    }
}
