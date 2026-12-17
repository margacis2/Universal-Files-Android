package com.universalfiles.app.compat

import android.net.Uri
import android.provider.DocumentsContract

/**
 * Represents a storage location or system action reachable from the Universal Files home screen.
 */
sealed class StorageTarget(
    val id: String,
    val displayName: String,
    val documentId: String?,
    val rootId: String?,
    val isRestrictedPath: Boolean = false
) {
    data object InternalStorage : StorageTarget(
        id = "internal_storage",
        displayName = "Internal Storage",
        documentId = "primary:",
        rootId = CompatibilityEvaluator.PRIMARY_ROOT_ID
    )

    data class ExternalSdCard(val volume: StorageVolumeInfo?) : StorageTarget(
        id = "external_sd_card",
        displayName = volume?.description ?: "External SD Card",
        documentId = volume?.let { "${it.documentRootId}:" },
        rootId = volume?.documentRootId
    )

    data object AndroidData : StorageTarget(
        id = "android_data",
        displayName = "Android/data",
        documentId = "primary:Android/data",
        rootId = null,
        isRestrictedPath = true
    )

    data object AndroidObb : StorageTarget(
        id = "android_obb",
        displayName = "Android/obb",
        documentId = "primary:Android/obb",
        rootId = null,
        isRestrictedPath = true
    )

    data object Downloads : StorageTarget(
        id = "downloads",
        displayName = "Downloads",
        documentId = "primary:Download",
        rootId = null
    )

    data object Documents : StorageTarget(
        id = "documents",
        displayName = "Documents",
        documentId = "primary:Documents",
        rootId = null
    )

    data object Pictures : StorageTarget(
        id = "pictures",
        displayName = "Pictures",
        documentId = "primary:Pictures",
        rootId = null
    )

    data object Movies : StorageTarget(
        id = "movies",
        displayName = "Movies",
        documentId = "primary:Movies",
        rootId = null
    )

    data object Music : StorageTarget(
        id = "music",
        displayName = "Music",
        documentId = "primary:Music",
        rootId = null
    )

    data object SystemFileManager : StorageTarget(
        id = "system_file_manager",
        displayName = "System File Manager",
        documentId = null,
        rootId = CompatibilityEvaluator.PRIMARY_ROOT_ID
    )
}

object DocumentUriHelper {
    fun buildExternalDocumentUri(documentId: String): Uri =
        DocumentsContract.buildDocumentUri(
            CompatibilityEvaluator.EXTERNAL_STORAGE_AUTHORITY,
            documentId
        )

    fun buildExternalRootUri(rootId: String): Uri =
        DocumentsContract.buildRootUri(
            CompatibilityEvaluator.EXTERNAL_STORAGE_AUTHORITY,
            rootId
        )

    fun buildInitialTreeUri(target: StorageTarget): Uri? {
        val docId = target.documentId
        if (docId != null) {
            return buildExternalDocumentUri(docId)
        }
        val rootId = target.rootId
        if (rootId != null) {
            return buildExternalRootUri(rootId)
        }
        return null
    }
}
