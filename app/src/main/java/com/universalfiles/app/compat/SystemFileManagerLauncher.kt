package com.universalfiles.app.compat

import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract

sealed class LaunchResult {
    data class Launched(
        val method: String,
        val packageName: String?,
        val warning: String? = null
    ) : LaunchResult()

    data class Restricted(
        val title: String,
        val message: String,
        val target: StorageTarget,
        val offerSafFallback: Boolean = false
    ) : LaunchResult()

    data class Unavailable(
        val title: String,
        val message: String,
        val target: StorageTarget,
        val offerSafFallback: Boolean = false
    ) : LaunchResult()
}

/**
 * Launches the device's system file manager or directory viewer using legitimate
 * Android intents (`ACTION_VIEW` with DocumentsContract URIs, `CATEGORY_APP_FILES`,
 * `ACTION_VIEW_DOWNLOADS`, and documented launcher intents) with clean fallbacks.
 */
class SystemFileManagerLauncher(
    private val context: Context,
    private val compatibilityManager: DeviceCompatibilityManager
) {
    private val packageManager: PackageManager = context.packageManager

    fun openTarget(target: StorageTarget): LaunchResult {
        val report = compatibilityManager.inspect()
        return when (target) {
            is StorageTarget.SystemFileManager -> launchGeneralFileManager(report)
            is StorageTarget.AndroidData -> launchRestrictedDirectory(target, report.androidDataStatus, report)
            is StorageTarget.AndroidObb -> launchRestrictedDirectory(target, report.androidObbStatus, report)
            is StorageTarget.ExternalSdCard -> launchSdCard(target, report)
            is StorageTarget.Downloads -> launchDownloads(target, report)
            is StorageTarget.InternalStorage -> launchStandardDirectory(target, report, allowAppFilesFallback = true)
            is StorageTarget.Documents,
            is StorageTarget.Pictures,
            is StorageTarget.Movies,
            is StorageTarget.Music -> launchStandardDirectory(target, report, allowAppFilesFallback = false)
        }
    }

    fun buildOpenDocumentTreeIntent(initialTarget: StorageTarget? = null): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && initialTarget != null && !initialTarget.isRestrictedPath) {
                DocumentUriHelper.buildInitialTreeUri(initialTarget)?.let { initialUri ->
                    putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
                }
            }
        }
    }

    fun buildOpenDocumentIntent(allowMultiple: Boolean = true): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
    }

    fun buildCreateDocumentIntent(
        suggestedName: String,
        mimeType: String = "text/plain"
    ): Intent {
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mimeType
            putExtra(Intent.EXTRA_TITLE, suggestedName)
        }
    }

    private fun launchGeneralFileManager(report: DeviceCompatibilityReport): LaunchResult {
        val preferredDocUi = report.preferredDocumentsUiPackage

        // 1. Prefer viewing primary storage root in DocumentsUI (works even when LauncherActivity is disabled).
        val rootIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(
                DocumentUriHelper.buildExternalRootUri(CompatibilityEvaluator.PRIMARY_ROOT_ID),
                "vnd.android.document/root"
            )
        }
        tryStartTargetedOrResolved(rootIntent, preferredDocUi, "DocumentsUI root view")?.let {
            return it
        }

        // 2. Official Android category for launching a file manager app.
        val appFilesIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory("android.intent.category.APP_FILES")
        }
        tryStartResolved(appFilesIntent, "APP_FILES category")?.let {
            return it
        }

        // 3. Fallback to installed system or documented OEM file manager launcher activity.
        for (app in report.systemFileManagers) {
            if (app.packageName == context.packageName) continue
            val launchIntent = packageManager.getLaunchIntentForPackage(app.packageName) ?: continue
            tryStartActivity(launchIntent, "Launcher intent", app.packageName)?.let {
                return it
            }
        }

        return LaunchResult.Unavailable(
            title = "System file manager is unavailable",
            message = "No compatible system file manager or DocumentsUI activity was found on this device. You can still browse folders using Select Folder (SAF).",
            target = StorageTarget.SystemFileManager,
            offerSafFallback = true
        )
    }

    private fun launchSdCard(
        target: StorageTarget.ExternalSdCard,
        report: DeviceCompatibilityReport
    ): LaunchResult {
        val volume = target.volume
        if (volume == null) {
            return LaunchResult.Unavailable(
                title = "No external SD card detected",
                message = "No removable SD card storage volume is currently mounted. Insert an SD card or use Select Folder (SAF) to pick another storage location.",
                target = target,
                offerSafFallback = true
            )
        }

        val preferredDocUi = report.preferredDocumentsUiPackage
        val rootUri = DocumentUriHelper.buildExternalRootUri(volume.documentRootId)
        val rootIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(rootUri, "vnd.android.document/root")
        }
        tryStartTargetedOrResolved(rootIntent, preferredDocUi, "DocumentsUI SD root")?.let {
            return it
        }

        target.documentId?.let { docId ->
            val dirIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    DocumentUriHelper.buildExternalDocumentUri(docId),
                    DocumentsContract.Document.MIME_TYPE_DIR
                )
            }
            tryStartTargetedOrResolved(dirIntent, preferredDocUi, "DocumentsUI SD directory")?.let {
                return it
            }
        }

        return LaunchResult.Unavailable(
            title = "Your device does not allow direct access to this folder.",
            message = "Direct launching of the removable SD card in the system viewer is unavailable on this firmware. Use Select Folder (SAF) to grant access to the SD card.",
            target = target,
            offerSafFallback = true
        )
    }

    private fun launchDownloads(
        target: StorageTarget.Downloads,
        report: DeviceCompatibilityReport
    ): LaunchResult {
        launchStandardDirectory(target, report, allowAppFilesFallback = false).let { result ->
            if (result is LaunchResult.Launched) return result
        }

        val viewDownloadsIntent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
        tryStartResolved(viewDownloadsIntent, "ACTION_VIEW_DOWNLOADS")?.let {
            return it
        }

        return LaunchResult.Unavailable(
            title = "System file manager is unavailable.",
            message = "Neither the system Downloads viewer nor DocumentsUI could be opened directly. You can select the Downloads folder via Select Folder (SAF).",
            target = target,
            offerSafFallback = true
        )
    }

    private fun launchStandardDirectory(
        target: StorageTarget,
        report: DeviceCompatibilityReport,
        allowAppFilesFallback: Boolean
    ): LaunchResult {
        val preferredDocUi = report.preferredDocumentsUiPackage
        val docId = target.documentId

        if (docId != null) {
            val dirIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    DocumentUriHelper.buildExternalDocumentUri(docId),
                    DocumentsContract.Document.MIME_TYPE_DIR
                )
            }
            tryStartTargetedOrResolved(dirIntent, preferredDocUi, "DocumentsUI directory view")?.let {
                return it
            }
        }

        val rootId = target.rootId
        if (rootId != null) {
            val rootIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    DocumentUriHelper.buildExternalRootUri(rootId),
                    "vnd.android.document/root"
                )
            }
            tryStartTargetedOrResolved(rootIntent, preferredDocUi, "DocumentsUI root view")?.let {
                return it
            }
        }

        if (allowAppFilesFallback) {
            val generalResult = launchGeneralFileManager(report)
            if (generalResult is LaunchResult.Launched) {
                return generalResult
            }
        }

        return LaunchResult.Unavailable(
            title = "Your device does not allow direct access to this folder.",
            message = "No system file manager activity responded to open ${target.displayName} directly. You can use Select Folder (SAF) to browse a supported storage location.",
            target = target,
            offerSafFallback = true
        )
    }

    private fun launchRestrictedDirectory(
        target: StorageTarget,
        status: RestrictedDirectoryStatus,
        report: DeviceCompatibilityReport
    ): LaunchResult {
        val docId = target.documentId
            ?: return LaunchResult.Unavailable(
                title = "Unavailable",
                message = status.explanation,
                target = target
            )

        if (!status.canAttemptSystemViewer) {
            return LaunchResult.Restricted(
                title = "Restricted by Android",
                message = "Android has restricted access to this directory on your device.\n\n${status.explanation}",
                target = target,
                offerSafFallback = false
            )
        }

        val dirIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(
                DocumentUriHelper.buildExternalDocumentUri(docId),
                DocumentsContract.Document.MIME_TYPE_DIR
            )
        }

        val preferredDocUi = report.preferredDocumentsUiPackage
        val outcome = tryStartTargetedOrResolved(
            intent = dirIntent,
            preferredPackage = preferredDocUi,
            method = "DocumentsUI directory view"
        )

        return if (outcome is LaunchResult.Launched) {
            val warning = if (report.apiLevel >= Build.VERSION_CODES.R) {
                "Launched ${target.displayName} in the system viewer (${outcome.packageName ?: "DocumentsUI"}). " +
                    "On Android ${report.androidVersion} (API ${report.apiLevel}), the OS or ${report.manufacturer} " +
                    "may still hide or block third-party app folders inside this directory."
            } else {
                null
            }
            outcome.copy(warning = warning)
        } else {
            LaunchResult.Restricted(
                title = "Restricted by Android",
                message = "Android has restricted access to this directory on your device.\n\n${status.explanation}",
                target = target,
                offerSafFallback = false
            )
        }
    }

    private fun tryStartTargetedOrResolved(
        intent: Intent,
        preferredPackage: String?,
        method: String
    ): LaunchResult.Launched? {
        if (!preferredPackage.isNullOrBlank()) {
            val targeted = Intent(intent).apply { setPackage(preferredPackage) }
            tryStartResolved(targeted, method)?.let { return it }
        }
        return tryStartResolved(intent, method)
    }

    private fun tryStartResolved(intent: Intent, method: String): LaunchResult.Launched? {
        val resolved = resolveActivityCompat(intent) ?: return null
        val targetPackage = resolved.activityInfo?.packageName
        if (targetPackage == context.packageName) return null
        return tryStartActivity(intent, method, targetPackage)
    }

    private fun tryStartActivity(
        intent: Intent,
        method: String,
        targetPackage: String?
    ): LaunchResult.Launched? {
        val launchIntent = Intent(intent).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(launchIntent)
            LaunchResult.Launched(method = method, packageName = targetPackage)
        } catch (_: ActivityNotFoundException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun resolveActivityCompat(intent: Intent) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }

    fun buildViewFileIntent(uri: Uri, mimeType: String?): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
