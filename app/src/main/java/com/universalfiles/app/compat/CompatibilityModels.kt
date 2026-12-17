package com.universalfiles.app.compat

/**
 * Compatibility level for accessing restricted directories (`Android/data`, `Android/obb`)
 * or system storage features using legitimate Android APIs.
 */
enum class CompatibilityStatus(
    val label: String,
    val shortDescription: String
) {
    SUPPORTED(
        label = "Supported",
        shortDescription = "Accessible via standard system APIs"
    ),
    PARTIALLY_SUPPORTED(
        label = "Partially supported",
        shortDescription = "System viewer may open; SAF tree is restricted"
    ),
    RESTRICTED_BY_ANDROID(
        label = "Restricted by Android",
        shortDescription = "Blocked or limited by Android / OEM storage policy"
    ),
    UNAVAILABLE(
        label = "Unavailable",
        shortDescription = "Required system provider or viewer not found"
    )
}

data class DocumentProviderInfo(
    val authority: String,
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean
)

data class FileManagerAppInfo(
    val packageName: String,
    val appLabel: String,
    val hasLauncherActivity: Boolean,
    val handlesDocumentDirectoryView: Boolean,
    val handlesDocumentRootView: Boolean,
    val handlesAppFilesCategory: Boolean,
    val handlesViewDownloads: Boolean,
    val isDocumentsUi: Boolean
)

data class StorageVolumeInfo(
    val id: String,
    val description: String,
    val isPrimary: Boolean,
    val isRemovable: Boolean,
    val isEmulated: Boolean,
    val state: String,
    val uuid: String?,
    val documentRootId: String,
    val totalBytes: Long?,
    val freeBytes: Long?,
    val usedBytes: Long?,
    val pathHint: String?
)

data class RestrictedDirectoryStatus(
    val directoryName: String,
    val documentId: String,
    val displayPath: String,
    val status: CompatibilityStatus,
    val explanation: String,
    val canAttemptSystemViewer: Boolean,
    val safTreeBlockedByOs: Boolean
)

data class DeviceCompatibilityReport(
    val apiLevel: Int,
    val androidVersion: String,
    val securityPatch: String?,
    val manufacturer: String,
    val brand: String,
    val model: String,
    val documentProviders: List<DocumentProviderInfo>,
    val systemFileManagers: List<FileManagerAppInfo>,
    val preferredDocumentsUiPackage: String?,
    val storageVolumes: List<StorageVolumeInfo>,
    val androidDataStatus: RestrictedDirectoryStatus,
    val androidObbStatus: RestrictedDirectoryStatus,
    val hasSafTreeSupport: Boolean,
    val hasInitialUriSupport: Boolean
)
