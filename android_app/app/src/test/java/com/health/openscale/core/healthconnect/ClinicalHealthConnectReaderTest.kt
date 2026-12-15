/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.core.healthconnect

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClinicalHealthConnectReaderTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val reader by lazy { ClinicalHealthConnectReader(context) }

    @Test
    fun `computeBasalTempSummary returns empty summary for empty map`() {
        val summary = reader.computeBasalTempSummary(emptyMap())

        assertThat(summary.hasData).isFalse()
        assertThat(summary.avgTempCelsius).isEqualTo(0f)
        assertThat(summary.highPhaseDetected).isFalse()
        assertThat(summary.deltaCelsius).isEqualTo(0f)
        assertThat(summary.highPhaseDaysWindow).isNull()
        assertThat(summary.latestTempCelsius).isNull()
    }

    @Test
    fun `computeBasalTempSummary handles single day without false luteal detection`() {
        val today = LocalDate.of(2026, 6, 15)
        val summary = reader.computeBasalTempSummary(mapOf(today to 36.45f))

        assertThat(summary.hasData).isTrue()
        assertThat(summary.avgTempCelsius).isWithin(0.001f).of(36.45f)
        assertThat(summary.latestTempCelsius).isWithin(0.001f).of(36.45f)
        assertThat(summary.deltaCelsius).isWithin(0.001f).of(0f)
        assertThat(summary.highPhaseDetected).isFalse()
        assertThat(summary.highPhaseDaysWindow).isNull()
    }

    @Test
    fun `computeBasalTempSummary reports no luteal shift on stable 30-day plateau`() {
        val start = LocalDate.of(2026, 5, 1)
        val dailyTemps = (0 until 30).associate { day ->
            val temp = 36.30f + (day % 3) * 0.04f // 36.30, 36.34, 36.38 -> spread < 0.25°C
            start.plusDays(day.toLong()) to temp
        }

        val summary = reader.computeBasalTempSummary(dailyTemps)

        assertThat(summary.hasData).isTrue()
        assertThat(summary.highPhaseDetected).isFalse()
        assertThat(summary.deltaCelsius).isLessThan(0.25f)
        assertThat(summary.highPhaseDaysWindow).isNull()
        assertThat(summary.latestTempCelsius).isWithin(0.001f).of(dailyTemps[start.plusDays(29)]!!)
        assertThat(summary.dailyTemps).hasSize(30)
    }

    @Test
    fun `computeBasalTempSummary detects biphasic luteal shift and picks latest temperature by date`() {
        val start = LocalDate.of(2026, 5, 1)
        // Build map in reverse date order to ensure latestTempCelsius selects max LocalDate, not last insertion
        val dailyTemps = linkedMapOf<LocalDate, Float>()
        for (day in 29 downTo 0) {
            val temp = if (day < 15) 36.25f else 36.65f // +0.40°C shift in luteal half
            dailyTemps[start.plusDays(day.toLong())] = temp
        }
        // Make the final day distinct so latestTempCelsius is unambiguously verified
        val lastDay = start.plusDays(29)
        dailyTemps[lastDay] = 36.70f

        val summary = reader.computeBasalTempSummary(dailyTemps)

        assertThat(summary.hasData).isTrue()
        assertThat(summary.highPhaseDetected).isTrue()
        assertThat(summary.deltaCelsius).isAtLeast(0.25f)
        assertThat(summary.lowPhaseAvgCelsius).isWithin(0.01f).of(36.25f)
        assertThat(summary.highPhaseAvgCelsius).isWithin(0.01f).of(36.653f)
        assertThat(summary.latestTempCelsius).isWithin(0.001f).of(36.70f)
        assertThat(summary.highPhaseDaysWindow).contains("Phase lutéale active")
    }

    @Test
    fun `readLastNightBiomarkers returns safe empty summary when Health Connect is unavailable`() = runBlocking {
        val biomarkers = reader.readLastNightBiomarkers()

        assertThat(biomarkers.hasData).isFalse()
        assertThat(biomarkers.sleep.hasData).isFalse()
        assertThat(biomarkers.temp.hasData).isFalse()
        assertThat(biomarkers.heartRate.hasData).isFalse()
        assertThat(biomarkers.hrv.hasData).isFalse()
        assertThat(biomarkers.spo2.hasData).isFalse()
    }
}
