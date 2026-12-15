/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.core.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.health.openscale.core.data.ActivityLevel
import com.health.openscale.core.data.GenderType
import com.health.openscale.core.data.HealthCheckin
import com.health.openscale.core.data.MeasurementType
import com.health.openscale.core.data.User
import com.health.openscale.core.di.clinicalEntryPoint
import com.health.openscale.core.healthconnect.ClinicalHeartRateSummary
import com.health.openscale.core.healthconnect.ClinicalHrvSummary
import com.health.openscale.core.healthconnect.ClinicalSleepSummary
import com.health.openscale.core.healthconnect.ClinicalSpo2Summary
import com.health.openscale.core.healthconnect.ClinicalStepsSummary
import com.health.openscale.core.healthconnect.ClinicalTempSummary
import com.health.openscale.core.medication.MedicationRepository
import com.health.openscale.core.stoma.StomaTrackingRepository
import com.health.openscale.testutil.Fixtures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.OutputStream
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MedicalReportGeneratorTest {

    private data class DrawnText(val pageNumber: Int, val text: String, val color: Int)

    private class FakePdfDocumentAdapter : PdfDocumentAdapter {
        private val bitmaps = mutableListOf<Bitmap>()
        val finishedPages = mutableListOf<Int>()
        val drawnTexts = mutableListOf<DrawnText>()

        private class RecordingCanvas(
            bitmap: Bitmap,
            private val pageNumber: Int,
            private val sink: MutableList<DrawnText>
        ) : Canvas(bitmap) {
            override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
                sink.add(DrawnText(pageNumber, text, paint.color))
                super.drawText(text, x, y, paint)
            }
        }

        private class Page(val pageNumber: Int, override val canvas: Canvas) : PdfPageHandle

        override fun startPage(width: Int, height: Int, pageNumber: Int): PdfPageHandle {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmaps.add(bitmap)
            return Page(pageNumber, RecordingCanvas(bitmap, pageNumber, drawnTexts))
        }

        override fun finishPage(page: PdfPageHandle) {
            finishedPages.add((page as Page).pageNumber)
        }

        override fun writeTo(out: OutputStream) {
            val content = "%PDF-1.4\n" + finishedPages.joinToString("\n") { "Page $it" }
            out.write(content.toByteArray())
        }

        override fun close() {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            bitmaps.clear()
        }

        fun allText(): String = drawnTexts.joinToString("\n") { it.text }
    }

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val testUser = User(
        id = 1,
        name = "Sophie Martin",
        birthDate = 0L,
        gender = GenderType.FEMALE,
        heightCm = 168.0f,
        activityLevel = ActivityLevel.MODERATE,
        useAssistedWeighing = false
    )

    @Before
    fun setUp() {
        cleanupClinicalState()
    }

    @After
    fun tearDown() {
        cleanupClinicalState()
    }

    private fun cleanupClinicalState() {
        listOf(
            "stoma_tracking_events.json",
            "stoma_tracking_events.json.tmp",
            "medications_intake.json",
            "medications_intake.json.tmp"
        ).forEach { File(context.filesDir, it).delete() }

        context.getSharedPreferences("stoma_tracking_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val entryPoint = runCatching { context.clinicalEntryPoint() }.getOrNull()
        entryPoint?.medicationRepository()?.loadIntakes()
        entryPoint?.stomaTrackingRepository()?.let { stoma ->
            stoma.getAllEvents().forEach { stoma.deleteEvent(it.id) }
            stoma.setTargetWaterMl(2500)
            stoma.setNotificationEnabled(true)
        }
    }

    @Test
    fun `generateReport produces valid non-empty PDF file with default data`() {
        val fakeDoc = FakePdfDocumentAdapter()
        val pdfFile = MedicalReportGenerator.generateReport(
            context = context,
            user = testUser,
            months = 3,
            measurements = emptyList(),
            checkins = emptyList(),
            documentFactory = { fakeDoc }
        )

        assertThat(pdfFile).isNotNull()
        assertThat(pdfFile.exists()).isTrue()
        assertThat(pdfFile.length()).isGreaterThan(0L)
        assertThat(pdfFile.name).contains("Sophie_Martin")
        assertThat(fakeDoc.finishedPages).containsExactly(1, 2).inOrder()
    }

    @Test
    fun `generateReport handles 7 days period correctly`() {
        val fakeDoc = FakePdfDocumentAdapter()
        val pdfFile = MedicalReportGenerator.generateReport(
            context = context,
            user = testUser,
            months = 0,
            measurements = emptyList(),
            checkins = emptyList(),
            periodDays = 7,
            documentFactory = { fakeDoc }
        )

        assertThat(pdfFile).isNotNull()
        assertThat(pdfFile.exists()).isTrue()
        assertThat(pdfFile.length()).isGreaterThan(0L)
        assertThat(fakeDoc.finishedPages).containsExactly(1, 2).inOrder()
    }

    @Test
    fun `generateReport succeeds with clinical data and health connect summaries`() {
        val fakeDoc = FakePdfDocumentAdapter()
        val now = System.currentTimeMillis()
        val weightType = MeasurementType(id = 1, identity = MeasurementType.WEIGHT.identity)
        val waterType = MeasurementType(id = 2, identity = MeasurementType.WATER.identity)

        val mwv = Fixtures.mwv(
            measurementId = 1,
            timestamp = now,
            values = listOf(
                Fixtures.valueWithType(weightType, 62.5f, measurementId = 1),
                Fixtures.valueWithType(waterType, 53.0f, measurementId = 1)
            )
        )

        val checkin = HealthCheckin(
            id = 1,
            userId = 1,
            timestamp = now,
            painScore = 3,
            cycleSensation = true,
            stomaIncident = false,
            bristolScale = 4,
            bloatingLevel = "NONE",
            glutenExposure = "NONE"
        )

        val sleep = ClinicalSleepSummary(hasData = true, avgDurationMinutes = 450, avgAwakeningsPerNight = 1.2f, totalNights = 10)
        val temp = ClinicalTempSummary(hasData = true, avgTempCelsius = 36.6f, deltaCelsius = 0.35f, highPhaseDetected = true)
        val hr = ClinicalHeartRateSummary(hasData = true, avgRestingBpm = 62, minBpm = 55, maxBpm = 75)
        val hrv = ClinicalHrvSummary(hasData = true, avgRmssdMs = 45.0f, minRmssdMs = 32.0f, maxRmssdMs = 60.0f)
        val spo2 = ClinicalSpo2Summary(hasData = true, avgSpo2Percent = 97.5f, minSpo2Percent = 95.0f)
        val steps = ClinicalStepsSummary(hasData = true, avgDailySteps = 6500, totalSteps = 65000, daysRecorded = 10)

        val pdfFile = MedicalReportGenerator.generateReport(
            context = context,
            user = testUser,
            months = 1,
            measurements = listOf(mwv),
            checkins = listOf(checkin),
            sleepSummary = sleep,
            tempSummary = temp,
            hrSummary = hr,
            stepsSummary = steps,
            hrvSummary = hrv,
            spo2Summary = spo2,
            specialist = "Gastro-entérologue",
            consultationMotif = "Bilan trimestriel colostomie & endométriose",
            documentFactory = { fakeDoc }
        )

        assertThat(pdfFile).isNotNull()
        assertThat(pdfFile.exists()).isTrue()
        assertThat(pdfFile.length()).isGreaterThan(0L)
        assertThat(fakeDoc.finishedPages).containsExactly(1, 2).inOrder()
    }

    @Test
    fun `generateReport uses missing data guards and avoids false critical dehydration alert`() {
        val fakeDoc = FakePdfDocumentAdapter()
        val now = System.currentTimeMillis()
        val mildCheckin = HealthCheckin(
            id = 1,
            userId = 1,
            timestamp = now,
            painScore = 2,
            cycleSensation = false,
            stomaIncident = false,
            bristolScale = null,
            bloatingLevel = "NONE",
            glutenExposure = "NONE"
        )

        MedicalReportGenerator.generateReport(
            context = context,
            user = testUser,
            months = 0,
            measurements = emptyList(),
            checkins = listOf(mildCheckin),
            periodDays = 7,
            documentFactory = { fakeDoc }
        )

        val rendered = fakeDoc.allText()
        assertThat(rendered).contains("COLOPLAST SENSURA® MIO CLICK 50MM")
        assertThat(rendered).contains("15-30mm (50mm)")
        assertThat(rendered).contains("--")
        assertThat(rendered).contains("Non renseigné")
        assertThat(rendered).contains("ÉQUILIBRE OPTIMAL")
        assertThat(rendered).doesNotContain("ATTENTION REQUISE")
        assertThat(rendered).doesNotContain("Déficit hydrique")
        assertClinicalTextCompliance(rendered)
    }

    @Test
    fun `generateReport renders real stoma and medication data across 7d 30d and 3m periods`() {
        val entryPoint = runCatching { context.clinicalEntryPoint() }.getOrNull()
        val stomaRepo = entryPoint?.stomaTrackingRepository() ?: StomaTrackingRepository(context)
        val medRepo = entryPoint?.medicationRepository() ?: MedicationRepository(context)

        stomaRepo.addWater(2000)
        stomaRepo.logPouchChange("Poche 50mm")
        stomaRepo.logSupportChange("Support 50mm")
        medRepo.logIntake(
            name = "Paracétamol",
            dosage = "1000 mg",
            initialPainScore = 8,
            postPainScore = 2
        )

        val now = System.currentTimeMillis()
        val checkin = HealthCheckin(
            id = 2,
            userId = 1,
            timestamp = now,
            painScore = 3,
            cycleSensation = true,
            stomaIncident = false,
            bristolScale = 4,
            bloatingLevel = "NONE",
            glutenExposure = "NONE"
        )

        val periods = listOf(
            0 to 7,
            1 to null,
            3 to null
        )

        for ((months, periodDays) in periods) {
            val fakeDoc = FakePdfDocumentAdapter()
            val pdfFile = MedicalReportGenerator.generateReport(
                context = context,
                user = testUser,
                months = months,
                measurements = emptyList(),
                checkins = listOf(checkin),
                periodDays = periodDays,
                documentFactory = { fakeDoc }
            )

            assertThat(pdfFile.exists()).isTrue()
            assertThat(fakeDoc.finishedPages).containsExactly(1, 2).inOrder()

            val rendered = fakeDoc.allText()
            assertThat(rendered).contains("2,00 L / j")
            assertThat(rendered).contains("Total : 1 poche(s)")
            assertThat(rendered).contains("Support semi-convexe 15-30mm (50mm)")
            assertThat(rendered).contains("Paracétamol")
            assertThat(rendered).contains("Soulagement moyen : 75%")
            assertThat(rendered).contains("50MM")
            assertClinicalTextCompliance(rendered)
        }
    }

    @Test
    fun `generateReport triggers critical dehydration alert only when low water is actually logged`() {
        val entryPoint = runCatching { context.clinicalEntryPoint() }.getOrNull()
        val stomaRepo = entryPoint?.stomaTrackingRepository() ?: StomaTrackingRepository(context)
        stomaRepo.addWater(1000)

        val checkin = HealthCheckin(
            id = 3,
            userId = 1,
            timestamp = System.currentTimeMillis(),
            painScore = 2,
            stomaIncident = false
        )

        val fakeDoc = FakePdfDocumentAdapter()
        MedicalReportGenerator.generateReport(
            context = context,
            user = testUser,
            months = 0,
            measurements = emptyList(),
            checkins = listOf(checkin),
            periodDays = 7,
            documentFactory = { fakeDoc }
        )

        val rendered = fakeDoc.allText()
        assertThat(rendered).contains("1,00 L / j")
        assertThat(rendered).contains("Déficit hydrique (<1.5L)")
        assertThat(rendered).contains("ATTENTION REQUISE")
        assertClinicalTextCompliance(rendered)
    }

    private fun assertClinicalTextCompliance(rendered: String) {
        val upper = rendered.uppercase(Locale.FRANCE)
        val lower = rendered.lowercase(Locale.FRANCE)
        assertThat(upper).doesNotContain("60MM")
        assertThat(rendered).doesNotContain("15-40mm")
        assertThat(upper).doesNotContain("ALD 100%")
        assertThat(lower).doesNotContain("règles")
    }
}
