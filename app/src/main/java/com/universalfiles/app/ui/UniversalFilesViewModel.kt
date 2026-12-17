package com.universalfiles.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.universalfiles.app.UniversalFilesApplication
import com.universalfiles.app.compat.DeviceCompatibilityReport
import com.universalfiles.app.compat.LaunchResult
import com.universalfiles.app.compat.StorageTarget
import com.universalfiles.app.storage.AppFolderInfo
import com.universalfiles.app.storage.PersistedFolder
import com.universalfiles.app.storage.SafDocumentItem
import com.universalfiles.app.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BrowserDirectoryEntry(
    val uri: Uri,
    val title: String
)

data class DialogNotice(
    val title: String,
    val message: String,
    val offerSafFallback: Boolean = false,
    val fallbackTarget: StorageTarget? = null
)

data class UniversalFilesUiState(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val compatibilityReport: DeviceCompatibilityReport? = null,
    val persistedFolders: List<PersistedFolder> = emptyList(),
    val selectedFiles: List<SafDocumentItem> = emptyList(),
    val appFolders: List<AppFolderInfo> = emptyList(),
    val isLoadingReport: Boolean = true,
    val activeTreeUri: Uri? = null,
    val browserBreadcrumb: List<BrowserDirectoryEntry> = emptyList(),
    val browserItems: List<SafDocumentItem> = emptyList(),
    val isBrowserLoading: Boolean = false,
    val browserError: String? = null,
    val dialogNotice: DialogNotice? = null,
    val statusBanner: String? = null
)

class UniversalFilesViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as UniversalFilesApplication
    private val compatibilityManager = app.compatibilityManager
    private val safRepository = app.safStorageRepository

    private val _uiState = MutableStateFlow(UniversalFilesUiState())
    val uiState: StateFlow<UniversalFilesUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingReport = true) }
            val report = withContext(Dispatchers.IO) { compatibilityManager.inspect() }
            val persisted = safRepository.getPersistedFolders()
            val appFolders = safRepository.getAppSpecificFolders()
            _uiState.update {
                it.copy(
                    compatibilityReport = report,
                    persistedFolders = persisted,
                    appFolders = appFolders,
                    isLoadingReport = false
                )
            }
        }
    }

    fun cycleThemePreference() {
        val next = when (_uiState.value.themePreference) {
            ThemePreference.SYSTEM -> ThemePreference.LIGHT
            ThemePreference.LIGHT -> ThemePreference.DARK
            ThemePreference.DARK -> ThemePreference.SYSTEM
        }
        _uiState.update { it.copy(themePreference = next) }
    }

    fun setThemePreference(preference: ThemePreference) {
        _uiState.update { it.copy(themePreference = preference) }
    }

    fun handleLaunchResult(result: LaunchResult) {
        when (result) {
            is LaunchResult.Launched -> {
                _uiState.update {
                    it.copy(statusBanner = result.warning)
                }
            }
            is LaunchResult.Restricted -> {
                _uiState.update {
                    it.copy(
                        dialogNotice = DialogNotice(
                            title = result.title,
                            message = result.message,
                            offerSafFallback = result.offerSafFallback,
                            fallbackTarget = result.target
                        )
                    )
                }
            }
            is LaunchResult.Unavailable -> {
                _uiState.update {
                    it.copy(
                        dialogNotice = DialogNotice(
                            title = result.title,
                            message = result.message,
                            offerSafFallback = result.offerSafFallback,
                            fallbackTarget = result.target
                        )
                    )
                }
            }
        }
    }

    fun showNotice(title: String, message: String) {
        _uiState.update {
            it.copy(dialogNotice = DialogNotice(title = title, message = message))
        }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(dialogNotice = null) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun onTreeUriSelected(uri: Uri?, flags: Int) {
        if (uri == null) return
        viewModelScope.launch {
            safRepository.persistTreePermission(uri, flags)
            val persisted = safRepository.getPersistedFolders()
            val folderName = persisted.firstOrNull { it.uri == uri }?.displayName ?: "Selected Folder"
            _uiState.update {
                it.copy(
                    persistedFolders = persisted,
                    statusBanner = "Saved persistent access to \"$folderName\"."
                )
            }
            openTreeBrowser(uri, folderName)
        }
    }

    fun onDocumentsSelected(uris: List<Uri>, flags: Int) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val loaded = mutableListOf<SafDocumentItem>()
            for (uri in uris) {
                safRepository.persistDocumentPermission(uri, flags)
                safRepository.readDocumentMetadata(uri)?.let { loaded.add(it) }
            }
            if (loaded.isNotEmpty()) {
                _uiState.update { state ->
                    val merged = (loaded + state.selectedFiles)
                        .distinctBy { it.uri }
                        .take(15)
                    state.copy(
                        selectedFiles = merged,
                        statusBanner = "Selected ${loaded.size} file(s) via Storage Access Framework."
                    )
                }
            }
        }
    }

    fun onDocumentCreated(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val meta = safRepository.readDocumentMetadata(uri)
            if (meta != null) {
                _uiState.update { state ->
                    state.copy(
                        selectedFiles = (listOf(meta) + state.selectedFiles)
                            .distinctBy { it.uri }
                            .take(15),
                        statusBanner = "Created \"${meta.name}\" via Storage Access Framework."
                    )
                }
            }
        }
    }

    fun releasePersistedFolder(uri: Uri) {
        viewModelScope.launch {
            safRepository.releasePersistedPermission(uri)
            val persisted = safRepository.getPersistedFolders()
            _uiState.update { state ->
                val clearBrowser = state.activeTreeUri == uri
                state.copy(
                    persistedFolders = persisted,
                    activeTreeUri = if (clearBrowser) null else state.activeTreeUri,
                    browserBreadcrumb = if (clearBrowser) emptyList() else state.browserBreadcrumb,
                    browserItems = if (clearBrowser) emptyList() else state.browserItems,
                    statusBanner = "Revoked persisted folder access."
                )
            }
        }
    }

    fun removeSelectedFile(uri: Uri) {
        _uiState.update { state ->
            state.copy(selectedFiles = state.selectedFiles.filterNot { it.uri == uri })
        }
    }

    fun openTreeBrowser(treeUri: Uri, title: String) {
        viewModelScope.launch {
            val rootEntry = BrowserDirectoryEntry(uri = treeUri, title = title)
            _uiState.update {
                it.copy(
                    activeTreeUri = treeUri,
                    browserBreadcrumb = listOf(rootEntry),
                    isBrowserLoading = true,
                    browserError = null
                )
            }
            loadBrowserDirectory(treeUri, treeUri)
        }
    }

    fun navigateIntoSubfolder(item: SafDocumentItem) {
        val treeUri = _uiState.value.activeTreeUri ?: return
        if (!item.isDirectory) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    browserBreadcrumb = it.browserBreadcrumb + BrowserDirectoryEntry(item.uri, item.name),
                    isBrowserLoading = true,
                    browserError = null
                )
            }
            loadBrowserDirectory(treeUri, item.uri)
        }
    }

    fun navigateBrowserToCrumb(index: Int) {
        val treeUri = _uiState.value.activeTreeUri ?: return
        val crumbs = _uiState.value.browserBreadcrumb
        if (index !in crumbs.indices) return
        val updatedCrumbs = crumbs.take(index + 1)
        val targetUri = updatedCrumbs.last().uri
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    browserBreadcrumb = updatedCrumbs,
                    isBrowserLoading = true,
                    browserError = null
                )
            }
            loadBrowserDirectory(treeUri, targetUri)
        }
    }

    fun navigateBrowserUp(): Boolean {
        val crumbs = _uiState.value.browserBreadcrumb
        if (crumbs.size <= 1) return false
        navigateBrowserToCrumb(crumbs.size - 2)
        return true
    }

    fun refreshBrowserDirectory() {
        val treeUri = _uiState.value.activeTreeUri ?: return
        val currentUri = _uiState.value.browserBreadcrumb.lastOrNull()?.uri ?: treeUri
        viewModelScope.launch {
            _uiState.update { it.copy(isBrowserLoading = true, browserError = null) }
            loadBrowserDirectory(treeUri, currentUri)
        }
    }

    fun createSubfolderInBrowser(folderName: String) {
        val treeUri = _uiState.value.activeTreeUri ?: return
        val currentUri = _uiState.value.browserBreadcrumb.lastOrNull()?.uri ?: treeUri
        viewModelScope.launch {
            val result = safRepository.createDirectory(treeUri, currentUri, folderName)
            result.onSuccess {
                _uiState.update { it.copy(statusBanner = "Created folder \"$folderName\".") }
                loadBrowserDirectory(treeUri, currentUri)
            }.onFailure { err ->
                showNotice(
                    title = "Could not create folder",
                    message = err.message ?: "The storage provider rejected folder creation."
                )
            }
        }
    }

    fun createFileInBrowser(fileName: String) {
        val treeUri = _uiState.value.activeTreeUri ?: return
        val currentUri = _uiState.value.browserBreadcrumb.lastOrNull()?.uri ?: treeUri
        viewModelScope.launch {
            val result = safRepository.createFileInFolder(treeUri, currentUri, fileName)
            result.onSuccess {
                _uiState.update { it.copy(statusBanner = "Created file \"$fileName\".") }
                loadBrowserDirectory(treeUri, currentUri)
            }.onFailure { err ->
                showNotice(
                    title = "Could not create file",
                    message = err.message ?: "The storage provider rejected file creation."
                )
            }
        }
    }

    fun renameBrowserItem(item: SafDocumentItem, newName: String) {
        val treeUri = _uiState.value.activeTreeUri ?: return
        val currentUri = _uiState.value.browserBreadcrumb.lastOrNull()?.uri ?: treeUri
        viewModelScope.launch {
            val result = safRepository.renameDocument(item.uri, newName)
            result.onSuccess {
                _uiState.update { it.copy(statusBanner = "Renamed to \"$newName\".") }
                loadBrowserDirectory(treeUri, currentUri)
            }.onFailure { err ->
                showNotice(
                    title = "Rename failed",
                    message = err.message ?: "This storage provider does not allow renaming this item."
                )
            }
        }
    }

    fun deleteBrowserItem(item: SafDocumentItem) {
        val treeUri = _uiState.value.activeTreeUri ?: return
        val currentUri = _uiState.value.browserBreadcrumb.lastOrNull()?.uri ?: treeUri
        viewModelScope.launch {
            val result = safRepository.deleteDocument(item.uri)
            result.onSuccess { deleted ->
                if (deleted) {
                    _uiState.update { it.copy(statusBanner = "Deleted \"${item.name}\".") }
                    loadBrowserDirectory(treeUri, currentUri)
                } else {
                    showNotice(
                        title = "Delete declined",
                        message = "The storage provider did not delete \"${item.name}\"."
                    )
                }
            }.onFailure { err ->
                showNotice(
                    title = "Delete failed",
                    message = err.message ?: "Unable to delete \"${item.name}\"."
                )
            }
        }
    }

    private suspend fun loadBrowserDirectory(treeUri: Uri, directoryUri: Uri) {
        val result = safRepository.listChildren(treeUri, directoryUri)
        result.onSuccess { items ->
            _uiState.update {
                it.copy(
                    browserItems = items,
                    isBrowserLoading = false,
                    browserError = null
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    browserItems = emptyList(),
                    isBrowserLoading = false,
                    browserError = err.message ?: "Failed to read folder contents."
                )
            }
        }
    }
}
