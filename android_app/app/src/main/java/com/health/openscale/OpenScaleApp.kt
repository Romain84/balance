/*
 * openScale
 * Copyright (C) 2025 olie.xdev <olie.xdeveloper@googlemail.com>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.health.openscale

import android.app.Application
import android.os.Build
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.health.openscale.core.data.MeasurementType
import com.health.openscale.core.database.DatabaseRepository
import com.health.openscale.core.di.clinicalEntryPoint
import com.health.openscale.core.facade.SettingsFacade
import com.health.openscale.core.healthconnect.HealthConnectSyncManager
import com.health.openscale.core.healthconnect.HealthConnectSyncScheduler
import com.health.openscale.core.utils.LogManager
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject


@HiltAndroidApp
class OpenScaleApp : Application(), Configuration.Provider {
    companion object {
        private const val TAG = "OpenScaleApp"
    }
    @Inject
    lateinit var settingsFacade: SettingsFacade
    @Inject
    lateinit var databaseRepository: DatabaseRepository
    @Inject
    lateinit var workerFactory: HiltWorkerFactory
    @Inject
    lateinit var healthConnectSyncManager: dagger.Lazy<HealthConnectSyncManager>
    @Inject
    lateinit var healthConnectSyncScheduler: dagger.Lazy<HealthConnectSyncScheduler>

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()

        initializeLogging()
        initializeDefaultData()
        if (!Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            initializeClinicalSingletons()
            initializeHealthConnect()
        }
    }

    private fun initializeClinicalSingletons() {
        applicationScope.launch(Dispatchers.IO) {
            try {
                val entryPoint = applicationContext.clinicalEntryPoint()
                entryPoint.stomaTrackingRepository()
                entryPoint.medicationRepository()
                entryPoint.stomaProductRepository()
                entryPoint.stomaOrderHistoryRepository()
                entryPoint.clinicalHealthConnectReader()
            } catch (e: Exception) {
                Log.e(TAG, "Error pre-warming clinical singletons", e)
            }
        }
    }

    private fun initializeLogging() {
        applicationScope.launch {
            val isFileLoggingEnabled = try {
                settingsFacade.isFileLoggingEnabled.first()
            } catch (e: Exception) {
                // Log to standard Android Log if our LogManager or DataStore fails early
                Log.e(TAG, "Failed to retrieve isFileLoggingEnabled setting", e)
                false
            }
            LogManager.init(applicationContext, isFileLoggingEnabled)
            LogManager.i(TAG, "LogManager initialized. File logging enabled: $isFileLoggingEnabled")
        }
    }

    private fun initializeDefaultData() {
        applicationScope.launch(Dispatchers.IO) { // Use IO dispatcher for database operations
            try {
                val isFirstActualStart = settingsFacade.isFirstAppStart.first()
                LogManager.d(TAG, "Checking for first app start. isFirstAppStart: $isFirstActualStart")

                if (isFirstActualStart) {
                    LogManager.i(TAG, "First app start detected. Inserting default measurement types...")
                    databaseRepository.insertAllMeasurementTypes(MeasurementType.seedRows())
                    settingsFacade.setFirstAppStartCompleted(false)
                    LogManager.i(TAG, "Default measurement types inserted and first start marked as completed.")
                } else {
                    LogManager.d(TAG, "Not the first app start. Default data should already exist.")
                }
            } catch (e: Exception) {
                LogManager.e(TAG, "Error during first-start data initialization", e)
            }
        }
    }

    private fun initializeHealthConnect() {
        applicationScope.launch(Dispatchers.IO) {
            try {
                val manager = healthConnectSyncManager.get()
                if (manager.availability() == HealthConnectClient.SDK_AVAILABLE) {
                    val granted = manager.grantedPermissions()
                    val hasWrite = granted.any { it in HealthConnectSyncManager.WRITE_PERMISSIONS }
                    if (hasWrite) {
                        LogManager.i(TAG, "Health Connect write permissions detected. Ensuring sync is enabled.")
                        val isEnabled = manager.isEnabled()
                        if (!isEnabled) {
                            manager.setEnabled(true)
                            manager.setHistoryScope(includeHistory = true)
                        }
                        healthConnectSyncScheduler.get().scheduleRecoverySync()
                        healthConnectSyncScheduler.get().enqueue(fullHistory = false)
                        applicationContext.clinicalEntryPoint()
                            .stomaTrackingRepository()
                            .syncWithHealthConnect()
                    }
                }
            } catch (e: Exception) {
                LogManager.e(TAG, "Error initializing Health Connect sync", e)
            }
        }
    }


    override val workManagerConfiguration: Configuration by lazy {
        Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
    }
}