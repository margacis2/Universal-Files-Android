package com.universalfiles.app

import android.app.Application
import com.universalfiles.app.compat.DeviceCompatibilityManager
import com.universalfiles.app.compat.SystemFileManagerLauncher
import com.universalfiles.app.storage.SafStorageRepository

class UniversalFilesApplication : Application() {

    lateinit var compatibilityManager: DeviceCompatibilityManager
        private set

    lateinit var safStorageRepository: SafStorageRepository
        private set

    override fun onCreate() {
        super.onCreate()
        compatibilityManager = DeviceCompatibilityManager(this)
        safStorageRepository = SafStorageRepository(this)
    }

    fun createLauncher(activityContext: android.content.Context): SystemFileManagerLauncher {
        return SystemFileManagerLauncher(activityContext, compatibilityManager)
    }
}
