package com.universalfiles.app.storage

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Handles all user-initiated Storage Access Framework (SAF) operations,
 * persistable URI permissions, URI-based file operations, and app-specific directory inspection.
 */
class SafStorageRepository(private val context: Context) {

    private val contentResolver: ContentResolver = context.contentResolver

    suspend fun getPersistedFolders(): List<PersistedFolder> = withContext(Dispatchers.IO) {
        contentResolver.persistedUriPermissions
            .filter { DocumentsContract.isTreeUri(it.uri) }
            .map { perm ->
                val docFile = runCatching { DocumentFile.fromTreeUri(context, perm.uri) }.getOrNull()
                val accessible = docFile?.exists() == true && docFile.canRead()
                val name = docFile?.name?.takeIf { it.isNotBlank() }
                    ?: perm.uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { perm.uri.toString() }
                    ?: "Granted Folder"
                PersistedFolder(
                    uri = perm.uri,
                    displayName = name,
                    isReadGranted = perm.isReadPermission,
                    isWriteGranted = perm.isWritePermission,
                    isAccessible = accessible
                )
            }
            .sortedBy { it.displayName.lowercase() }
    }

    fun persistTreePermission(uri: Uri, intentFlags: Int): Boolean {
        val masked = intentFlags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val flagsToPersist = if (masked == 0) {
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        } else {
            masked
        }
        return runCatching {
            contentResolver.takePersistableUriPermission(uri, flagsToPersist)
            true
        }.getOrElse {
            // Retry read-only in case the provider declined write persistence
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                true
            }.getOrDefault(false)
        }
    }

    fun persistDocumentPermission(uri: Uri, intentFlags: Int): Boolean {
        val masked = intentFlags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val flagsToPersist = if (masked == 0) Intent.FLAG_GRANT_READ_URI_PERMISSION else masked
        return runCatching {
            contentResolver.takePersistableUriPermission(uri, flagsToPersist)
            true
        }.getOrDefault(false)
    }

    fun releasePersistedPermission(uri: Uri) {
        runCatching {
            contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    suspend fun listChildren(
        treeUri: Uri,
        directoryUri: Uri = treeUri
    ): Result<List<SafDocumentItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val parentDocumentId = if (DocumentsContract.isDocumentUri(context, directoryUri)) {
                DocumentsContract.getDocumentId(directoryUri)
            } else {
                DocumentsContract.getTreeDocumentId(treeUri)
            }

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                parentDocumentId
            )

            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_FLAGS
            )

            val items = mutableListOf<SafDocumentItem>()
            contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val flagsIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                    if (docId.isBlank()) continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else docId
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else "application/octet-stream"
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val flags = if (flagsIdx >= 0 && !cursor.isNull(flagsIdx)) cursor.getInt(flagsIdx) else 0
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    items.add(
                        SafDocumentItem(
                            uri = docUri,
                            documentId = docId,
                            name = name,
                            mimeType = mime,
                            isDirectory = isDir,
                            sizeBytes = size,
                            lastModifiedMillis = modified,
                            canRead = true,
                            canWrite = (flags and DocumentsContract.Document.FLAG_SUPPORTS_WRITE) != 0,
                            canDelete = (flags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0,
                            canRename = (flags and DocumentsContract.Document.FLAG_SUPPORTS_RENAME) != 0
                        )
                    )
                }
            }

            items.sortedWith(
                compareByDescending<SafDocumentItem> { it.isDirectory }
                    .thenBy { it.name.lowercase() }
            )
        }
    }

    suspend fun readDocumentMetadata(uri: Uri): SafDocumentItem? = withContext(Dispatchers.IO) {
        runCatching {
            val docFile = DocumentFile.fromSingleUri(context, uri) ?: return@runCatching null
            val name = docFile.name ?: uri.lastPathSegment ?: "Selected File"
            val mime = docFile.type ?: contentResolver.getType(uri) ?: "application/octet-stream"
            val isDir = docFile.isDirectory || mime == DocumentsContract.Document.MIME_TYPE_DIR
            SafDocumentItem(
                uri = uri,
                documentId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrDefault(uri.toString()),
                name = name,
                mimeType = mime,
                isDirectory = isDir,
                sizeBytes = docFile.length(),
                lastModifiedMillis = docFile.lastModified(),
                canRead = docFile.canRead(),
                canWrite = docFile.canWrite(),
                canDelete = false,
                canRename = false
            )
        }.getOrNull()
    }

    suspend fun createDirectory(
        treeUri: Uri,
        parentDirectoryUri: Uri,
        folderName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = folderName.trim()
            require(cleanName.isNotEmpty()) { "Folder name cannot be empty." }
            val parentDocUri = ensureTreeDocumentUri(treeUri, parentDirectoryUri)
            DocumentsContract.createDocument(
                contentResolver,
                parentDocUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                cleanName
            ) ?: error("The storage provider declined folder creation.")
        }
    }

    suspend fun createFileInFolder(
        treeUri: Uri,
        parentDirectoryUri: Uri,
        fileName: String,
        mimeType: String = "text/plain"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = fileName.trim()
            require(cleanName.isNotEmpty()) { "File name cannot be empty." }
            val parentDocUri = ensureTreeDocumentUri(treeUri, parentDirectoryUri)
            DocumentsContract.createDocument(
                contentResolver,
                parentDocUri,
                mimeType,
                cleanName
            ) ?: error("The storage provider declined file creation.")
        }
    }

    suspend fun renameDocument(documentUri: Uri, newName: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanName = newName.trim()
                require(cleanName.isNotEmpty()) { "Name cannot be empty." }
                DocumentsContract.renameDocument(contentResolver, documentUri, cleanName)
                    ?: error("The storage provider could not rename this item.")
            }
        }

    suspend fun deleteDocument(documentUri: Uri): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                DocumentsContract.deleteDocument(contentResolver, documentUri)
            }
        }

    suspend fun getAppSpecificFolders(): List<AppFolderInfo> = withContext(Dispatchers.IO) {
        val result = mutableListOf<AppFolderInfo>()

        fun addFolder(label: String, dir: File?, isExternal: Boolean) {
            if (dir == null) return
            val exists = dir.exists()
            val children = if (exists) dir.listFiles().orEmpty() else emptyArray()
            val size = children.sumOf { if (it.isFile) it.length() else 0L }
            result.add(
                AppFolderInfo(
                    label = label,
                    path = dir.absolutePath,
                    exists = exists,
                    itemCount = children.size,
                    totalSizeBytes = size,
                    isExternal = isExternal
                )
            )
        }

        addFolder("App Internal Files", context.filesDir, isExternal = false)
        addFolder("App Internal Cache", context.cacheDir, isExternal = false)
        context.getExternalFilesDirs(null).forEachIndexed { index, dir ->
            val suffix = if (index == 0) "Primary" else "Volume ${index + 1}"
            addFolder("App External Files ($suffix)", dir, isExternal = true)
        }
        context.obbDirs.forEachIndexed { index, dir ->
            val suffix = if (index == 0) "Primary" else "Volume ${index + 1}"
            addFolder("App OBB Folder ($suffix)", dir, isExternal = true)
        }
        result
    }

    private fun ensureTreeDocumentUri(treeUri: Uri, targetUri: Uri): Uri {
        return if (DocumentsContract.isDocumentUri(context, targetUri)) {
            targetUri
        } else {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        }
    }
}
