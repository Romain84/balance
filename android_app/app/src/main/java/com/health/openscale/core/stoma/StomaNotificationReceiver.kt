/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.core.stoma

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.health.openscale.core.di.clinicalEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StomaNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isSupportedAction = action == StomaNotificationManager.ACTION_ADD_WATER_250 ||
            action == StomaNotificationManager.ACTION_ADD_WATER_500 ||
            action == StomaNotificationManager.ACTION_LOG_POUCH ||
            action == StomaNotificationManager.ACTION_LOG_SUPPORT ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (!isSupportedAction) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = runCatching { appContext.clinicalEntryPoint().stomaTrackingRepository() }
                    .getOrElse { StomaTrackingRepository(appContext) }

                when (action) {
                    StomaNotificationManager.ACTION_ADD_WATER_250 -> {
                        repository.addWater(250)
                    }
                    StomaNotificationManager.ACTION_ADD_WATER_500 -> {
                        repository.addWater(500)
                    }
                    StomaNotificationManager.ACTION_LOG_POUCH -> {
                        repository.logPouchChange()
                    }
                    StomaNotificationManager.ACTION_LOG_SUPPORT -> {
                        repository.logSupportChange()
                    }
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        if (!repository.isNotificationEnabled()) {
                            return@launch
                        }
                    }
                }

                if (repository.isNotificationEnabled()) {
                    val summary = repository.getTodaySummary()
                    StomaNotificationManager.showOrUpdateNotification(appContext, summary)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
