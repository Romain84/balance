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

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.health.openscale.core.data.StomaOrderHistoryRepository
import com.health.openscale.core.data.StomaOrderItemRecord
import com.health.openscale.core.data.StomaProductRepository
import com.health.openscale.core.healthconnect.ClinicalHealthConnectReader
import com.health.openscale.core.medication.MedicationRepository
import com.health.openscale.core.stoma.StomaEventType
import com.health.openscale.core.stoma.StomaTrackingRepository
import com.health.openscale.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClinicalTrackingViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule(UnconfinedTestDispatcher())

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private lateinit var stomaRepo: StomaTrackingRepository
    private lateinit var medRepo: MedicationRepository
    private lateinit var productRepo: StomaProductRepository
    private lateinit var orderRepo: StomaOrderHistoryRepository
    private lateinit var hcReader: ClinicalHealthConnectReader
    private lateinit var vm: ClinicalTrackingViewModel

    @Before
    fun setUp() {
        cleanupState()
        stomaRepo = StomaTrackingRepository(app)
        medRepo = MedicationRepository(app)
        productRepo = StomaProductRepository(app)
        orderRepo = StomaOrderHistoryRepository(app)
        hcReader = ClinicalHealthConnectReader(app)
        vm = ClinicalTrackingViewModel(
            stomaTrackingRepository = stomaRepo,
            medicationRepository = medRepo,
            stomaProductRepository = productRepo,
            stomaOrderHistoryRepository = orderRepo,
            clinicalHealthConnectReader = hcReader,
            context = app,
        ).apply {
            ioDispatcher = mainRule.dispatcher
        }
    }

    @After
    fun tearDown() {
        cleanupState()
    }

    private fun cleanupState() {
        listOf(
            "stoma_tracking_events.json",
            "stoma_tracking_events.json.tmp",
            "medications_intake.json",
            "medications_intake.json.tmp",
            "stoma_catalog.json",
            "stoma_catalog.json.tmp",
            "stoma_catalog_version.txt",
            "stoma_catalog_version.tmp",
            "stoma_order_history.json",
            "stoma_order_history.json.tmp",
            "stoma_custom_preset.json",
            "stoma_custom_preset.json.tmp"
        ).forEach { File(app.filesDir, it).delete() }

        app.getSharedPreferences("stoma_tracking_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `addWater updates stomaEvents and todayStomaSummary and invokes onDone`() = runBlocking {
        var callbackInvoked = false
        vm.addWater(350) { callbackInvoked = true }

        val summary = withTimeout(5_000) {
            vm.todayStomaSummary.first { it.totalWaterMl == 350 }
        }
        assertThat(callbackInvoked).isTrue()
        assertThat(summary.totalWaterMl).isEqualTo(350)
        assertThat(vm.stomaEvents.value).hasSize(1)
        assertThat(vm.stomaEvents.value.single().type).isEqualTo(StomaEventType.WATER)
    }

    @Test
    fun `setTargetWaterMl and setLockscreenNotificationEnabled update reactive StateFlows`() = runBlocking {
        vm.setTargetWaterMl(3000)
        val updatedTarget = withTimeout(5_000) {
            vm.targetWaterMl.first { it == 3000 }
        }
        assertThat(updatedTarget).isEqualTo(3000)
        assertThat(vm.todayStomaSummary.value.targetWaterMl).isEqualTo(3000)

        vm.setLockscreenNotificationEnabled(false)
        val notifDisabled = withTimeout(5_000) {
            vm.isLockscreenNotifEnabled.first { !it }
        }
        assertThat(notifDisabled).isFalse()
    }

    @Test
    fun `logPouchChange logSupportChange deleteStomaEvent and undoLastStomaEvent update flows and callbacks`() = runBlocking {
        var pouchDone = false
        vm.logPouchChange("Poche 50mm") { pouchDone = true }
        val afterPouch = withTimeout(5_000) {
            vm.todayStomaSummary.first { it.pouchChangeCount == 1 }
        }
        assertThat(pouchDone).isTrue()
        assertThat(afterPouch.pouchChangeCount).isEqualTo(1)

        var supportDone = false
        vm.logSupportChange("Support 50mm") { supportDone = true }
        val afterSupport = withTimeout(5_000) {
            vm.todayStomaSummary.first { it.lastSupportChangeTimestamp != null }
        }
        assertThat(supportDone).isTrue()
        assertThat(afterSupport.lastSupportChangeTimestamp).isNotNull()

        var undoResult: Boolean? = null
        vm.undoLastStomaEvent { undoResult = it }
        withTimeout(5_000) {
            vm.stomaEvents.first { it.size == 1 }
        }
        assertThat(undoResult).isTrue()

        val remainingId = vm.stomaEvents.value.single().id
        var deleteResult: Boolean? = null
        vm.deleteStomaEvent(remainingId) { deleteResult = it }
        withTimeout(5_000) {
            vm.stomaEvents.first { it.isEmpty() }
        }
        assertThat(deleteResult).isTrue()
    }

    @Test
    fun `logMedicationIntake and evaluateMedicationIntake update intakes flow stats and callbacks`() = runBlocking {
        var logDone = false
        vm.logMedicationIntake(
            name = "Paracétamol",
            dosage = "1000 mg",
            initialPainScore = 8
        ) { logDone = true }

        val logged = withTimeout(5_000) {
            vm.medicationIntakes.first { it.isNotEmpty() }
        }
        assertThat(logDone).isTrue()
        val intakeId = logged.single().id
        assertThat(logged.single().postPainScore).isNull()

        var evalDone = false
        vm.evaluateMedicationIntake(
            id = intakeId,
            postPainScore = 2,
            notes = "Efficace à H+1"
        ) { evalDone = true }

        val evaluated = withTimeout(5_000) {
            vm.medicationIntakes.first { list -> list.firstOrNull()?.postPainScore == 2 }
        }
        assertThat(evalDone).isTrue()
        assertThat(evaluated.single().reliefPercent).isEqualTo(75)
        assertThat(evaluated.single().notes).isEqualTo("Efficace à H+1")

        val stats = vm.computeMedicationStats()
        assertThat(stats).hasSize(1)
        assertThat(stats.single().avgReliefPercent).isEqualTo(75)
    }

    @Test
    fun `custom preset and stoma order history flows update reactively`() = runBlocking {
        assertThat(vm.stomaProducts.value).hasSize(57)

        vm.saveCustomStomaPreset(mapOf("coloplast_114139" to 2, "coloplast_165650" to 2))
        val preset = withTimeout(5_000) {
            vm.customStomaPreset.first { it.isNotEmpty() }
        }
        assertThat(preset).containsExactly("coloplast_114139", 2, "coloplast_165650", 2)

        vm.saveStomaOrder(
            patientName = "Angélique GAFFIERO",
            notes = "Commande mensuelle 50mm",
            items = listOf(
                StomaOrderItemRecord(
                    productId = "coloplast_114139",
                    ref = "114139",
                    name = "Poche fermée grise Maxi",
                    detail = "Anneau 50mm / Maxi 530ml",
                    gtin = "5701780170079",
                    quantity = 2
                )
            )
        )

        val orders = withTimeout(5_000) {
            vm.stomaOrderHistory.first { it.isNotEmpty() }
        }
        assertThat(orders.single().totalBoxes).isEqualTo(2)

        vm.deleteStomaOrder(orders.single().id)
        val afterDelete = withTimeout(5_000) {
            vm.stomaOrderHistory.first { it.isEmpty() }
        }
        assertThat(afterDelete).isEmpty()
    }
}
