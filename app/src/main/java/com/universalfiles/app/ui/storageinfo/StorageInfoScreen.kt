package com.universalfiles.app.ui.storageinfo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.universalfiles.app.compat.RestrictedDirectoryStatus
import com.universalfiles.app.compat.StorageTarget
import com.universalfiles.app.storage.PersistedFolder
import com.universalfiles.app.ui.UniversalFilesUiState
import com.universalfiles.app.ui.common.Formatters
import com.universalfiles.app.ui.components.CompatibilityStatusChip
import com.universalfiles.app.ui.components.SectionHeader
import com.universalfiles.app.ui.components.StorageVolumeCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageInfoScreen(
    uiState: UniversalFilesUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenTarget: (StorageTarget) -> Unit,
    onOpenPersistedFolder: (PersistedFolder) -> Unit,
    onRevokePersistedFolder: (PersistedFolder) -> Unit
) {
    val report = uiState.compatibilityReport

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Storage Information") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("storage_info_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (report != null) {
                item {
                    SectionHeader("DEVICE & OS PROFILE")
                    InfoCard {
                        KeyValueRow("Android Version", "${report.androidVersion} (API ${report.apiLevel})")
                        report.securityPatch?.let { KeyValueRow("Security Patch", it) }
                        KeyValueRow("Manufacturer", report.manufacturer)
                        KeyValueRow("Brand / Model", "${report.brand} / ${report.model}")
                        KeyValueRow(
                            "DocumentsUI Package",
                            report.preferredDocumentsUiPackage ?: "None detected"
                        )
                        KeyValueRow(
                            "EXTRA_INITIAL_URI",
                            if (report.hasInitialUriSupport) "Supported (API 26+)" else "Pre-API 26 fallback"
                        )
                    }
                }

                item {
                    SectionHeader("ANDROID/DATA & ANDROID/OBB COMPATIBILITY")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RestrictedStatusCard(
                            status = report.androidDataStatus,
                            onTryOpen = { onOpenTarget(StorageTarget.AndroidData) }
                        )
                        RestrictedStatusCard(
                            status = report.androidObbStatus,
                            onTryOpen = { onOpenTarget(StorageTarget.AndroidObb) }
                        )
                    }
                }

                item {
                    SectionHeader("STORAGE VOLUMES (${report.storageVolumes.size})")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        report.storageVolumes.forEach { volume ->
                            StorageVolumeCard(
                                title = volume.description,
                                subtitle = buildString {
                                    append(if (volume.isPrimary) "Primary" else if (volume.isRemovable) "Removable" else "Secondary")
                                    append(" • State: ${volume.state}")
                                    volume.uuid?.let { append(" • UUID: $it") }
                                },
                                icon = if (volume.isRemovable && !volume.isPrimary) {
                                    Icons.Rounded.SdStorage
                                } else {
                                    Icons.Rounded.PhoneAndroid
                                },
                                volume = volume,
                                onClick = {
                                    if (volume.isPrimary) {
                                        onOpenTarget(StorageTarget.InternalStorage)
                                    } else {
                                        onOpenTarget(StorageTarget.ExternalSdCard(volume))
                                    }
                                }
                            )
                        }
                    }
                }

                item {
                    SectionHeader("APP-SPECIFIC FOLDERS")
                    InfoCard {
                        if (uiState.appFolders.isEmpty()) {
                            Text(
                                text = "No app-specific directories found.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            uiState.appFolders.forEach { folder ->
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(
                                        text = folder.label,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = folder.path,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${folder.itemCount} items • ${Formatters.formatBytes(folder.totalSizeBytes)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader("SYSTEM FILE MANAGERS (${report.systemFileManagers.size})")
                    InfoCard {
                        if (report.systemFileManagers.isEmpty()) {
                            Text(
                                text = "No system file manager packages detected.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            report.systemFileManagers.forEach { fm ->
                                val capabilities = buildList {
                                    if (fm.isDocumentsUi) add("DocumentsUI")
                                    if (fm.handlesDocumentDirectoryView) add("VIEW directory")
                                    if (fm.handlesDocumentRootView) add("VIEW root")
                                    if (fm.handlesAppFilesCategory) add("APP_FILES")
                                    if (fm.handlesViewDownloads) add("VIEW_DOWNLOADS")
                                    if (fm.hasLauncherActivity) add("Launcher")
                                }.joinToString(" • ")

                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(fm.appLabel, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = fm.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (capabilities.isNotEmpty()) {
                                        Text(
                                            text = capabilities,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader("DOCUMENTS PROVIDERS (${report.documentProviders.size})")
                    InfoCard {
                        if (report.documentProviders.isEmpty()) {
                            Text(
                                text = "No SAF DocumentsProviders detected.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            report.documentProviders.forEach { provider ->
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(
                                        text = "${provider.label}${if (provider.isSystemApp) " (System)" else ""}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${provider.authority} — ${provider.packageName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader("PERSISTED SAF PERMISSIONS (${uiState.persistedFolders.size})")
                InfoCard {
                    if (uiState.persistedFolders.isEmpty()) {
                        Text(
                            text = "No persisted SAF folder grants yet. Use Tools -> Select Folder to grant persistent folder access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.persistedFolders.forEach { folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (folder.isWriteGranted) "Read & Write" else "Read-only",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onOpenPersistedFolder(folder) }) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Open folder")
                                }
                                IconButton(onClick = { onRevokePersistedFolder(folder) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Revoke access",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RestrictedStatusCard(
    status: RestrictedDirectoryStatus,
    onTryOpen: () -> Unit
) {
    InfoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(status.directoryName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = status.displayPath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CompatibilityStatusChip(status = status.status)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = status.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (status.canAttemptSystemViewer) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onTryOpen) {
                    Text("Attempt System Viewer")
                }
            }
        }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun KeyValueRow(key: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
