package com.universalfiles.app.storage

import android.net.Uri

data class PersistedFolder(
    val uri: Uri,
    val displayName: String,
    val isReadGranted: Boolean,
    val isWriteGranted: Boolean,
    val isAccessible: Boolean
)

data class SafDocumentItem(
    val uri: Uri,
    val documentId: String,
    val name: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val canRead: Boolean,
    val canWrite: Boolean,
    val canDelete: Boolean,
    val canRename: Boolean
)

data class AppFolderInfo(
    val label: String,
    val path: String,
    val exists: Boolean,
    val itemCount: Int,
    val totalSizeBytes: Long,
    val isExternal: Boolean
)
