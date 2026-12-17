package com.universalfiles.app.compat

import android.os.Build

/**
 * Pure, deterministic evaluator for Android storage compatibility rules across API 23–36+
 * and OEM configurations. Separated from Android framework calls for thorough unit testing.
 */
object CompatibilityEvaluator {

    const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    const val PRIMARY_ROOT_ID = "primary"

    val KNOWN_DOCUMENTS_UI_PACKAGES = listOf(
        "com.google.android.documentsui",
        "com.android.documentsui"
    )

    /**
     * Publicly known manufacturer file manager package names.
     * Never used as the sole launch strategy or with undocumented internal component names.
     */
    val DOCUMENTED_OEM_FILE_MANAGER_PACKAGES = listOf(
        "com.google.android.apps.nbu.files", // Files by Google (Pixel / Stock / Motorola / Nothing / Lava)
        "com.sec.android.app.myfiles",       // Samsung My Files
        "com.mi.android.globalFileexplorer", // Xiaomi / Redmi File Manager
        "com.android.fileexplorer",          // Legacy AOSP / MIUI File Explorer
        "com.oneplus.filemanager",           // OnePlus File Manager
        "com.coloros.filemanager",           // OPPO ColorOS File Manager
        "com.oplus.filemanager",             // OPlus (OPPO / OnePlus / Realme) File Manager
        "com.vivo.filemanager",              // Vivo File Manager
        "com.iqoo.filemanager",              // iQOO File Manager
        "com.motorola.filemanager",          // Motorola File Manager
        "com.nothing.filemanager"            // Nothing File Manager
    )

    fun evaluateRestrictedDirectory(
        directoryName: String,
        documentId: String,
        displayPath: String,
        apiLevel: Int,
        androidVersion: String,
        manufacturer: String,
        hasExternalStorageProvider: Boolean,
        hasDirectoryViewer: Boolean
    ): RestrictedDirectoryStatus {
        val safTreeBlocked = apiLevel >= Build.VERSION_CODES.R

        if (!hasExternalStorageProvider) {
            return RestrictedDirectoryStatus(
                directoryName = directoryName,
                documentId = documentId,
                displayPath = displayPath,
                status = CompatibilityStatus.UNAVAILABLE,
                explanation = "The system external storage DocumentsProvider " +
                    "($EXTERNAL_STORAGE_AUTHORITY) is not available on this device.",
                canAttemptSystemViewer = false,
                safTreeBlockedByOs = safTreeBlocked
            )
        }

        if (apiLevel < Build.VERSION_CODES.R) {
            return if (hasDirectoryViewer) {
                RestrictedDirectoryStatus(
                    directoryName = directoryName,
                    documentId = documentId,
                    displayPath = displayPath,
                    status = CompatibilityStatus.SUPPORTED,
                    explanation = "Android $androidVersion (API $apiLevel) permits standard Storage " +
                        "Access Framework and system file manager access to $directoryName.",
                    canAttemptSystemViewer = true,
                    safTreeBlockedByOs = false
                )
            } else {
                RestrictedDirectoryStatus(
                    directoryName = directoryName,
                    documentId = documentId,
                    displayPath = displayPath,
                    status = CompatibilityStatus.PARTIALLY_SUPPORTED,
                    explanation = "Android $androidVersion (API $apiLevel) permits SAF folder selection, " +
                        "but no system DocumentsUI directory viewer activity was detected.",
                    canAttemptSystemViewer = false,
                    safTreeBlockedByOs = false
                )
            }
        }

        if (apiLevel < Build.VERSION_CODES.TIRAMISU) {
            return if (hasDirectoryViewer) {
                RestrictedDirectoryStatus(
                    directoryName = directoryName,
                    documentId = documentId,
                    displayPath = displayPath,
                    status = CompatibilityStatus.PARTIALLY_SUPPORTED,
                    explanation = "Android $androidVersion (API $apiLevel) blocks direct SAF folder " +
                        "picker (ACTION_OPEN_DOCUMENT_TREE) on $directoryName. Opening via the " +
                        "system DocumentsUI viewer may still work depending on $manufacturer firmware.",
                    canAttemptSystemViewer = true,
                    safTreeBlockedByOs = true
                )
            } else {
                RestrictedDirectoryStatus(
                    directoryName = directoryName,
                    documentId = documentId,
                    displayPath = displayPath,
                    status = CompatibilityStatus.RESTRICTED_BY_ANDROID,
                    explanation = "Android $androidVersion (API $apiLevel) blocks SAF tree selection " +
                        "on $directoryName and no system DocumentsUI directory viewer was found.",
                    canAttemptSystemViewer = false,
                    safTreeBlockedByOs = true
                )
            }
        }

        if (apiLevel == Build.VERSION_CODES.TIRAMISU) {
            return if (hasDirectoryViewer) {
                RestrictedDirectoryStatus(
                    directoryName = directoryName,
                    documentId = documentId,
                    displayPath = displayPath,
                    status = CompatibilityStatus.PARTIALLY_SUPPORTED,
                    explanation = "Android 13 (API 33) blocks SAF tree selection for $directoryName. " +
                        "Universal Files can launch the system DocumentsUI viewer, though " +
                        "Google/OEM updates may restrict viewing contents.",
                    canAttemptSystemViewer = true,
                    safTreeBlockedByOs = true
                )
            } else {
                RestrictedDirectoryStatus(
                    directoryName = directoryName,
                    documentId = documentId,
                    displayPath = displayPath,
                    status = CompatibilityStatus.RESTRICTED_BY_ANDROID,
                    explanation = "Android 13 (API 33) restricts access to $directoryName and no " +
                        "compatible system directory viewer is available on this $manufacturer device.",
                    canAttemptSystemViewer = false,
                    safTreeBlockedByOs = true
                )
            }
        }

        // Android 14 (API 34), Android 15 (API 35), Android 16 (API 36)+
        return if (hasDirectoryViewer) {
            RestrictedDirectoryStatus(
                directoryName = directoryName,
                documentId = documentId,
                displayPath = displayPath,
                status = CompatibilityStatus.RESTRICTED_BY_ANDROID,
                explanation = "Android $androidVersion (API $apiLevel) restricts access to " +
                    "$directoryName at the storage provider level. Universal Files can attempt " +
                    "to open the system file manager, but the OS or $manufacturer may hide or " +
                    "block its contents.",
                canAttemptSystemViewer = true,
                safTreeBlockedByOs = true
            )
        } else {
            RestrictedDirectoryStatus(
                directoryName = directoryName,
                documentId = documentId,
                displayPath = displayPath,
                status = CompatibilityStatus.RESTRICTED_BY_ANDROID,
                explanation = "Android $androidVersion (API $apiLevel) restricts access to " +
                    "$directoryName, and no system DocumentsUI directory viewer is available.",
                canAttemptSystemViewer = false,
                safTreeBlockedByOs = true
            )
        }
    }

    fun selectPreferredDocumentsUiPackage(apps: List<FileManagerAppInfo>): String? {
        for (pkg in KNOWN_DOCUMENTS_UI_PACKAGES) {
            val match = apps.firstOrNull {
                it.packageName == pkg && (it.handlesDocumentDirectoryView || it.handlesDocumentRootView)
            }
            if (match != null) return match.packageName
        }
        return apps.firstOrNull {
            it.isDocumentsUi || it.handlesDocumentDirectoryView || it.handlesDocumentRootView
        }?.packageName
    }
}
