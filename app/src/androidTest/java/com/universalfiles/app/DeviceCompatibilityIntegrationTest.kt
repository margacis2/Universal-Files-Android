package com.universalfiles.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.universalfiles.app.compat.CompatibilityEvaluator
import com.universalfiles.app.compat.DeviceCompatibilityManager
import com.universalfiles.app.compat.DocumentUriHelper
import com.universalfiles.app.compat.StorageTarget
import com.universalfiles.app.compat.SystemFileManagerLauncher
import com.universalfiles.app.storage.SafStorageRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceCompatibilityIntegrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun compatibilityManagerInspectsDeviceAndVolumesWithoutCrashing() {
        val manager = DeviceCompatibilityManager(context)
        val report = manager.inspect()

        assertTrue(report.apiLevel >= Build.VERSION_CODES.M)
        assertTrue(report.manufacturer.isNotBlank())
        assertTrue(report.model.isNotBlank())
        assertTrue(report.storageVolumes.isNotEmpty())
        assertTrue(report.storageVolumes.any { it.isPrimary })
        assertTrue(
            report.documentProviders.any {
                it.authority == CompatibilityEvaluator.EXTERNAL_STORAGE_AUTHORITY
            }
        )
        assertTrue(report.systemFileManagers.isNotEmpty())
        assertEquals("Android/data", report.androidDataStatus.directoryName)
        assertEquals("Android/obb", report.androidObbStatus.directoryName)
    }

    @Test
    fun safIntentBuildersProduceValidIntents() {
        val manager = DeviceCompatibilityManager(context)
        val launcher = SystemFileManagerLauncher(context, manager)

        val treeIntent = launcher.buildOpenDocumentTreeIntent(StorageTarget.Documents)
        assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, treeIntent.action)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            assertNotNull(
                IntentCompat.getParcelableExtra(
                    treeIntent,
                    DocumentsContract.EXTRA_INITIAL_URI,
                    Uri::class.java
                )
            )
        }

        val restrictedTreeIntent = launcher.buildOpenDocumentTreeIntent(StorageTarget.AndroidData)
        assertNull(
            IntentCompat.getParcelableExtra(
                restrictedTreeIntent,
                DocumentsContract.EXTRA_INITIAL_URI,
                Uri::class.java
            )
        )

        val openDocIntent = launcher.buildOpenDocumentIntent(allowMultiple = true)
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, openDocIntent.action)
        assertTrue(openDocIntent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))

        val createDocIntent = launcher.buildCreateDocumentIntent("sample.txt", "text/plain")
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, createDocIntent.action)
        assertEquals("sample.txt", createDocIntent.getStringExtra(Intent.EXTRA_TITLE))
    }

    @Test
    fun documentUriHelperBuildsValidExternalStorageUris() {
        val dataUri = DocumentUriHelper.buildExternalDocumentUri("primary:Android/data")
        assertEquals(CompatibilityEvaluator.EXTERNAL_STORAGE_AUTHORITY, dataUri.authority)
        assertTrue(dataUri.toString().contains("Android%2Fdata"))

        val rootUri = DocumentUriHelper.buildExternalRootUri("primary")
        assertEquals(CompatibilityEvaluator.EXTERNAL_STORAGE_AUTHORITY, rootUri.authority)
        assertTrue(rootUri.toString().endsWith("/root/primary"))
    }

    @Test
    fun appSpecificFoldersAndPersistedFoldersQueryCleanly() = runBlocking {
        val repo = SafStorageRepository(context)
        val folders = repo.getAppSpecificFolders()
        assertFalse(folders.isEmpty())
        assertTrue(folders.any { it.exists })
        // Persisted folders list may be empty on a fresh install, but must query without throwing
        val persisted = repo.getPersistedFolders()
        assertNotNull(persisted)
    }
}
