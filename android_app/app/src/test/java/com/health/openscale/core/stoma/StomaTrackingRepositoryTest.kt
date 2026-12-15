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

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StomaTrackingRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanupState()
    }

    @After
    fun tearDown() {
        cleanupState()
    }

    private fun cleanupState() {
        File(context.filesDir, "stoma_tracking_events.json").delete()
        File(context.filesDir, "stoma_tracking_events.json.tmp").delete()
        context.getSharedPreferences("stoma_tracking_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `addWater updates flows and persists across repository instances`() {
        val repo = StomaTrackingRepository(context)
        assertThat(repo.eventsFlow.value).isEmpty()
        assertThat(repo.todaySummary.value.totalWaterMl).isEqualTo(0)

        repo.addWater(250)
        repo.addWater(500)

        assertThat(repo.eventsFlow.value).hasSize(2)
        assertThat(repo.todaySummary.value.totalWaterMl).isEqualTo(750)

        val reloaded = StomaTrackingRepository(context)
        assertThat(reloaded.eventsFlow.value).hasSize(2)
        assertThat(reloaded.todaySummary.value.totalWaterMl).isEqualTo(750)
    }

    @Test
    fun `targetWaterMl and lockscreen notification preferences update flows and persist`() {
        val repo = StomaTrackingRepository(context)
        assertThat(repo.targetWaterMlFlow.value).isEqualTo(2500)
        assertThat(repo.notificationEnabledFlow.value).isTrue()

        repo.setTargetWaterMl(3000)
        assertThat(repo.targetWaterMlFlow.value).isEqualTo(3000)
        assertThat(repo.todaySummary.value.targetWaterMl).isEqualTo(3000)

        repo.setTargetWaterMl(0)
        assertThat(repo.targetWaterMlFlow.value).isEqualTo(1)

        repo.setTargetWaterMl(2000)
        repo.setNotificationEnabled(false)
        assertThat(repo.notificationEnabledFlow.value).isFalse()

        val reloaded = StomaTrackingRepository(context)
        assertThat(reloaded.targetWaterMlFlow.value).isEqualTo(2000)
        assertThat(reloaded.notificationEnabledFlow.value).isFalse()
    }

    @Test
    fun `logPouchChange and logSupportChange update today summary`() {
        val repo = StomaTrackingRepository(context)

        repo.logPouchChange("Poche 50mm grise")
        repo.logPouchChange("Vidange soir")
        repo.logSupportChange("Support semi-convexe 15-30mm")

        val summary = repo.todaySummary.value
        assertThat(summary.pouchChangeCount).isEqualTo(2)
        assertThat(summary.lastSupportChangeTimestamp).isNotNull()
        assertThat(summary.daysSinceLastSupportChange).isEqualTo(0)
        assertThat(repo.eventsFlow.value).hasSize(3)
    }

    @Test
    fun `deleteEvent and undoLastEvent remove expected events and refresh summary`() {
        val repo = StomaTrackingRepository(context)
        repo.addWater(500)
        Thread.sleep(5)
        repo.logPouchChange("Test poche")

        val firstWaterId = repo.eventsFlow.value.first { it.type == StomaEventType.WATER }.id
        assertThat(repo.deleteEvent("unknown-id")).isFalse()
        assertThat(repo.deleteEvent(firstWaterId)).isTrue()
        assertThat(repo.todaySummary.value.totalWaterMl).isEqualTo(0)
        assertThat(repo.todaySummary.value.pouchChangeCount).isEqualTo(1)

        // Add one more event later and undo it
        Thread.sleep(5)
        repo.addWater(250)
        assertThat(repo.todaySummary.value.totalWaterMl).isEqualTo(250)

        assertThat(repo.undoLastEvent()).isTrue()
        assertThat(repo.todaySummary.value.totalWaterMl).isEqualTo(0)
        assertThat(repo.todaySummary.value.pouchChangeCount).isEqualTo(1)

        assertThat(repo.undoLastEvent()).isTrue()
        assertThat(repo.eventsFlow.value).isEmpty()
        assertThat(repo.undoLastEvent()).isFalse()
    }

    @Test
    fun `computeHistorySummaries returns requested days and handles non-positive count`() {
        val repo = StomaTrackingRepository(context)
        val now = System.currentTimeMillis()
        val dayMs = 24 * 3600 * 1000L
        val events = listOf(
            StomaEvent(id = "w0", timestamp = now, type = StomaEventType.WATER, amountMl = 1200),
            StomaEvent(id = "p0", timestamp = now, type = StomaEventType.POUCH_CHANGE),
            StomaEvent(id = "w1", timestamp = now - dayMs, type = StomaEventType.WATER, amountMl = 2200),
        )

        assertThat(repo.computeHistorySummaries(events, targetWaterMl = 2500, days = 0)).isEmpty()

        val summaries = repo.computeHistorySummaries(events, targetWaterMl = 2500, days = 3)
        assertThat(summaries).hasSize(3)
        assertThat(summaries[0].totalWaterMl).isEqualTo(1200)
        assertThat(summaries[0].pouchChangeCount).isEqualTo(1)
        assertThat(summaries[1].totalWaterMl).isEqualTo(2200)
        assertThat(summaries[2].totalWaterMl).isEqualTo(0)
    }

    @Test
    fun `clinical hydration status detects OPTIMAL WARNING and CRITICAL thresholds`() {
        val repo = StomaTrackingRepository(context)

        // OPTIMAL: >= 900 ml water (independent of hour of day) and recent support change
        repo.addWater(1000)
        repo.logSupportChange()
        assertThat(repo.todaySummary.value.clinicalStatus).isEqualTo(ClinicalHydrationStatus.OPTIMAL)

        // CRITICAL: >= 4 pouch changes and < 1000 ml water today
        cleanupState()
        val criticalRepo = StomaTrackingRepository(context)
        criticalRepo.addWater(500)
        repeat(4) { criticalRepo.logPouchChange() }
        assertThat(criticalRepo.todaySummary.value.clinicalStatus).isEqualTo(ClinicalHydrationStatus.CRITICAL)

        // WARNING: last support change >= 3 days ago (with adequate water so CRITICAL doesn't trigger)
        cleanupState()
        val fourDaysAgo = System.currentTimeMillis() - 4 * 24 * 3600 * 1000L
        val json = JSONArray().apply {
            put(JSONObject().apply {
                put("id", "old_support")
                put("timestamp", fourDaysAgo)
                put("type", StomaEventType.SUPPORT_CHANGE.name)
                put("amountMl", 0)
            })
        }
        File(context.filesDir, "stoma_tracking_events.json").writeText(json.toString(), Charsets.UTF_8)

        val warningRepo = StomaTrackingRepository(context)
        warningRepo.addWater(1500)
        val warningSummary = warningRepo.todaySummary.value
        assertThat(warningSummary.daysSinceLastSupportChange).isAtLeast(3)
        assertThat(warningSummary.clinicalStatus).isEqualTo(ClinicalHydrationStatus.WARNING)
    }
}
