/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.ui.shared

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.openscale.core.data.StomaOrderHistoryEntry
import com.health.openscale.core.data.StomaOrderHistoryRepository
import com.health.openscale.core.data.StomaOrderItemRecord
import com.health.openscale.core.data.StomaProduct
import com.health.openscale.core.data.StomaProductRepository
import com.health.openscale.core.healthconnect.ClinicalHealthConnectReader
import com.health.openscale.core.healthconnect.NightBiomarkersSummary
import com.health.openscale.core.medication.MedicationIntake
import com.health.openscale.core.medication.MedicationRepository
import com.health.openscale.core.medication.MedicationStats
import com.health.openscale.core.stoma.DailyStomaSummary
import com.health.openscale.core.stoma.StomaEvent
import com.health.openscale.core.stoma.StomaNotificationManager
import com.health.openscale.core.stoma.StomaTrackingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ClinicalTrackingViewModel @Inject constructor(
    private val stomaTrackingRepository: StomaTrackingRepository,
    private val medicationRepository: MedicationRepository,
    private val stomaProductRepository: StomaProductRepository,
    private val stomaOrderHistoryRepository: StomaOrderHistoryRepository,
    private val clinicalHealthConnectReader: ClinicalHealthConnectReader,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {

    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    val stomaEvents: StateFlow<List<StomaEvent>> = stomaTrackingRepository.eventsFlow
    val todayStomaSummary: StateFlow<DailyStomaSummary> = stomaTrackingRepository.todaySummary
    val isLockscreenNotifEnabled: StateFlow<Boolean> = stomaTrackingRepository.notificationEnabledFlow
    val targetWaterMl: StateFlow<Int> = stomaTrackingRepository.targetWaterMlFlow

    val medicationIntakes: StateFlow<List<MedicationIntake>> = medicationRepository.intakes
    val stomaProducts: StateFlow<List<StomaProduct>> = stomaProductRepository.products
    val stomaOrderHistory: StateFlow<List<StomaOrderHistoryEntry>> = stomaOrderHistoryRepository.ordersFlow
    val customStomaPreset: StateFlow<Map<String, Int>> = stomaOrderHistoryRepository.customPresetFlow

    private val _nightBiomarkers = MutableStateFlow<NightBiomarkersSummary?>(null)
    val nightBiomarkers: StateFlow<NightBiomarkersSummary?> = _nightBiomarkers.asStateFlow()

    private val _isRefreshingWatch = MutableStateFlow(false)
    val isRefreshingWatch: StateFlow<Boolean> = _isRefreshingWatch.asStateFlow()

    private fun refreshNotificationIfEnabled() {
        if (stomaTrackingRepository.isNotificationEnabled()) {
            StomaNotificationManager.showOrUpdateNotification(
                context,
                stomaTrackingRepository.getTodaySummary()
            )
        }
    }

    fun addWater(amountMl: Int, onDone: (() -> Unit)? = null) {
        viewModelScope.launch(ioDispatcher) {
            stomaTrackingRepository.addWater(amountMl)
            refreshNotificationIfEnabled()
            if (onDone != null) {
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    fun logPouchChange(note: String? = null, onDone: (() -> Unit)? = null) {
        viewModelScope.launch(ioDispatcher) {
            stomaTrackingRepository.logPouchChange(note)
            refreshNotificationIfEnabled()
            if (onDone != null) {
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    fun logSupportChange(note: String? = null, onDone: (() -> Unit)? = null) {
        viewModelScope.launch(ioDispatcher) {
            stomaTrackingRepository.logSupportChange(note)
            refreshNotificationIfEnabled()
            if (onDone != null) {
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    fun deleteStomaEvent(id: String, onDone: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch(ioDispatcher) {
            val deleted = stomaTrackingRepository.deleteEvent(id)
            if (deleted) {
                refreshNotificationIfEnabled()
            }
            if (onDone != null) {
                withContext(Dispatchers.Main) { onDone(deleted) }
            }
        }
    }

    fun undoLastStomaEvent(onDone: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch(ioDispatcher) {
            val undone = stomaTrackingRepository.undoLastEvent()
            if (undone) {
                refreshNotificationIfEnabled()
            }
            if (onDone != null) {
                withContext(Dispatchers.Main) { onDone(undone) }
            }
        }
    }

    fun setLockscreenNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch(ioDispatcher) {
            stomaTrackingRepository.setNotificationEnabled(enabled)
            if (enabled) {
                StomaNotificationManager.showOrUpdateNotification(
                    context,
                    stomaTrackingRepository.getTodaySummary()
                )
            } else {
                StomaNotificationManager.cancelNotification(context)
            }
        }
    }

    fun setTargetWaterMl(targetMl: Int) {
        viewModelScope.launch(ioDispatcher) {
            stomaTrackingRepository.setTargetWaterMl(targetMl)
            refreshNotificationIfEnabled()
        }
    }

    fun syncWaterWithHealthConnect(onResult: ((Int) -> Unit)? = null) {
        viewModelScope.launch(ioDispatcher) {
            val imported = stomaTrackingRepository.syncWithHealthConnect()
            if (imported > 0) {
                refreshNotificationIfEnabled()
            }
            if (onResult != null) {
                withContext(Dispatchers.Main) { onResult(imported) }
            }
        }
    }

    fun refreshWatchBiomarkers(force: Boolean = false) {
        if (!force && _nightBiomarkers.value != null) return
        if (!_isRefreshingWatch.compareAndSet(expect = false, update = true)) return

        viewModelScope.launch(ioDispatcher) {
            try {
                val biomarkers = clinicalHealthConnectReader.readLastNightBiomarkers()
                val imported = stomaTrackingRepository.syncWithHealthConnect()
                if (imported > 0) {
                    refreshNotificationIfEnabled()
                }
                _nightBiomarkers.value = biomarkers
            } finally {
                _isRefreshingWatch.value = false
            }
        }
    }

    fun logMedicationIntake(
        name: String,
        dosage: String = "",
        category: String = "Antalgique",
        initialPainScore: Int? = null,
        postPainScore: Int? = null,
        notes: String? = null,
        onDone: (() -> Unit)? = null
    ) {
        viewModelScope.launch(ioDispatcher) {
            medicationRepository.logIntake(
                name = name,
                dosage = dosage,
                category = category,
                initialPainScore = initialPainScore,
                postPainScore = postPainScore,
                notes = notes
            )
            if (onDone != null) {
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    fun evaluateMedicationIntake(
        id: String,
        postPainScore: Int,
        notes: String? = null,
        onDone: (() -> Unit)? = null
    ) {
        viewModelScope.launch(ioDispatcher) {
            medicationRepository.evaluateIntake(
                id = id,
                postPainScore = postPainScore,
                notes = notes
            )
            if (onDone != null) {
                withContext(Dispatchers.Main) { onDone() }
            }
        }
    }

    fun deleteMedicationIntake(id: String) {
        viewModelScope.launch(ioDispatcher) {
            medicationRepository.deleteIntake(id)
        }
    }

    fun upgradeStomaCatalogIfNeeded() {
        viewModelScope.launch(ioDispatcher) {
            stomaProductRepository.upgradeCatalogToV2IfNeeded()
        }
    }

    fun addStomaProduct(product: StomaProduct) {
        viewModelScope.launch(ioDispatcher) {
            stomaProductRepository.addProduct(product)
        }
    }

    fun updateStomaProduct(product: StomaProduct) {
        viewModelScope.launch(ioDispatcher) {
            stomaProductRepository.updateProduct(product)
        }
    }

    fun deleteStomaProduct(productId: String) {
        viewModelScope.launch(ioDispatcher) {
            stomaProductRepository.deleteProduct(productId)
        }
    }

    fun resetStomaCatalogToDefaults() {
        viewModelScope.launch(ioDispatcher) {
            stomaProductRepository.resetToDefaults()
        }
    }

    fun saveCustomStomaPreset(quantities: Map<String, Int>) {
        viewModelScope.launch(ioDispatcher) {
            stomaOrderHistoryRepository.saveCustomPreset(quantities)
        }
    }

    fun reloadStomaOrders() {
        viewModelScope.launch(ioDispatcher) {
            stomaOrderHistoryRepository.loadOrders()
        }
    }

    fun saveStomaOrder(
        patientName: String,
        notes: String?,
        items: List<StomaOrderItemRecord>
    ) {
        viewModelScope.launch(ioDispatcher) {
            stomaOrderHistoryRepository.saveOrder(
                patientName = patientName,
                notes = notes,
                items = items
            )
        }
    }

    fun deleteStomaOrder(orderId: String) {
        viewModelScope.launch(ioDispatcher) {
            stomaOrderHistoryRepository.deleteOrder(orderId)
        }
    }

    fun getStomaHistorySummaries(days: Int): List<DailyStomaSummary> {
        return stomaTrackingRepository.computeHistorySummaries(
            events = stomaEvents.value,
            targetWaterMl = targetWaterMl.value,
            days = days
        )
    }

    fun computeMedicationStats(sinceTimestamp: Long? = null): List<MedicationStats> {
        return medicationRepository.computeStats(
            intakesList = medicationIntakes.value,
            sinceTimestamp = sinceTimestamp
        )
    }
}
