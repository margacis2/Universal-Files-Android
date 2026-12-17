package com.universalfiles.app.compat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageTargetTest {

    @Test
    fun `restricted targets are marked restricted and point to expected document ids`() {
        assertTrue(StorageTarget.AndroidData.isRestrictedPath)
        assertEquals("primary:Android/data", StorageTarget.AndroidData.documentId)

        assertTrue(StorageTarget.AndroidObb.isRestrictedPath)
        assertEquals("primary:Android/obb", StorageTarget.AndroidObb.documentId)
    }

    @Test
    fun `standard quick access targets are non-restricted and carry document ids`() {
        val standardTargets = listOf(
            StorageTarget.InternalStorage to "primary:",
            StorageTarget.Downloads to "primary:Download",
            StorageTarget.Documents to "primary:Documents",
            StorageTarget.Pictures to "primary:Pictures",
            StorageTarget.Movies to "primary:Movies",
            StorageTarget.Music to "primary:Music"
        )
        for ((target, expectedDocId) in standardTargets) {
            assertFalse(target.isRestrictedPath)
            assertEquals(expectedDocId, target.documentId)
        }
    }

    @Test
    fun `sd card target handles null and mounted volume cleanly`() {
        val unmounted = StorageTarget.ExternalSdCard(null)
        assertNull(unmounted.documentId)
        assertNull(unmounted.rootId)

        val mountedVolume = StorageVolumeInfo(
            id = "1234-5678",
            description = "SD Card",
            isPrimary = false,
            isRemovable = true,
            isEmulated = false,
            state = "mounted",
            uuid = "1234-5678",
            documentRootId = "1234-5678",
            totalBytes = 1024L,
            freeBytes = 512L,
            usedBytes = 512L,
            pathHint = "/storage/1234-5678"
        )
        val mounted = StorageTarget.ExternalSdCard(mountedVolume)
        assertEquals("1234-5678:", mounted.documentId)
        assertEquals("1234-5678", mounted.rootId)
    }
}
