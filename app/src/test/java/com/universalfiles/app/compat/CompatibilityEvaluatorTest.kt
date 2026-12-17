package com.universalfiles.app.compat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityEvaluatorTest {

    @Test
    fun `api 23 to 29 with DocumentsUI reports Supported and SAF tree allowed`() {
        for (api in listOf(23, 26, 29)) {
            val status = CompatibilityEvaluator.evaluateRestrictedDirectory(
                directoryName = "Android/data",
                documentId = "primary:Android/data",
                displayPath = "/storage/emulated/0/Android/data",
                apiLevel = api,
                androidVersion = "10",
                manufacturer = "Google",
                hasExternalStorageProvider = true,
                hasDirectoryViewer = true
            )
            assertEquals("API $api should be SUPPORTED", CompatibilityStatus.SUPPORTED, status.status)
            assertFalse("API $api should not block SAF tree", status.safTreeBlockedByOs)
            assertTrue(status.canAttemptSystemViewer)
        }
    }

    @Test
    fun `api 30 to 33 with directory viewer reports Partially Supported and SAF tree blocked`() {
        for (api in listOf(30, 31, 32, 33)) {
            val status = CompatibilityEvaluator.evaluateRestrictedDirectory(
                directoryName = "Android/obb",
                documentId = "primary:Android/obb",
                displayPath = "/storage/emulated/0/Android/obb",
                apiLevel = api,
                androidVersion = if (api == 33) "13" else "11",
                manufacturer = "Samsung",
                hasExternalStorageProvider = true,
                hasDirectoryViewer = true
            )
            assertEquals(CompatibilityStatus.PARTIALLY_SUPPORTED, status.status)
            assertTrue(status.safTreeBlockedByOs)
            assertTrue(status.canAttemptSystemViewer)
        }
    }

    @Test
    fun `api 34 to 36 reports Restricted by Android even with directory viewer`() {
        val versions = mapOf(34 to "14", 35 to "15", 36 to "16")
        val manufacturers = listOf(
            "Google", "Samsung", "Xiaomi", "Redmi", "OnePlus",
            "Vivo", "OPPO", "motorola", "Nothing", "LAVA"
        )
        for ((api, release) in versions) {
            for (oem in manufacturers) {
                val status = CompatibilityEvaluator.evaluateRestrictedDirectory(
                    directoryName = "Android/data",
                    documentId = "primary:Android/data",
                    displayPath = "/storage/emulated/0/Android/data",
                    apiLevel = api,
                    androidVersion = release,
                    manufacturer = oem,
                    hasExternalStorageProvider = true,
                    hasDirectoryViewer = true
                )
                assertEquals(
                    "API $api on $oem should be RESTRICTED_BY_ANDROID",
                    CompatibilityStatus.RESTRICTED_BY_ANDROID,
                    status.status
                )
                assertTrue(status.safTreeBlockedByOs)
                assertTrue(status.canAttemptSystemViewer)
                assertTrue(status.explanation.contains(oem))
            }
        }
    }

    @Test
    fun `missing directory viewer on api 33 plus reports Restricted with viewer false`() {
        val status = CompatibilityEvaluator.evaluateRestrictedDirectory(
            directoryName = "Android/data",
            documentId = "primary:Android/data",
            displayPath = "/storage/emulated/0/Android/data",
            apiLevel = 35,
            androidVersion = "15",
            manufacturer = "Xiaomi",
            hasExternalStorageProvider = true,
            hasDirectoryViewer = false
        )
        assertEquals(CompatibilityStatus.RESTRICTED_BY_ANDROID, status.status)
        assertFalse(status.canAttemptSystemViewer)
    }

    @Test
    fun `missing ExternalStorageProvider reports Unavailable`() {
        val status = CompatibilityEvaluator.evaluateRestrictedDirectory(
            directoryName = "Android/data",
            documentId = "primary:Android/data",
            displayPath = "/storage/emulated/0/Android/data",
            apiLevel = 35,
            androidVersion = "15",
            manufacturer = "LAVA",
            hasExternalStorageProvider = false,
            hasDirectoryViewer = false
        )
        assertEquals(CompatibilityStatus.UNAVAILABLE, status.status)
        assertFalse(status.canAttemptSystemViewer)
    }

    @Test
    fun `selectPreferredDocumentsUiPackage prioritizes Google and AOSP DocumentsUI`() {
        val oemApp = FileManagerAppInfo(
            packageName = "com.sec.android.app.myfiles",
            appLabel = "My Files",
            hasLauncherActivity = true,
            handlesDocumentDirectoryView = true,
            handlesDocumentRootView = true,
            handlesAppFilesCategory = true,
            handlesViewDownloads = false,
            isDocumentsUi = false
        )
        val googleDocUi = FileManagerAppInfo(
            packageName = "com.google.android.documentsui",
            appLabel = "Files",
            hasLauncherActivity = false,
            handlesDocumentDirectoryView = true,
            handlesDocumentRootView = true,
            handlesAppFilesCategory = false,
            handlesViewDownloads = true,
            isDocumentsUi = true
        )
        val aospDocUi = googleDocUi.copy(packageName = "com.android.documentsui")

        assertEquals(
            "com.google.android.documentsui",
            CompatibilityEvaluator.selectPreferredDocumentsUiPackage(listOf(oemApp, aospDocUi, googleDocUi))
        )
        assertEquals(
            "com.android.documentsui",
            CompatibilityEvaluator.selectPreferredDocumentsUiPackage(listOf(oemApp, aospDocUi))
        )
        assertNull(CompatibilityEvaluator.selectPreferredDocumentsUiPackage(emptyList()))
    }
}
