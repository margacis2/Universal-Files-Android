package com.universalfiles.app.compat

import android.app.DownloadManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import java.io.File

/**
 * Inspects device capabilities, installed DocumentsProviders, system file managers,
 * storage volumes, and Android/data + Android/obb accessibility without using root,
 * ADB, Shizuku, or non-public exploits.
 */
class DeviceCompatibilityManager(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    fun inspect(): DeviceCompatibilityReport {
        val providers = discoverDocumentProviders()
        val fileManagers = discoverFileManagers()
        val preferredDocumentsUi = CompatibilityEvaluator.selectPreferredDocumentsUiPackage(fileManagers)
        val hasExternalStorageProvider = providers.any {
            it.authority == CompatibilityEvaluator.EXTERNAL_STORAGE_AUTHORITY
        }
        val hasDirectoryViewer = fileManagers.any { it.handlesDocumentDirectoryView }

        val apiLevel = Build.VERSION.SDK_INT
        val androidVersion = Build.VERSION.RELEASE ?: apiLevel.toString()
        val securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Build.VERSION.SECURITY_PATCH
        } else {
            null
        }
        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" }
        val brand = Build.BRAND.orEmpty().ifBlank { manufacturer }
        val model = Build.MODEL.orEmpty().ifBlank { "Unknown" }

        val androidDataStatus = CompatibilityEvaluator.evaluateRestrictedDirectory(
            directoryName = "Android/data",
            documentId = "primary:Android/data",
            displayPath = "/storage/emulated/0/Android/data",
            apiLevel = apiLevel,
            androidVersion = androidVersion,
            manufacturer = manufacturer,
            hasExternalStorageProvider = hasExternalStorageProvider,
            hasDirectoryViewer = hasDirectoryViewer
        )

        val androidObbStatus = CompatibilityEvaluator.evaluateRestrictedDirectory(
            directoryName = "Android/obb",
            documentId = "primary:Android/obb",
            displayPath = "/storage/emulated/0/Android/obb",
            apiLevel = apiLevel,
            androidVersion = androidVersion,
            manufacturer = manufacturer,
            hasExternalStorageProvider = hasExternalStorageProvider,
            hasDirectoryViewer = hasDirectoryViewer
        )

        val volumes = discoverStorageVolumes()

        return DeviceCompatibilityReport(
            apiLevel = apiLevel,
            androidVersion = androidVersion,
            securityPatch = securityPatch,
            manufacturer = manufacturer,
            brand = brand,
            model = model,
            documentProviders = providers,
            systemFileManagers = fileManagers,
            preferredDocumentsUiPackage = preferredDocumentsUi,
            storageVolumes = volumes,
            androidDataStatus = androidDataStatus,
            androidObbStatus = androidObbStatus,
            hasSafTreeSupport = true, // minSdk is 23, SAF OPEN_DOCUMENT_TREE arrived in API 21
            hasInitialUriSupport = apiLevel >= Build.VERSION_CODES.O
        )
    }

    fun discoverDocumentProviders(): List<DocumentProviderInfo> {
        val intent = Intent(DocumentsContract.PROVIDER_INTERFACE)
        val resolveInfos = queryIntentContentProvidersCompat(intent)
        return resolveInfos.mapNotNull { info ->
            val providerInfo = info.providerInfo ?: return@mapNotNull null
            val authority = providerInfo.authority ?: return@mapNotNull null
            val appInfo = providerInfo.applicationInfo
            val label = runCatching {
                providerInfo.loadLabel(packageManager).toString()
            }.getOrDefault(providerInfo.packageName)
            val isSystem = appInfo != null &&
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            DocumentProviderInfo(
                authority = authority,
                packageName = providerInfo.packageName,
                label = label,
                isSystemApp = isSystem
            )
        }.distinctBy { it.authority }
            .sortedWith(compareByDescending<DocumentProviderInfo> { it.isSystemApp }.thenBy { it.label })
    }

    fun discoverFileManagers(): List<FileManagerAppInfo> {
        val dirViewPkgs = queryPackagesForIntent(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    DocumentsContract.buildDocumentUri(
                        CompatibilityEvaluator.EXTERNAL_STORAGE_AUTHORITY,
                        "primary:"
                    ),
                    DocumentsContract.Document.MIME_TYPE_DIR
                )
            }
        )

        val rootViewPkgs = queryPackagesForIntent(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    DocumentsContract.buildRootUri(
                        CompatibilityEvaluator.EXTERNAL_STORAGE_AUTHORITY,
                        CompatibilityEvaluator.PRIMARY_ROOT_ID
                    ),
                    "vnd.android.document/root"
                )
            }
        )

        val appFilesPkgs = queryPackagesForIntent(
            Intent(Intent.ACTION_MAIN).apply {
                addCategory("android.intent.category.APP_FILES")
            }
        )

        val downloadsPkgs = queryPackagesForIntent(
            Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
        )

        val candidatePackages = linkedSetOf<String>().apply {
            addAll(CompatibilityEvaluator.KNOWN_DOCUMENTS_UI_PACKAGES)
            addAll(dirViewPkgs)
            addAll(rootViewPkgs)
            addAll(appFilesPkgs)
            addAll(downloadsPkgs)
            addAll(CompatibilityEvaluator.DOCUMENTED_OEM_FILE_MANAGER_PACKAGES)
        }

        return candidatePackages.mapNotNull { pkg ->
            val appInfo = getApplicationInfoOrNull(pkg) ?: return@mapNotNull null
            val label = runCatching {
                packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg)
            val hasLauncher = packageManager.getLaunchIntentForPackage(pkg) != null
            val isDocumentsUi = pkg in CompatibilityEvaluator.KNOWN_DOCUMENTS_UI_PACKAGES ||
                pkg.contains("documentsui", ignoreCase = true)

            val handlesDir = pkg in dirViewPkgs
            val handlesRoot = pkg in rootViewPkgs
            val handlesAppFiles = pkg in appFilesPkgs
            val handlesDownloads = pkg in downloadsPkgs

            if (!hasLauncher && !handlesDir && !handlesRoot && !handlesAppFiles && !handlesDownloads && !isDocumentsUi) {
                return@mapNotNull null
            }

            FileManagerAppInfo(
                packageName = pkg,
                appLabel = label,
                hasLauncherActivity = hasLauncher,
                handlesDocumentDirectoryView = handlesDir,
                handlesDocumentRootView = handlesRoot,
                handlesAppFilesCategory = handlesAppFiles,
                handlesViewDownloads = handlesDownloads,
                isDocumentsUi = isDocumentsUi
            )
        }.sortedWith(
            compareByDescending<FileManagerAppInfo> { it.isDocumentsUi }
                .thenByDescending { it.handlesDocumentDirectoryView }
                .thenByDescending { it.handlesDocumentRootView }
                .thenBy { it.appLabel }
        )
    }

    fun discoverStorageVolumes(): List<StorageVolumeInfo> {
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && storageManager != null) {
            val volumes = storageManager.storageVolumes
            if (volumes.isNotEmpty()) {
                return volumes.mapIndexed { index, volume ->
                    buildVolumeInfo(volume, index, storageManager)
                }
            }
        }
        return listOf(buildLegacyPrimaryVolume())
    }

    private fun buildVolumeInfo(
        volume: StorageVolume,
        index: Int,
        storageManager: StorageManager
    ): StorageVolumeInfo {
        val isPrimary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) volume.isPrimary else index == 0
        val isRemovable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) volume.isRemovable else false
        val isEmulated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) volume.isEmulated else true
        val uuid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) volume.uuid else null
        val state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) volume.state else Environment.MEDIA_MOUNTED
        val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            volume.getDescription(context).orEmpty().ifBlank {
                if (isPrimary) "Internal Storage" else "External Storage"
            }
        } else {
            "Internal Storage"
        }

        val rootId = when {
            isPrimary -> CompatibilityEvaluator.PRIMARY_ROOT_ID
            !uuid.isNullOrBlank() -> uuid
            else -> "external_$index"
        }

        val dirFile = resolveVolumeDirectory(volume, isPrimary, uuid)
        val (total, free) = readStorageSpace(isPrimary, uuid, dirFile, storageManager)
        val used = if (total != null && free != null && total >= free) total - free else null

        return StorageVolumeInfo(
            id = if (isPrimary) "primary" else (uuid ?: "volume_$index"),
            description = description,
            isPrimary = isPrimary,
            isRemovable = isRemovable,
            isEmulated = isEmulated,
            state = state,
            uuid = uuid,
            documentRootId = rootId,
            totalBytes = total,
            freeBytes = free,
            usedBytes = used,
            pathHint = dirFile?.absolutePath
        )
    }

    private fun resolveVolumeDirectory(
        volume: StorageVolume,
        isPrimary: Boolean,
        uuid: String?
    ): File? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            volume.directory?.let { return it }
        }
        if (isPrimary) {
            @Suppress("DEPRECATION")
            return Environment.getExternalStorageDirectory()
        }
        if (!uuid.isNullOrBlank()) {
            val externalAppDirs = context.getExternalFilesDirs(null)
            for (dir in externalAppDirs) {
                val path = dir?.absolutePath ?: continue
                val marker = "/$uuid/"
                val idx = path.indexOf(marker)
                if (idx >= 0) {
                    return File(path.substring(0, idx + uuid.length + 1))
                }
            }
        }
        return null
    }

    private fun readStorageSpace(
        isPrimary: Boolean,
        uuid: String?,
        dirFile: File?,
        storageManager: StorageManager
    ): Pair<Long?, Long?> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isPrimary) {
            runCatching {
                val statsManager =
                    context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                if (statsManager != null) {
                    val total = statsManager.getTotalBytes(StorageManager.UUID_DEFAULT)
                    val free = statsManager.getFreeBytes(StorageManager.UUID_DEFAULT)
                    if (total > 0L) return total to free
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !uuid.isNullOrBlank()) {
            runCatching {
                val parsedUuid = storageManager.getUuidForPath(dirFile ?: return@runCatching)
                val statsManager =
                    context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                if (statsManager != null) {
                    val total = statsManager.getTotalBytes(parsedUuid)
                    val free = statsManager.getFreeBytes(parsedUuid)
                    if (total > 0L) return total to free
                }
            }
        }
        if (dirFile != null && dirFile.exists()) {
            runCatching {
                val statFs = StatFs(dirFile.absolutePath)
                return statFs.totalBytes to statFs.availableBytes
            }
        }
        return null to null
    }

    private fun buildLegacyPrimaryVolume(): StorageVolumeInfo {
        @Suppress("DEPRECATION")
        val dir = Environment.getExternalStorageDirectory()
        val (total, free) = runCatching {
            val statFs = StatFs(dir.absolutePath)
            statFs.totalBytes to statFs.availableBytes
        }.getOrDefault(null to null)
        val used = if (total != null && free != null && total >= free) total - free else null
        return StorageVolumeInfo(
            id = "primary",
            description = "Internal Storage",
            isPrimary = true,
            isRemovable = false,
            isEmulated = Environment.isExternalStorageEmulated(),
            state = Environment.getExternalStorageState(),
            uuid = null,
            documentRootId = CompatibilityEvaluator.PRIMARY_ROOT_ID,
            totalBytes = total,
            freeBytes = free,
            usedBytes = used,
            pathHint = dir.absolutePath
        )
    }

    private fun queryPackagesForIntent(intent: Intent): Set<String> {
        val results = queryIntentActivitiesCompat(intent)
        return results.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun queryIntentActivitiesCompat(intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }

    private fun queryIntentContentProvidersCompat(intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentContentProviders(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentContentProviders(intent, 0)
        }
    }

    private fun getApplicationInfoOrNull(packageName: String): ApplicationInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
        }.getOrNull()
    }
}
