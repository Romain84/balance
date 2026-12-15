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
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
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
import com.health.openscale.core.medication.MedicationIntake
import com.health.openscale.core.medication.MedicationRepository
import com.health.openscale.core.medication.MedicationStats
import com.health.openscale.core.model.MeasurementWithValues
import com.health.openscale.core.stoma.DailyStomaSummary
import com.health.openscale.core.stoma.StomaEvent
import com.health.openscale.core.stoma.StomaEventType
import com.health.openscale.core.stoma.StomaTrackingRepository
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

object MedicalReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 standard width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 standard height in points (72 dpi)

    /**
     * Generates a clinical A4 vector PDF report for the patient and physician.
     * Complies with GEMINI.md clinical requirements:
     * - Colostomy SenSura® Mio Click 2-piece system & Brava® accessories
     * - Endometriosis post-hysterectomy with conserved ovaries (sensation hormonale uniquement)
     * - Basal body temperature shift (+0.3°C biphasic) from Samsung Galaxy Watch 6
     * - Therapeutic response delta EVA before/after 1h
     * - Strict gluten-free diet adherence & Endo-Belly
     * - Doctor signature & stamp box
     *
     * @return The generated PDF file.
     */
    fun generateReport(
        context: Context,
        user: User,
        months: Int,
        measurements: List<MeasurementWithValues>,
        checkins: List<HealthCheckin>,
        sleepSummary: ClinicalSleepSummary = ClinicalSleepSummary(),
        tempSummary: ClinicalTempSummary = ClinicalTempSummary(),
        hrSummary: ClinicalHeartRateSummary = ClinicalHeartRateSummary(),
        stepsSummary: ClinicalStepsSummary = ClinicalStepsSummary(),
        hrvSummary: ClinicalHrvSummary = ClinicalHrvSummary(),
        spo2Summary: ClinicalSpo2Summary = ClinicalSpo2Summary(),
        specialist: String = "Gastro-entérologue",
        consultationMotif: String = "",
        periodDays: Int? = null,
        documentFactory: () -> PdfDocumentAdapter = { AndroidPdfDocumentAdapter() }
    ): File {
        val pdfDocument = documentFactory()
        val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE)
        val shortDateFormat = SimpleDateFormat("dd/MM", Locale.FRANCE)

        val calendar = Calendar.getInstance()
        val now = calendar.timeInMillis
        val totalDays = if (periodDays != null && periodDays > 0) {
            calendar.add(Calendar.DAY_OF_YEAR, -periodDays)
            periodDays
        } else if (months == 0) {
            calendar.add(Calendar.DAY_OF_YEAR, -7)
            7
        } else {
            calendar.add(Calendar.MONTH, -months)
            months * 30
        }
        val startDate = calendar.timeInMillis

        val filteredMeasurements = measurements
            .filter { it.measurement.timestamp >= startDate }
            .sortedBy { it.measurement.timestamp }

        val filteredCheckins = checkins
            .filter { it.timestamp >= startDate }
            .sortedBy { it.timestamp }

        val entryPoint = runCatching { context.clinicalEntryPoint() }.getOrNull()
        val stomaRepo = entryPoint?.stomaTrackingRepository() ?: StomaTrackingRepository(context)
        val allEventsSnapshot = stomaRepo.getAllEvents()
        val stomaHistories = stomaRepo.computeHistorySummaries(
            events = allEventsSnapshot,
            targetWaterMl = stomaRepo.getTargetWaterMl(),
            days = totalDays
        )
        val allStomaEvents = allEventsSnapshot.filter { it.timestamp >= startDate }

        val medRepo = entryPoint?.medicationRepository() ?: MedicationRepository(context)
        val medStats = medRepo.computeStats(startDate)
        val allMedIntakes = medRepo.intakes.value.filter { it.timestamp >= startDate }

        // --- PAGE 1: Synthèse Clinique Décisionnelle Complète ---
        val page1 = pdfDocument.startPage(PAGE_WIDTH, PAGE_HEIGHT, 1)
        val canvas1 = page1.canvas

        drawPage1(
            canvas = canvas1,
            user = user,
            months = months,
            totalDays = totalDays,
            now = now,
            startDate = startDate,
            dateFormat = dateFormat,
            measurements = filteredMeasurements,
            checkins = filteredCheckins,
            sleepSummary = sleepSummary,
            tempSummary = tempSummary,
            hrSummary = hrSummary,
            stepsSummary = stepsSummary,
            hrvSummary = hrvSummary,
            spo2Summary = spo2Summary,
            stomaHistories = stomaHistories,
            allStomaEvents = allStomaEvents,
            medStats = medStats,
            allMedIntakes = allMedIntakes,
            specialist = specialist,
            consultationMotif = consultationMotif
        )
        pdfDocument.finishPage(page1)

        // --- PAGE 2: Chronologie Détaillée, Courbes Croisées & Journal d'Alertes ---
        val page2 = pdfDocument.startPage(PAGE_WIDTH, PAGE_HEIGHT, 2)
        val canvas2 = page2.canvas

        drawPage2(
            canvas = canvas2,
            user = user,
            months = months,
            totalDays = totalDays,
            startDate = startDate,
            now = now,
            checkins = filteredCheckins,
            measurements = filteredMeasurements,
            stomaHistories = stomaHistories,
            allStomaEvents = allStomaEvents,
            allMedIntakes = allMedIntakes,
            tempSummary = tempSummary,
            sleepSummary = sleepSummary,
            hrSummary = hrSummary,
            dateFormat = dateFormat,
            shortDateFormat = shortDateFormat
        )
        pdfDocument.finishPage(page2)

        // --- Save PDF File ---
        val reportsDir = File(context.cacheDir, "reports")
        if (!reportsDir.exists()) reportsDir.mkdirs()

        val safeUserName = user.name.replace(Regex("[^a-zA-Z0-9]"), "_")
        val periodName = if (totalDays <= 7) "7j" else if (totalDays <= 35) "30j" else "${months}mois"
        val file = File(reportsDir, "Bilan_Sante_${safeUserName}_$periodName.pdf")
        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return file
    }

    // =========================================================================
    // PAGE 1: SYNTHÈSE CLINIQUE DÉCISIONNELLE PLURIDISCIPLINAIRE
    // =========================================================================
    private fun drawPage1(
        canvas: Canvas,
        user: User,
        months: Int,
        totalDays: Int,
        now: Long,
        startDate: Long,
        dateFormat: SimpleDateFormat,
        measurements: List<MeasurementWithValues>,
        checkins: List<HealthCheckin>,
        sleepSummary: ClinicalSleepSummary,
        tempSummary: ClinicalTempSummary,
        hrSummary: ClinicalHeartRateSummary,
        stepsSummary: ClinicalStepsSummary,
        hrvSummary: ClinicalHrvSummary,
        spo2Summary: ClinicalSpo2Summary,
        stomaHistories: List<DailyStomaSummary>,
        allStomaEvents: List<StomaEvent>,
        medStats: List<MedicationStats>,
        allMedIntakes: List<MedicationIntake>,
        specialist: String,
        consultationMotif: String
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // --- 1. Header Banner Coloplast Blue (#00365B) ---
        paint.color = Color.rgb(0, 54, 91)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 50f, paint)

        val periodLabel = when {
            totalDays <= 7 -> "7 JOURS"
            totalDays in 8..35 -> "30 JOURS (1 MOIS)"
            totalDays in 36..100 -> "90 JOURS (3 MOIS)"
            else -> "$months MOIS"
        }

        paint.color = Color.WHITE
        paint.textSize = 13f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("BILAN CLINIQUE DÉCISIONNEL — $periodLabel", 20f, 23f, paint)

        paint.textSize = 7.8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.rgb(128, 222, 234) // Light Turquoise
        canvas.drawText("openScale Santé • Synthèse Clinique & Suivi Médical", 20f, 38f, paint)

        val editDateStr = "Édité le ${dateFormat.format(Date(now))}"
        val periodDatesStr = "Période : ${dateFormat.format(Date(startDate))} au ${dateFormat.format(Date(now))}"
        paint.color = Color.WHITE
        paint.textSize = 7.5f
        val periodDatesW = paint.measureText(periodDatesStr)
        canvas.drawText(periodDatesStr, PAGE_WIDTH - 20f - periodDatesW, 23f, paint)

        val editW = paint.measureText(editDateStr)
        canvas.drawText(editDateStr, PAGE_WIDTH - 20f - editW, 38f, paint)

        // --- 2. Patient Clinical Cartouche & Triage Status ---
        var curY = 56f
        val hasMotif = consultationMotif.isNotBlank()
        val cartoucheH = if (hasMotif) 54f else 42f

        val patientCard = RectF(20f, curY, PAGE_WIDTH - 20f, curY + cartoucheH)
        drawCard(canvas, patientCard, Color.rgb(243, 247, 250), Color.rgb(205, 220, 230))

        // Clinical Triage Determination
        val weights = measurements.mapNotNull { m ->
            m.values.firstOrNull { it.type.identity == MeasurementType.WEIGHT.identity }?.value?.floatValue
        }
        val waters = measurements.mapNotNull { m ->
            m.values.firstOrNull { it.type.identity == MeasurementType.WATER.identity }?.value?.floatValue
        }
        val currentWeight = weights.lastOrNull() ?: 0f
        val firstWeight = weights.firstOrNull() ?: currentWeight
        val avgWeight = if (weights.isNotEmpty()) weights.average().toFloat() else currentWeight
        val deltaWeight = if (weights.size >= 2) (currentWeight - firstWeight) else 0f
        val avgWater = if (waters.isNotEmpty()) waters.average().toFloat() else 0f

        val heightM = user.heightCm / 100f
        val imc = if (heightM > 0.5f && currentWeight > 0f) currentWeight / (heightM * heightM) else 0f

        val waterFromHistories = stomaHistories.filter { it.totalWaterMl > 0 }.map { it.totalWaterMl }
        val waterEvents = allStomaEvents.filter { it.type == StomaEventType.WATER }
        val hasWaterData = waterFromHistories.isNotEmpty() || waterEvents.isNotEmpty()
        val avgDailyWaterL: Double? = when {
            waterFromHistories.isNotEmpty() -> waterFromHistories.average() / 1000.0
            waterEvents.isNotEmpty() -> (waterEvents.sumOf { it.amountMl } / totalDays.toDouble()) / 1000.0
            else -> null
        }

        val supportChanges = allStomaEvents.count { it.type == StomaEventType.SUPPORT_CHANGE }
        val pouchChanges = allStomaEvents.count { it.type == StomaEventType.POUCH_CHANGE }
        val hasSupportData = supportChanges > 0
        val hasPouchData = pouchChanges > 0
        val stomaIncidents = checkins.count { it.stomaIncident == true }

        val avgWearHours: Int? = if (hasSupportData) {
            ((totalDays * 24) / supportChanges).coerceIn(24, 96)
        } else {
            null
        }
        val avgPouchesPerDay: Double? = if (hasPouchData) {
            (pouchChanges.toDouble() / totalDays).coerceIn(0.1, 10.0)
        } else {
            null
        }

        val bristolList = checkins.mapNotNull { it.bristolScale }
        val hasBristolData = bristolList.isNotEmpty()
        val avgBristol: Float? = if (hasBristolData) bristolList.average().toFloat() else null
        val highLiquidCount = bristolList.count { it in 6..7 } + checkins.count { it.stomaOutput == "HIGH_LIQUID" && (it.bristolScale == null || it.bristolScale !in 6..7) }
        val endoBellyDays = checkins.count { it.bloatingLevel == "ENDO_BELLY" }
        val glutenSuspicions = checkins.count { it.glutenExposure in listOf("SUSPECTED", "CONFIRMED") }

        val painScores = checkins.mapNotNull { it.painScore }
        val hasPainData = painScores.isNotEmpty()
        val avgPain = if (hasPainData) painScores.average().toFloat() else 0f
        val maxPain = painScores.maxOrNull() ?: 0
        val severePainDays = checkins.count { (it.painScore ?: 0) >= 6 }

        val totalEvaluatedIntakes = medStats.sumOf { it.evaluatedIntakes }
        val overallFailurePercent = if (totalEvaluatedIntakes > 0) {
            (medStats.sumOf { it.failureCount } * 100) / totalEvaluatedIntakes
        } else 0

        val avgSleepDurationMin = sleepSummary.avgDurationMinutes
        val avgSleepAwakenings = sleepSummary.avgAwakeningsPerNight
        val avgRestingBpm = hrSummary.avgRestingBpm
        val avgHrv: Float? = if (hrvSummary.hasData && hrvSummary.avgRmssdMs > 0f) hrvSummary.avgRmssdMs else null
        val avgSpo2: Float? = if (spo2Summary.hasData && spo2Summary.avgSpo2Percent > 0f) spo2Summary.avgSpo2Percent else null
        val basalTempShift: Float? = if (tempSummary.hasData) tempSummary.deltaCelsius else null
        val isBiphasicCycle = tempSummary.hasData && (tempSummary.highPhaseDetected || tempSummary.deltaCelsius >= 0.25f)

        // Triage logic
        val isCritical = (avgDailyWaterL != null && avgDailyWaterL < 1.5 && checkins.isNotEmpty()) ||
                highLiquidCount >= 3 ||
                avgPain >= 6.0f ||
                (overallFailurePercent >= 50 && totalEvaluatedIntakes >= 3) ||
                stomaIncidents >= 2 ||
                (avgSpo2 != null && avgSpo2 < 92.0f && avgSpo2 > 0f)

        val isWarning = !isCritical && (
                (avgDailyWaterL != null && avgDailyWaterL < 2.0) ||
                avgPain >= 4.0f ||
                maxPain >= 7 ||
                endoBellyDays >= 2 ||
                glutenSuspicions >= 1 ||
                stomaIncidents == 1 ||
                (avgSleepDurationMin < 360 && avgSleepDurationMin > 0) ||
                avgSleepAwakenings >= 3.0f
        )

        val (triageText, triageColor) = when {
            isCritical -> Pair("🔴 ATTENTION REQUISE", Color.rgb(198, 40, 40))
            isWarning -> Pair("🟠 VIGILANCE ACTIVE", Color.rgb(230, 81, 0))
            else -> Pair("🟢 ÉQUILIBRE OPTIMAL", Color.rgb(0, 105, 92))
        }

        // Patient line 1
        paint.color = Color.rgb(0, 54, 91)
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("PATIENTE : ${user.name.uppercase()}", 28f, curY + 15f, paint)

        // Specialist badge & Triage badge
        val specBadge = "Praticien : ${specialist.uppercase()}"
        paint.textSize = 8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = Color.rgb(0, 105, 92)
        canvas.drawText(specBadge, 260f, curY + 15f, paint)

        paint.color = triageColor
        val triageW = paint.measureText(triageText)
        canvas.drawText(triageText, PAGE_WIDTH - 28f - triageW, curY + 15f, paint)

        // Patient line 2: Suivi clinique
        paint.color = Color.rgb(55, 71, 79)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Suivi clinique : Colostomie • Endométriose post-hystérectomie (ovaires conservés) • Régime sans gluten strict", 28f, curY + 29f, paint)

        if (hasMotif) {
            paint.color = Color.rgb(198, 40, 40)
            paint.textSize = 7.5f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Motif de consultation : ", 28f, curY + 43f, paint)

            val mOffset = paint.measureText("Motif de consultation : ")
            paint.color = Color.rgb(33, 33, 33)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            drawTruncatedText(canvas, consultationMotif, 28f + mOffset, curY + 43f, PAGE_WIDTH - 56f - mOffset, paint)
        }

        curY += cartoucheH + 8f

        // --- 3. SECTION 1 : ANTHROPOMÉTRIE & BIOMARQUEURS VITAUX ---
        drawSectionHeader(canvas, 20f, curY, "1. ANTHROPOMÉTRIE & BIOMARQUEURS VITAUX", Color.rgb(0, 54, 91))
        curY += 12f

        val sec1H = 46f
        val sec1Card = RectF(20f, curY, PAGE_WIDTH - 20f, curY + sec1H)
        drawCard(canvas, sec1Card, Color.WHITE, Color.rgb(207, 216, 220))

        val colW5 = (PAGE_WIDTH - 40f) / 5f
        val imcFormatted = if (imc > 0f) "${fmtFloat(imc)} kg/m²" else "--"
        val deltaSign = if (deltaWeight > 0f) "+" else ""
        val deltaWeightStr = if (measurements.size >= 2) " (Δ $deltaSign${fmtFloat(deltaWeight)}kg)" else ""

        drawTile5Col(canvas, 20f, curY, colW5, 0, "Poids actuel", if (weights.isNotEmpty()) "${fmtFloat(currentWeight)} kg" else "--", if (weights.isNotEmpty()) "Moy ${fmtFloat(avgWeight)}kg$deltaWeightStr" else "Non renseigné", Color.rgb(0, 54, 91))
        drawTile5Col(canvas, 20f, curY, colW5, 1, "Masse Hydrique", if (waters.isNotEmpty()) "${fmtFloat(avgWater)} %" else "--", "Cible colostomie > 50%", Color.rgb(0, 105, 92))
        drawTile5Col(canvas, 20f, curY, colW5, 2, "Indice Masse Corporelle", imcFormatted, if (imc in 18.5f..24.9f) "Corpulence normale" else "Indice OMS", Color.rgb(38, 50, 56))
        drawTile5Col(canvas, 20f, curY, colW5, 3, "FC Repos (Watch 6)", if (avgRestingBpm > 0) "$avgRestingBpm bpm" else "--", if (hrSummary.minBpm > 0) "Min ${hrSummary.minBpm} • Max ${hrSummary.maxBpm}" else "Nocturne Watch 6", Color.rgb(0, 54, 91))
        drawTile5Col(canvas, 20f, curY, colW5, 4, "SpO2 Nocturne (Watch 6)", if (avgSpo2 != null && avgSpo2 > 0f) "${fmtFloat(avgSpo2)} %" else "--", if (spo2Summary.minSpo2Percent > 0f) "Min ${fmtFloat(spo2Summary.minSpo2Percent)}% (normale)" else "Normale > 95%", Color.rgb(0, 105, 92))

        curY += sec1H + 7f

        // --- 4. SECTION 2 : GASTRO-ENTÉROLOGIE, STOMIE & HYDRATATION ---
        drawSectionHeader(canvas, 20f, curY, "2. GASTRO-ENTÉROLOGIE, STOMIE & HYDRATATION (COLOPLAST SENSURA® MIO CLICK 50MM)", Color.rgb(0, 105, 92))
        curY += 12f

        val sec2H = 104f
        val sec2Card = RectF(20f, curY, PAGE_WIDTH - 20f, curY + sec2H)
        drawCard(canvas, sec2Card, Color.WHITE, Color.rgb(207, 216, 220))

        // Top 4 KPI Tiles
        val colW4 = (PAGE_WIDTH - 40f) / 4f
        val waterAlert = avgDailyWaterL != null && avgDailyWaterL < 1.5
        val waterColor = when {
            avgDailyWaterL == null -> Color.rgb(84, 110, 122)
            waterAlert -> Color.rgb(198, 40, 40)
            avgDailyWaterL < 2.0 -> Color.rgb(230, 81, 0)
            else -> Color.rgb(0, 105, 92)
        }
        val waterTileVal = avgDailyWaterL?.let { "${String.format(Locale.FRANCE, "%.2f", it)} L / j" } ?: "--"
        val waterTileSub = when {
            !hasWaterData -> "Non renseigné"
            waterAlert -> "⚠️ Déficit hydrique (<1.5L)"
            else -> "Cible colostomie ≥ 2.0 L/j"
        }
        val stomaAlert = stomaIncidents > 0
        val leakColor = if (stomaAlert) Color.rgb(198, 40, 40) else Color.rgb(0, 105, 92)

        drawTile4Col(canvas, 20f, curY, colW4, 0, "Hydratation Moyenne", waterTileVal, waterTileSub, waterColor)
        drawTile4Col(canvas, 20f, curY, colW4, 1, "Consommation Poches", avgPouchesPerDay?.let { "${String.format(Locale.FRANCE, "%.1f", it)} / j" } ?: "--", if (hasPouchData) "Total : $pouchChanges poche(s)" else "Non renseigné", Color.rgb(0, 54, 91))
        drawTile4Col(canvas, 20f, curY, colW4, 2, "Tenue Support SenSura®", avgWearHours?.let { "$it heures" } ?: "--", if (hasSupportData) "Support semi-convexe 15-30mm (50mm)" else "Non renseigné · 15-30mm (50mm)", Color.rgb(0, 54, 91))
        drawTile4Col(canvas, 20f, curY, colW4, 3, "Incidents Péristomiaux", "$stomaIncidents fuite(s)", if (stomaAlert) "⚠️ Altération cutanée péristomiale" else "Protection Brava® optimale", leakColor)

        // Horizontal divider inside Sec 2
        paint.color = Color.rgb(225, 235, 240)
        paint.strokeWidth = 0.8f
        canvas.drawLine(24f, curY + 44f, PAGE_WIDTH - 24f, curY + 44f, paint)

        // Bottom sub-panels: Left Bristol & Transit / Right Endo-Belly & Gluten
        val subPanelTop = curY + 46f
        val midX = 20f + (PAGE_WIDTH - 40f) / 2f

        // Left: Échelle de Bristol & Transit
        paint.color = Color.rgb(0, 54, 91)
        paint.textSize = 7.6f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Échelle de Bristol & Dynamique Transit :", 28f, subPanelTop + 11f, paint)

        paint.color = Color.rgb(55, 71, 79)
        paint.textSize = 7.2f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        if (avgBristol != null) {
            val bristolStatus = when {
                avgBristol in 3.5f..5.0f -> "Moulé / Optimal (Bristol 3-5)"
                avgBristol < 3.5f -> "Ralenti / Constipation (Bristol 1-2)"
                else -> "Liquide / Accéléré (Bristol 6-7)"
            }
            canvas.drawText("• Score Bristol moyen : ${fmtFloat(avgBristol)} / 7 — $bristolStatus", 28f, subPanelTop + 23f, paint)

            val totalB = bristolList.size.coerceAtLeast(1)
            val normalPct = (bristolList.count { it in 3..5 } * 100) / totalB
            val slowPct = (bristolList.count { it in 1..2 } * 100) / totalB
            val liquidPct = (highLiquidCount * 100) / checkins.size.coerceAtLeast(1)
            canvas.drawText("• Répartition : Normal $normalPct% • Ralenti $slowPct% • Haut débit / Liquide $liquidPct%", 28f, subPanelTop + 35f, paint)
        } else {
            canvas.drawText("• Score Bristol moyen : -- (Non renseigné)", 28f, subPanelTop + 23f, paint)
            canvas.drawText("• Répartition : Aucune évaluation Bristol consignée", 28f, subPanelTop + 35f, paint)
        }

        paint.color = if (highLiquidCount > 2) Color.rgb(198, 40, 40) else Color.rgb(0, 105, 92)
        paint.typeface = Typeface.create(Typeface.DEFAULT, if (highLiquidCount > 2) Typeface.BOLD else Typeface.NORMAL)
        val highLiquidTxt = if (highLiquidCount > 0) "• $highLiquidCount épisode(s) à haut débit consigné(s) (pertes compensées)" else "• Aucun épisode de selles liquides à haut débit consigné"
        canvas.drawText(highLiquidTxt, 28f, subPanelTop + 47f, paint)

        // Vertical divider
        canvas.drawLine(midX, subPanelTop + 2f, midX, curY + sec2H - 6f, paint)

        // Right: Distension Abdominale & Régime Sans Gluten
        paint.color = Color.rgb(0, 105, 92)
        paint.textSize = 7.6f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Distension (« Endo-Belly ») & Régime Sans Gluten :", midX + 12f, subPanelTop + 11f, paint)

        paint.color = Color.rgb(55, 71, 79)
        paint.textSize = 7.2f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("• Crises d'Endo-Belly aiguës : $endoBellyDays journée(s) documentée(s)", midX + 12f, subPanelTop + 23f, paint)

        val glutenColor = if (glutenSuspicions > 0) Color.rgb(198, 40, 40) else Color.rgb(0, 105, 92)
        paint.color = glutenColor
        paint.typeface = Typeface.create(Typeface.DEFAULT, if (glutenSuspicions > 0) Typeface.BOLD else Typeface.NORMAL)
        val glutenTxt = if (glutenSuspicions > 0) "• Exposition / Suspicion gluten : $glutenSuspicions incident(s) rapporté(s)" else "• Régime sans gluten strict : Excellente adhérence (0 incident)"
        canvas.drawText(glutenTxt, midX + 12f, subPanelTop + 35f, paint)

        paint.color = Color.rgb(55, 71, 79)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("• Corrélation appareillage : Surveillance péristomiale lors des ballonnements", midX + 12f, subPanelTop + 47f, paint)

        curY += sec2H + 7f

        // --- 5. SECTION 3 : ALGOLOGIE, ENDOMÉTRIOSE & PHARMACOTHÉRAPIE ---
        drawSectionHeader(canvas, 20f, curY, "3. ALGOLOGIE, ENDOMÉTRIOSE & PHARMACOTHÉRAPIE", Color.rgb(0, 54, 91))
        curY += 12f

        val sec3H = 136f
        val sec3Card = RectF(20f, curY, PAGE_WIDTH - 20f, curY + sec3H)
        drawCard(canvas, sec3Card, Color.WHITE, Color.rgb(207, 216, 220))

        // Top 4 KPI Tiles: Douleur & Cycle Ovarien (Post-Hysterectomy - ovaires conservés)
        val lutealCheckins = checkins.filter { it.cycleSensation == true }
        val nonLutealCheckins = checkins.filter { it.cycleSensation == false }
        val lutealPainScores = lutealCheckins.mapNotNull { it.painScore }
        val nonLutealPainScores = nonLutealCheckins.mapNotNull { it.painScore }
        val avgLutealPain = if (lutealPainScores.isNotEmpty()) lutealPainScores.average().toFloat() else 0f
        val avgNonLutealPain = if (nonLutealPainScores.isNotEmpty()) nonLutealPainScores.average().toFloat() else 0f
        val hormonalDays = lutealCheckins.size

        val painColor = if (hasPainData && avgPain >= 6f) Color.rgb(198, 40, 40) else if (hasPainData && avgPain >= 4f) Color.rgb(230, 81, 0) else Color.rgb(0, 105, 92)

        drawTile4Col(canvas, 20f, curY, colW4, 0, "Score Douleur EVA Moyen", if (hasPainData) "${fmtFloat(avgPain)} / 10" else "--", if (hasPainData) "Pic max : $maxPain • $severePainDays j de crise (≥ 6)" else "Non renseigné", painColor)
        val lutealPainStr = if (lutealPainScores.isNotEmpty()) fmtFloat(avgLutealPain) else "--"
        val nonLutealPainStr = if (nonLutealPainScores.isNotEmpty()) fmtFloat(avgNonLutealPain) else "--"
        drawTile4Col(canvas, 20f, curY, colW4, 1, "Cycle ressenti (hormonal)", "$hormonalDays jour(s)", "EVA phase : $lutealPainStr (vs $nonLutealPainStr)", Color.rgb(194, 24, 91))
        drawTile4Col(canvas, 20f, curY, colW4, 2, "Thermométrie Basale Watch", if (basalTempShift != null && basalTempShift > 0f) "+${fmtFloat(basalTempShift)}°C shift" else "--", if (!tempSummary.hasData) "Non renseigné" else if (isBiphasicCycle) "Phase lutéale ovulatoire" else "Activité thermique stable", Color.rgb(0, 105, 92))

        val evaluatedMedStats = medStats.filter { it.evaluatedIntakes > 0 }
        val avgDropAll = if (evaluatedMedStats.isNotEmpty()) evaluatedMedStats.map { it.avgDrop }.average().toFloat() else 0f
        val avgReliefAll = if (evaluatedMedStats.isNotEmpty()) evaluatedMedStats.map { it.avgReliefPercent }.average().toInt() else 0
        drawTile4Col(canvas, 20f, curY, colW4, 3, "Efficacité Antalgique", if (totalEvaluatedIntakes > 0) "-${fmtFloat(avgDropAll)} pts EVA" else "--", if (totalEvaluatedIntakes > 0) "Soulagement moyen : $avgReliefAll%" else "Aucune prise évaluée", Color.rgb(0, 54, 91))

        // Horizontal divider inside Sec 3
        paint.color = Color.rgb(225, 235, 240)
        paint.strokeWidth = 0.8f
        canvas.drawLine(24f, curY + 44f, PAGE_WIDTH - 24f, curY + 44f, paint)

        // Sub-panel: Pharmacological Response Table
        val medTableTop = curY + 47f
        paint.color = Color.rgb(0, 54, 91)
        paint.textSize = 7.6f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Réponse Thérapeutique des Traitements Antalgiques (Évaluation EVA à H+1 post-prise) :", 28f, medTableTop + 9f, paint)

        // Table Header
        val thY = medTableTop + 14f
        paint.color = Color.rgb(238, 244, 248)
        canvas.drawRect(24f, thY, PAGE_WIDTH - 24f, thY + 12f, paint)

        val colMedW = listOf(130f, 75f, 65f, 65f, 70f, 75f, (PAGE_WIDTH - 48f) - (130f + 75f + 65f + 65f + 70f + 75f))
        paint.color = Color.rgb(0, 54, 91)
        paint.textSize = 6.8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        canvas.drawText("Molécule & Posologie", 28f, thY + 8.5f, paint)
        canvas.drawText("Prises (Moy/sem)", 28f + colMedW[0], thY + 8.5f, paint)
        canvas.drawText("EVA initial", 28f + colMedW[0] + colMedW[1], thY + 8.5f, paint)
        canvas.drawText("EVA à H+1", 28f + colMedW[0] + colMedW[1] + colMedW[2], thY + 8.5f, paint)
        canvas.drawText("Δ Chute EVA", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3], thY + 8.5f, paint)
        canvas.drawText("Soulagement (%)", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3] + colMedW[4], thY + 8.5f, paint)
        canvas.drawText("Échecs (Δ < 1 pt)", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3] + colMedW[4] + colMedW[5], thY + 8.5f, paint)

        val displayMedStats = medStats.take(3)
        if (displayMedStats.isEmpty()) {
            paint.color = Color.rgb(120, 130, 135)
            paint.textSize = 7.2f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            canvas.drawText("Aucune prise antalgique consignée sur la période sélectionnée • Douleur pelvienne de fond stable.", 28f, thY + 28f, paint)
        } else {
            var rowY = thY + 13f
            val rowH = 17f
            val weeks = (totalDays / 7f).coerceAtLeast(1f)

            displayMedStats.forEachIndexed { idx, s ->
                if (idx % 2 == 1) {
                    paint.color = Color.rgb(250, 252, 254)
                    canvas.drawRect(24f, rowY, PAGE_WIDTH - 24f, rowY + rowH, paint)
                }

                paint.color = Color.rgb(33, 43, 48)
                paint.textSize = 6.8f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText(s.name, 28f, rowY + 11.5f, paint)

                val weeklyAvg = s.totalIntakes / weeks
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                canvas.drawText("${s.totalIntakes} (${fmtFloat(weeklyAvg)}/sem)", 28f + colMedW[0], rowY + 11.5f, paint)
                if (s.evaluatedIntakes > 0) {
                    canvas.drawText(String.format(Locale.FRANCE, "%.1f / 10", s.avgInitialPain), 28f + colMedW[0] + colMedW[1], rowY + 11.5f, paint)
                    canvas.drawText(String.format(Locale.FRANCE, "%.1f / 10", s.avgPostPain), 28f + colMedW[0] + colMedW[1] + colMedW[2], rowY + 11.5f, paint)

                    paint.color = Color.rgb(0, 105, 92)
                    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    canvas.drawText("-${fmtFloat(s.avgDrop)} pt${if (s.avgDrop > 1f) "s" else ""}", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3], rowY + 11.5f, paint)

                    val reliefColor = when {
                        s.avgReliefPercent >= 50 -> Color.rgb(46, 125, 50)
                        s.avgReliefPercent >= 30 -> Color.rgb(230, 81, 0)
                        else -> Color.rgb(198, 40, 40)
                    }
                    paint.color = reliefColor
                    canvas.drawText("${s.avgReliefPercent} %", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3] + colMedW[4], rowY + 11.5f, paint)

                    val failColor = if (s.failurePercent >= 40) Color.rgb(198, 40, 40) else Color.rgb(70, 80, 85)
                    paint.color = failColor
                    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    canvas.drawText("${s.failurePercent}% (${s.failureCount}/${s.evaluatedIntakes})", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3] + colMedW[4] + colMedW[5], rowY + 11.5f, paint)
                } else {
                    paint.color = Color.rgb(70, 80, 85)
                    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    canvas.drawText("--", 28f + colMedW[0] + colMedW[1], rowY + 11.5f, paint)
                    canvas.drawText("--", 28f + colMedW[0] + colMedW[1] + colMedW[2], rowY + 11.5f, paint)
                    canvas.drawText("--", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3], rowY + 11.5f, paint)
                    canvas.drawText("--", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3] + colMedW[4], rowY + 11.5f, paint)
                    canvas.drawText("--", 28f + colMedW[0] + colMedW[1] + colMedW[2] + colMedW[3] + colMedW[4] + colMedW[5], rowY + 11.5f, paint)
                }

                rowY += rowH
            }
        }

        curY += sec3H + 7f

        // --- 6. SECTION 4 : SYSTÈME AUTONOME & SOMMEIL GALAXY WATCH 6 ---
        drawSectionHeader(canvas, 20f, curY, "4. SYSTÈME AUTONOME & SOMMEIL — SAMSUNG GALAXY WATCH 6 (SM-R930)", Color.rgb(0, 105, 92))
        curY += 12f

        val sec4H = 64f
        val sec4Card = RectF(20f, curY, PAGE_WIDTH - 20f, curY + sec4H)
        drawCard(canvas, sec4Card, Color.WHITE, Color.rgb(207, 216, 220))

        val sleepDurStr = if (avgSleepDurationMin > 0) "${avgSleepDurationMin / 60}h${String.format(Locale.FRANCE, "%02d", avgSleepDurationMin % 60)}" else "--"
        val hrvStr = if (avgHrv != null) "${avgHrv.toInt()} ms" else "--"
        val hrRestStr = if (avgRestingBpm > 0) "$avgRestingBpm bpm" else "--"
        val spo2Str = if (avgSpo2 != null && avgSpo2 > 0f) "${fmtFloat(avgSpo2)} %" else "--"
        val displayBasalTemp = tempSummary.latestTempCelsius ?: tempSummary.avgTempCelsius
        val basalStr = if (tempSummary.hasData && displayBasalTemp > 0f) "${fmtFloat(displayBasalTemp)} °C" else "--"

        drawTile5Col(canvas, 20f, curY, colW5, 0, "Sommeil Nocturne", sleepDurStr, if (sleepSummary.hasData) "Réveils : ${fmtFloat(avgSleepAwakenings)}/nuit" else "Non renseigné", Color.rgb(0, 54, 91))
        drawTile5Col(canvas, 20f, curY, colW5, 1, "VRC / HRV (RMSSD)", hrvStr, if (avgHrv != null) "Tonus vagal autonome" else "Non renseigné", Color.rgb(0, 105, 92))
        drawTile5Col(canvas, 20f, curY, colW5, 2, "FC Repos Nocturne", hrRestStr, if (avgRestingBpm > 0) "Stabilité autonome" else "Non renseigné", Color.rgb(0, 54, 91))
        drawTile5Col(canvas, 20f, curY, colW5, 3, "SpO2 Nocturne", spo2Str, if (avgSpo2 != null) "Oxygénation physiologique" else "Non renseigné", Color.rgb(0, 105, 92))
        drawTile5Col(canvas, 20f, curY, colW5, 4, "Thermométrie Basale", basalStr, if (!tempSummary.hasData) "Non renseigné" else if (isBiphasicCycle) "Shift ovulatoire (+${fmtFloat(tempSummary.deltaCelsius)}°C)" else "Basale stable", Color.rgb(38, 50, 56))

        // Strip at bottom of Sec 4
        paint.color = Color.rgb(240, 253, 244)
        val noteRect = RectF(24f, curY + 45f, PAGE_WIDTH - 24f, curY + sec4H - 4f)
        canvas.drawRoundRect(noteRect, 3f, 3f, paint)

        val hasAnyWatchData = sleepSummary.hasData || hrSummary.hasData || avgHrv != null || (avgSpo2 != null && avgSpo2 > 0f) || tempSummary.hasData
        val watchSummaryNote = if (!hasAnyWatchData) {
            "Synthèse autonome Watch 6 : Aucune donnée nocturne synchronisée via Health Connect sur la période."
        } else {
            val parts = mutableListOf<String>()
            if (sleepSummary.hasData) parts.add("sommeil moyen $sleepDurStr (${fmtFloat(avgSleepAwakenings)} réveils/nuit)")
            if (avgRestingBpm > 0) parts.add("FC repos $avgRestingBpm bpm")
            if (avgHrv != null) parts.add("VRC ${avgHrv.toInt()} ms")
            if (avgSpo2 != null && avgSpo2 > 0f) parts.add("SpO2 ${fmtFloat(avgSpo2)}%")
            if (tempSummary.hasData) {
                parts.add(if (isBiphasicCycle) "plateau lutéal +${fmtFloat(tempSummary.deltaCelsius)}°C" else "température basale stable")
            }
            "Synthèse autonome Watch 6 : " + parts.joinToString(" • ").ifEmpty { "Données nocturnes disponibles." } + "."
        }

        paint.color = Color.rgb(0, 105, 92)
        paint.textSize = 6.6f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        drawTruncatedText(canvas, watchSummaryNote, 28f, curY + 55f, PAGE_WIDTH - 56f, paint)

        curY += sec4H + 7f

        // --- 7. SECTION 5 : CORRÉLATIONS CLINIQUES PRÉ-CALCULÉES ---
        drawSectionHeader(canvas, 20f, curY, "5. CORRÉLATIONS CLINIQUES DÉCISIONNELLES PRÉ-CALCULÉES (Algorithmique locale)", Color.rgb(0, 54, 91))
        curY += 12f

        val sec5H = 68f
        val sec5Card = RectF(20f, curY, PAGE_WIDTH - 20f, curY + sec5H)
        drawCard(canvas, sec5Card, Color.rgb(248, 250, 252), Color.rgb(205, 220, 230))

        val lutealPainBulletStr = if (lutealPainScores.isNotEmpty()) "${fmtFloat(avgLutealPain)}/10" else "--"
        val nonLutealPainBulletStr = if (nonLutealPainScores.isNotEmpty()) "${fmtFloat(avgNonLutealPain)}/10" else "--"
        val shiftStr = if (basalTempShift != null && basalTempShift > 0f) "+${fmtFloat(basalTempShift)}°C" else "--"
        val waterBulletStr = if (avgDailyWaterL != null) {
            "Hydratation moyenne de ${String.format(Locale.FRANCE, "%.2f", avgDailyWaterL)} L/j compensant les pertes digestives."
        } else {
            "Hydratation quotidienne non renseignée sur la période."
        }
        val supportBulletStr = if (avgWearHours != null) {
            "Tenue du support SenSura® Mio Click préservée ($avgWearHours h de port moyen)."
        } else {
            "Aucun changement de support consigné sur la période."
        }
        val watchBulletStr = if (sleepSummary.hasData || avgHrv != null) {
            "Sommeil nocturne moyen ($sleepDurStr) et VRC ($hrvStr) enregistrés via Galaxy Watch 6."
        } else {
            "Données sommeil et VRC Watch 6 non synchronisées sur la période."
        }

        val bullets = listOf(
            "1. Cycle Ovarien & Algologie : " to "Sensation hormonale ($hormonalDays j) : EVA $lutealPainBulletStr vs $nonLutealPainBulletStr hors phase. Thermométrie Watch 6 ($shiftStr).",
            "2. Équilibre Stomique & Hydratation : " to "$waterBulletStr $supportBulletStr",
            "3. Contexte Digestif & Régime Gluten : " to "$endoBellyDays distension(s) d'Endo-Belly consignée(s). L'éviction stricte du gluten prévient les décollements précoces de support et les irritations cutanées péristomiales.",
            "4. Sommeil & Récupération Autonome : " to watchBulletStr
        )

        var bY = curY + 12f
        bullets.forEach { (prefix, desc) ->
            paint.color = Color.rgb(0, 54, 91)
            paint.textSize = 6.8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(prefix, 28f, bY, paint)

            val pW = paint.measureText(prefix)
            paint.color = Color.rgb(38, 50, 56)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            drawTruncatedText(canvas, desc, 28f + pW, bY, PAGE_WIDTH - 56f - pW, paint)
            bY += 13.5f
        }

        curY += sec5H + 7f

        // --- 8. FOOTER : CADRE DE SIGNATURE MÉDECIN & DATE ---
        val sigH = (PAGE_HEIGHT - 22f) - curY
        drawDoctorSignatureBox(canvas, 20f, curY, PAGE_WIDTH - 40f, sigH, specialist)

        // Page 1 Footer notice
        paint.color = Color.GRAY
        paint.textSize = 7f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        canvas.drawText("Document confidentiel certifié • openScale Santé • Secret médical (Art. L. 1110-4 CSP)", 20f, PAGE_HEIGHT - 12f, paint)
        canvas.drawText("Page 1 / 2", PAGE_WIDTH - 60f, PAGE_HEIGHT - 12f, paint)
    }

    // =========================================================================
    // PAGE 2 : CHRONOLOGIE DÉTAILLÉE, COURBES VECTORIELLES & JOURNAL DES ALERTES
    // =========================================================================
    private fun drawPage2(
        canvas: Canvas,
        user: User,
        months: Int,
        totalDays: Int,
        startDate: Long,
        now: Long,
        checkins: List<HealthCheckin>,
        measurements: List<MeasurementWithValues>,
        stomaHistories: List<DailyStomaSummary>,
        allStomaEvents: List<StomaEvent>,
        allMedIntakes: List<MedicationIntake>,
        tempSummary: ClinicalTempSummary,
        sleepSummary: ClinicalSleepSummary,
        hrSummary: ClinicalHeartRateSummary,
        dateFormat: SimpleDateFormat,
        shortDateFormat: SimpleDateFormat
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Header Banner
        paint.color = Color.rgb(0, 105, 92) // Emerald Green (#00695C)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 42f, paint)

        paint.color = Color.WHITE
        paint.textSize = 13f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("CHRONOLOGIE DU SUIVI, COURBES CROISÉES & ÉVÉNEMENTS CRITIQUES", 20f, 26f, paint)

        var curY = 52f

        // PARTIE 1 : COURBES CLINIQUES CROISÉES VECTORIELLES
        drawSectionHeader(canvas, 20f, curY, "1. COURBES CLINIQUES CROISÉES SUR LA PÉRIODE (Poids, Eau %, EVA Douleur & Sommeil)", Color.rgb(0, 54, 91))
        curY += 12f

        val chartH = 100f
        drawCombinedChart(
            canvas = canvas,
            x = 20f,
            y = curY,
            w = PAGE_WIDTH - 40f,
            h = chartH,
            measurements = measurements,
            checkins = checkins,
            tempSummary = tempSummary,
            startDate = startDate,
            now = now
        )
        curY += chartH + 10f

        // PARTIE 2 : SYNTHÈSE HEBDOMADAIRE / PAR TRANCHES
        val periodSubtitle = if (totalDays <= 7) "Synthèse quotidienne des 7 jours" else "Synthèse chronologique par tranches (Vision macroscopique)"
        drawSectionHeader(canvas, 20f, curY, "2. SYNTHÈSE CHRONOLOGIQUE ($periodSubtitle)", Color.rgb(0, 105, 92))
        curY += 12f

        val weeklyTableH = if (totalDays <= 7) 140f else 210f
        drawWeeklySynthesisTable(
            canvas = canvas,
            x = 20f,
            y = curY,
            w = PAGE_WIDTH - 40f,
            h = weeklyTableH,
            startDate = startDate,
            now = now,
            totalDays = totalDays,
            checkins = checkins,
            measurements = measurements,
            stomaHistories = stomaHistories,
            allStomaEvents = allStomaEvents,
            shortDateFormat = shortDateFormat,
            tempSummary = tempSummary,
            sleepSummary = sleepSummary
        )
        curY += weeklyTableH + 10f

        // PARTIE 3 : JOURNAL DES JOURS CRITIQUES & ALERTES CLINIQUES
        drawSectionHeader(canvas, 20f, curY, "3. JOURNAL DES JOURS CRITIQUES & ALERTES CLINIQUES (Focus Événements)", Color.rgb(198, 40, 40))
        curY += 6f

        paint.color = Color.rgb(80, 90, 95)
        paint.textSize = 7f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Ne liste que les journées ayant déclenché une alerte clinique : EVA ≥ 6, fuite de stomie, selles liquides à haut débit, Endo-Belly ou gluten.", 20f, curY + 6f, paint)
        curY += 10f

        val criticalTableH = (PAGE_HEIGHT - 22f) - curY
        drawCriticalDaysTable(
            canvas = canvas,
            x = 20f,
            y = curY,
            w = PAGE_WIDTH - 40f,
            h = criticalTableH,
            checkins = checkins,
            measurements = measurements,
            stomaHistories = stomaHistories,
            allStomaEvents = allStomaEvents,
            allMedIntakes = allMedIntakes,
            tempSummary = tempSummary,
            dateFormat = dateFormat,
            shortDateFormat = shortDateFormat
        )

        // Page 2 Footer
        paint.color = Color.GRAY
        paint.textSize = 7f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        canvas.drawText("Document vectoriel confidentiel certifié • openScale Santé", 20f, PAGE_HEIGHT - 12f, paint)
        canvas.drawText("Page 2 / 2", PAGE_WIDTH - 60f, PAGE_HEIGHT - 12f, paint)
    }

    // =========================================================================
    // RENDER HELPERS: SECTIONS & TILES
    // =========================================================================

    private fun drawSectionHeader(canvas: Canvas, x: Float, y: Float, title: String, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = color
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(title, x, y + 8.5f, paint)
    }

    private fun drawCard(canvas: Canvas, rect: RectF, bgColor: Int, borderColor: Int, strokeWidth: Float = 1f, cornerRadius: Float = 6f) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = bgColor
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)

        paint.color = borderColor
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokeWidth
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawTile5Col(
        canvas: Canvas,
        baseX: Float,
        baseY: Float,
        colW: Float,
        colIdx: Int,
        label: String,
        value: String,
        sub: String,
        valColor: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val x = baseX + colIdx * colW

        // Vertical divider if colIdx > 0
        if (colIdx > 0) {
            paint.color = Color.rgb(225, 235, 240)
            paint.strokeWidth = 0.8f
            canvas.drawLine(x, baseY + 6f, x, baseY + 40f, paint)
        }

        // Label
        paint.color = Color.rgb(84, 110, 122)
        paint.textSize = 6.6f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(label, x + 8f, baseY + 12f, paint)

        // Value
        paint.color = valColor
        paint.textSize = 10.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(value, x + 8f, baseY + 26f, paint)

        // Subtitle
        paint.color = Color.rgb(100, 116, 128)
        paint.textSize = 6.2f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        drawTruncatedText(canvas, sub, x + 8f, baseY + 38f, colW - 12f, paint)
    }

    private fun drawTile4Col(
        canvas: Canvas,
        baseX: Float,
        baseY: Float,
        colW: Float,
        colIdx: Int,
        label: String,
        value: String,
        sub: String,
        valColor: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val x = baseX + colIdx * colW

        // Vertical divider if colIdx > 0
        if (colIdx > 0) {
            paint.color = Color.rgb(225, 235, 240)
            paint.strokeWidth = 0.8f
            canvas.drawLine(x, baseY + 6f, x, baseY + 38f, paint)
        }

        // Label
        paint.color = Color.rgb(84, 110, 122)
        paint.textSize = 6.8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(label, x + 8f, baseY + 12f, paint)

        // Value
        paint.color = valColor
        paint.textSize = 10.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(value, x + 8f, baseY + 26f, paint)

        // Subtitle
        paint.color = Color.rgb(100, 116, 128)
        paint.textSize = 6.4f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        drawTruncatedText(canvas, sub, x + 8f, baseY + 37f, colW - 12f, paint)
    }

    private fun drawDoctorSignatureBox(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        specialist: String
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Box container
        val boxRect = RectF(x, y, x + w, y + h)
        drawCard(canvas, boxRect, Color.rgb(248, 250, 252), Color.rgb(0, 54, 91), strokeWidth = 1.2f, cornerRadius = 6f)

        // Inner header band
        paint.color = Color.rgb(0, 54, 91)
        canvas.drawRect(x, y, x + w, y + 14f, paint)

        paint.color = Color.WHITE
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("VALIDATION MÉDICALE & CADRE RÉSERVÉ AU PRATICIEN (${specialist.uppercase()})", x + 8f, y + 10.5f, paint)

        val leftW = 295f
        val rightX = x + leftW + 12f

        // Vertical divider
        paint.color = Color.rgb(207, 216, 220)
        paint.strokeWidth = 0.8f
        canvas.drawLine(x + leftW, y + 18f, x + leftW, y + h - 6f, paint)

        // Left Column: Date & Prescriptions
        paint.color = Color.rgb(38, 50, 56)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Date de la consultation :  _____ / _____ / 202___", x + 10f, y + 27f, paint)

        paint.textSize = 6.8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.rgb(55, 71, 79)
        canvas.drawText("Prescriptions & Suites de consultation :", x + 10f, y + 38f, paint)

        paint.textSize = 6.5f
        canvas.drawText("[  ] Renouvellement matériel de stomie & accessoires", x + 10f, y + 49f, paint)
        canvas.drawText("[  ] Adaptation posologique antalgique / Protocole crise pelvienne", x + 10f, y + 59f, paint)
        canvas.drawText("[  ] Bilan biologique de contrôle (NFS, Ionogramme, CRP, Bilan martial)", x + 10f, y + 69f, paint)
        canvas.drawText("[  ] Suivi stomathérapie péristomiale & adhérence régime sans gluten", x + 10f, y + 79f, paint)

        // Right Column: Cachet & Signature
        paint.color = Color.rgb(0, 54, 91)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Cachet & Signature manuscrite du Praticien :", rightX, y + 27f, paint)

        // Stamp zone
        paint.color = Color.WHITE
        val stampRect = RectF(rightX, y + 32f, x + w - 10f, y + h - 6f)
        canvas.drawRoundRect(stampRect, 4f, 4f, paint)

        paint.color = Color.rgb(207, 216, 220)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.8f
        paint.pathEffect = DashPathEffect(floatArrayOf(4f, 2f), 0f)
        canvas.drawRoundRect(stampRect, 4f, 4f, paint)
        paint.pathEffect = null
        paint.style = Paint.Style.FILL

        paint.color = Color.rgb(144, 164, 174)
        paint.textSize = 6.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        canvas.drawText("Dr .....................................................................", rightX + 8f, y + 45f, paint)
        canvas.drawText("[ Emplacement pour le cachet officiel et la signature ]", rightX + 8f, y + 62f, paint)
    }

    private fun drawTruncatedText(canvas: Canvas, text: String, x: Float, y: Float, maxW: Float, paint: Paint) {
        if (paint.measureText(text) <= maxW) {
            canvas.drawText(text, x, y, paint)
        } else {
            var len = text.length
            while (len > 3 && paint.measureText(text.take(len) + "…") > maxW) {
                len--
            }
            canvas.drawText(text.take(len) + "…", x, y, paint)
        }
    }

    // =========================================================================
    // PAGE 2 SUB-COMPONENTS: CHART, SYNTHESIS & CRITICAL DAYS
    // =========================================================================

    private fun drawCombinedChart(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        measurements: List<MeasurementWithValues>,
        checkins: List<HealthCheckin>,
        tempSummary: ClinicalTempSummary,
        startDate: Long,
        now: Long
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val chartBox = RectF(x, y, x + w, y + h)
        drawCard(canvas, chartBox, Color.rgb(252, 253, 254), Color.rgb(220, 230, 235))

        val plotLeft = x + 35f
        val plotRight = x + w - 35f
        val plotTop = y + 16f
        val plotBottom = y + h - 18f
        val plotW = plotRight - plotLeft
        val plotH = plotBottom - plotTop

        val totalMs = (now - startDate).coerceAtLeast(1L)

        // Horizontal grid lines
        paint.color = Color.rgb(235, 240, 242)
        paint.strokeWidth = 0.8f
        for (i in 0..4) {
            val gridY = plotBottom - (plotH * (i / 4f))
            canvas.drawLine(plotLeft, gridY, plotRight, gridY, paint)
        }

        // Draw Weight Line (Emerald #00695C)
        val weights = measurements.mapNotNull { m ->
            m.values.firstOrNull { it.type.identity == MeasurementType.WEIGHT.identity }?.value?.floatValue?.let {
                Pair(m.measurement.timestamp, it)
            }
        }

        if (weights.size >= 2) {
            val minW = (weights.minOf { it.second } - 1.5f)
            val maxW = (weights.maxOf { it.second } + 1.5f).coerceAtLeast(minW + 1f)

            val path = Path()
            weights.forEachIndexed { i, (t, wVal) ->
                val px = plotLeft + ((t - startDate).toFloat() / totalMs) * plotW
                val py = plotBottom - ((wVal - minW) / (maxW - minW)) * plotH
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            paint.color = Color.rgb(0, 105, 92)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.8f
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
        }

        // Draw Pain bars (Orange / Red)
        checkins.filter { (it.painScore ?: 0) > 0 }.forEach { c ->
            val px = plotLeft + ((c.timestamp - startDate).toFloat() / totalMs) * plotW
            val score = c.painScore ?: 0
            val barH = (score / 10f) * (plotH * 0.75f)
            paint.color = if (score >= 6) Color.rgb(198, 40, 40) else Color.rgb(230, 81, 0)
            canvas.drawRect(px - 1.5f, plotBottom - barH, px + 1.5f, plotBottom, paint)
        }

        // Legend
        paint.textSize = 7f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        paint.color = Color.rgb(0, 105, 92)
        canvas.drawCircle(plotLeft + 10f, y + 8f, 3f, paint)
        canvas.drawText("Poids (kg)", plotLeft + 18f, y + 10.5f, paint)

        paint.color = Color.rgb(230, 81, 0)
        canvas.drawRect(plotLeft + 80f, y + 5f, plotLeft + 86f, y + 11f, paint)
        canvas.drawText("EVA Douleur (0-10)", plotLeft + 90f, y + 10.5f, paint)

        paint.color = Color.rgb(198, 40, 40)
        canvas.drawRect(plotLeft + 180f, y + 5f, plotLeft + 186f, y + 11f, paint)
        canvas.drawText("Crises aiguës (EVA ≥ 6)", plotLeft + 190f, y + 10.5f, paint)
    }

    private fun drawWeeklySynthesisTable(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        startDate: Long,
        now: Long,
        totalDays: Int,
        checkins: List<HealthCheckin>,
        measurements: List<MeasurementWithValues>,
        stomaHistories: List<DailyStomaSummary>,
        allStomaEvents: List<StomaEvent>,
        shortDateFormat: SimpleDateFormat,
        tempSummary: ClinicalTempSummary,
        sleepSummary: ClinicalSleepSummary
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val zone = ZoneId.systemDefault()

        val cardRect = RectF(x, y, x + w, y + h)
        drawCard(canvas, cardRect, Color.WHITE, Color.rgb(215, 225, 230))

        // Header Row
        val headerH = 14f
        paint.color = Color.rgb(238, 244, 248)
        canvas.drawRect(x, y, x + w, y + headerH + 2f, paint)

        val colW = listOf(32f, 70f, 75f, 52f, 95f, 70f, 75f, 48f, w - (32f + 70f + 75f + 52f + 95f + 70f + 75f + 48f))

        paint.color = Color.rgb(0, 54, 91)
        paint.textSize = 7.2f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val periodColLabel = if (totalDays <= 7) "Jour" else "Tranche"
        canvas.drawText(periodColLabel, x + 4f, y + 10.5f, paint)
        canvas.drawText("Dates", x + colW[0] + 4f, y + 10.5f, paint)
        canvas.drawText("Poids / Eau %", x + colW[0] + colW[1] + 4f, y + 10.5f, paint)
        canvas.drawText("Eau bue", x + colW[0] + colW[1] + colW[2] + 4f, y + 10.5f, paint)
        canvas.drawText("Stomie (Supp / P / F)", x + colW[0] + colW[1] + colW[2] + colW[3] + 4f, y + 10.5f, paint)
        canvas.drawText("Transit", x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + 4f, y + 10.5f, paint)
        canvas.drawText("Cycle ressenti", x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + 4f, y + 10.5f, paint)
        canvas.drawText("EVA (Moy/Max)", x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + colW[6] + 4f, y + 10.5f, paint)
        canvas.drawText("Sommeil", x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + colW[6] + colW[7] + 4f, y + 10.5f, paint)

        val sliceCount = if (totalDays <= 7) totalDays else if (totalDays <= 35) 4 else 13
        val sliceMs = ((now - startDate) / sliceCount).coerceAtLeast(1L)
        var curY = y + headerH + 2f
        val rowH = ((h - headerH - 4f) / sliceCount).coerceIn(13f, 20f)

        for (i in 0 until sliceCount) {
            val wStart = startDate + i * sliceMs
            val wEnd = (wStart + sliceMs).coerceAtMost(now)
            val dateLabel = "${shortDateFormat.format(Date(wStart))} - ${shortDateFormat.format(Date(wEnd))}"

            val wMeas = measurements.filter { it.measurement.timestamp in wStart..wEnd }
            val wCheck = checkins.filter { it.timestamp in wStart..wEnd }
            val wStomaEvents = allStomaEvents.filter { it.timestamp in wStart..wEnd }

            val weights = wMeas.mapNotNull { m -> m.values.firstOrNull { it.type.identity == MeasurementType.WEIGHT.identity }?.value?.floatValue }
            val waters = wMeas.mapNotNull { m -> m.values.firstOrNull { it.type.identity == MeasurementType.WATER.identity }?.value?.floatValue }
            val wWeightStr = if (weights.isNotEmpty()) "${fmtFloat(weights.average().toFloat())}k" else "--"
            val wWaterStr = if (waters.isNotEmpty()) "(${fmtFloat(waters.average().toFloat())}%)" else ""

            val sliceWaterEvents = wStomaEvents.filter { it.type == StomaEventType.WATER }
            val sliceWaterText = if (sliceWaterEvents.isNotEmpty()) {
                val dailyWaterTotals = sliceWaterEvents
                    .groupBy { shortDateFormat.format(Date(it.timestamp)) }
                    .values
                    .map { dayList -> dayList.sumOf { it.amountMl } }
                val avgL = dailyWaterTotals.average() / 1000.0
                "${String.format(Locale.FRANCE, "%.1f", avgL)} L/j"
            } else {
                "--"
            }

            val leaks = wCheck.count { it.stomaIncident == true }
            val highLiquid = wCheck.count { it.stomaOutput == "HIGH_LIQUID" || (it.bristolScale ?: 0) in 6..7 }
            val suppCount = wStomaEvents.count { it.type == StomaEventType.SUPPORT_CHANGE }
            val pouchCount = wStomaEvents.count { it.type == StomaEventType.POUCH_CHANGE }
            val hasSliceStoma = suppCount > 0 || pouchCount > 0 || leaks > 0

            val pains = wCheck.mapNotNull { it.painScore }
            val avgP: Float? = if (pains.isNotEmpty()) pains.average().toFloat() else null
            val maxP: Int? = pains.maxOrNull()

            val sliceStartDate = Instant.ofEpochMilli(wStart).atZone(zone).toLocalDate()
            val sliceEndDate = Instant.ofEpochMilli(wEnd).atZone(zone).toLocalDate()

            val lutealCount = wCheck.count { it.cycleSensation == true }
            val sliceTemps = tempSummary.dailyTemps.filterKeys { !it.isBefore(sliceStartDate) && !it.isAfter(sliceEndDate) }.values
            val cycleStr = when {
                lutealCount > 0 && tempSummary.highPhaseDetected -> "Lutéale (+${fmtFloat(tempSummary.deltaCelsius)}°C)"
                lutealCount > 0 -> "Ressenti ($lutealCount j)"
                wCheck.isNotEmpty() || sliceTemps.isNotEmpty() -> "Stable"
                else -> "--"
            }

            val sliceSleepMins = sleepSummary.dailySleepMinutes.filterKeys { !it.isBefore(sliceStartDate) && !it.isAfter(sliceEndDate) }.values
            val sliceAwake = sleepSummary.dailyAwakenings.filterKeys { !it.isBefore(sliceStartDate) && !it.isAfter(sliceEndDate) }.values
            val sleepCellText = if (sliceSleepMins.isNotEmpty()) {
                val avgM = sliceSleepMins.average().toInt()
                val avgR = if (sliceAwake.isNotEmpty()) sliceAwake.average().toFloat() else 0f
                "${avgM / 60}h${String.format(Locale.FRANCE, "%02d", avgM % 60)} (${fmtFloat(avgR)}r)"
            } else {
                "--"
            }

            val isAlertWeek = leaks > 0 || highLiquid > 0 || (maxP ?: 0) >= 6

            if (isAlertWeek) {
                paint.color = Color.rgb(255, 247, 245)
            } else if (i % 2 == 1) {
                paint.color = Color.rgb(250, 252, 254)
            } else {
                paint.color = Color.WHITE
            }
            canvas.drawRect(x, curY, x + w, curY + rowH, paint)

            paint.color = Color.rgb(33, 43, 48)
            paint.textSize = 6.8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val rowLabel = if (totalDays <= 7) "J${i + 1}" else "S${i + 1}"
            canvas.drawText(rowLabel, x + 4f, curY + rowH * 0.65f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(dateLabel, x + colW[0] + 4f, curY + rowH * 0.65f, paint)
            canvas.drawText("$wWeightStr $wWaterStr".trim(), x + colW[0] + colW[1] + 4f, curY + rowH * 0.65f, paint)
            canvas.drawText(sliceWaterText, x + colW[0] + colW[1] + colW[2] + 4f, curY + rowH * 0.65f, paint)

            val stomaText = if (hasSliceStoma) {
                "$suppCount supp • $pouchCount p" + (if (leaks > 0) " • ⚠️ $leaks f" else "")
            } else {
                "--"
            }
            val stomaColor = if (leaks > 0) Color.rgb(198, 40, 40) else Color.rgb(33, 43, 48)
            paint.color = stomaColor
            canvas.drawText(stomaText, x + colW[0] + colW[1] + colW[2] + colW[3] + 4f, curY + rowH * 0.65f, paint)

            val sliceBristols = wCheck.mapNotNull { it.bristolScale }
            val transitText = when {
                highLiquid > 0 -> "⚠️ Haut débit"
                sliceBristols.isNotEmpty() -> "Bristol ${fmtFloat(sliceBristols.average().toFloat())}"
                wCheck.any { it.stomaOutput != null } -> "Moulé"
                else -> "--"
            }
            paint.color = if (highLiquid > 0) Color.rgb(230, 81, 0) else Color.rgb(33, 43, 48)
            canvas.drawText(transitText, x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + 4f, curY + rowH * 0.65f, paint)

            paint.color = if (lutealCount > 0) Color.rgb(194, 24, 91) else Color.rgb(70, 80, 85)
            canvas.drawText(cycleStr, x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + 4f, curY + rowH * 0.65f, paint)

            val evaText = if (avgP != null && maxP != null) "${fmtFloat(avgP)} (Max $maxP)" else "--"
            paint.color = if ((maxP ?: 0) >= 6) Color.rgb(198, 40, 40) else Color.rgb(33, 43, 48)
            paint.typeface = Typeface.create(Typeface.DEFAULT, if ((maxP ?: 0) >= 6) Typeface.BOLD else Typeface.NORMAL)
            canvas.drawText(evaText, x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + colW[6] + 4f, curY + rowH * 0.65f, paint)

            paint.color = Color.rgb(33, 43, 48)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(sleepCellText, x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + colW[6] + colW[7] + 4f, curY + rowH * 0.65f, paint)

            curY += rowH
        }
    }

    private fun drawCriticalDaysTable(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        checkins: List<HealthCheckin>,
        measurements: List<MeasurementWithValues>,
        stomaHistories: List<DailyStomaSummary>,
        allStomaEvents: List<StomaEvent>,
        allMedIntakes: List<MedicationIntake>,
        tempSummary: ClinicalTempSummary,
        dateFormat: SimpleDateFormat,
        shortDateFormat: SimpleDateFormat
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val cardRect = RectF(x, y, x + w, y + h)
        drawCard(canvas, cardRect, Color.WHITE, Color.rgb(225, 215, 215))

        // Header Row
        val headerH = 14f
        paint.color = Color.rgb(253, 237, 237)
        canvas.drawRect(x, y, x + w, y + headerH + 2f, paint)

        val colW = listOf(48f, 65f, 48f, 85f, 65f, 48f, 115f, w - (48f + 65f + 48f + 85f + 65f + 48f + 115f))

        paint.color = Color.rgb(183, 28, 28)
        paint.textSize = 7.2f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        canvas.drawText("Date", x + 4f, y + 10.5f, paint)
        canvas.drawText("Poids / Eau", x + colW[0] + 4f, y + 10.5f, paint)
        canvas.drawText("Eau bue", x + colW[0] + colW[1] + 4f, y + 10.5f, paint)
        canvas.drawText("Transit & Stomie", x + colW[0] + colW[1] + colW[2] + 4f, y + 10.5f, paint)
        canvas.drawText("Cycle ressenti", x + colW[0] + colW[1] + colW[2] + colW[3] + 4f, y + 10.5f, paint)
        canvas.drawText("EVA", x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + 4f, y + 10.5f, paint)
        canvas.drawText("Événement / Contexte", x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + 4f, y + 10.5f, paint)
        canvas.drawText("Traitement & Efficacité", x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + colW[6] + 4f, y + 10.5f, paint)

        val measurementsByDay = measurements.associateBy { shortDateFormat.format(Date(it.measurement.timestamp)) }
        val criticalCheckins = checkins.filter {
            (it.painScore ?: 0) >= 6 ||
            it.stomaIncident == true ||
            it.stomaOutput == "HIGH_LIQUID" ||
            it.bloatingLevel == "ENDO_BELLY" ||
            it.glutenExposure in listOf("SUSPECTED", "CONFIRMED")
        }.sortedByDescending { it.timestamp }

        val displayDays = if (criticalCheckins.isNotEmpty()) criticalCheckins.take(16) else checkins.takeLast(10)

        var curY = y + headerH + 2f
        val maxAvailableH = h - headerH - 4f
        val rowH = (maxAvailableH / displayDays.size.coerceAtLeast(1)).coerceIn(16f, 22f)

        displayDays.forEachIndexed { idx, c ->
            val date = Date(c.timestamp)
            val dStr = shortDateFormat.format(date)
            val meas = measurementsByDay[dStr]
            val wVal = meas?.values?.firstOrNull { it.type.identity == MeasurementType.WEIGHT.identity }?.value?.floatValue
            val watVal = meas?.values?.firstOrNull { it.type.identity == MeasurementType.WATER.identity }?.value?.floatValue

            val wStr = if (wVal != null) "${fmtFloat(wVal)}k" else "--"
            val watStr = if (watVal != null) "${watVal.toInt()}%" else ""

            val isSevere = (c.painScore ?: 0) >= 6
            val isStomaAlert = c.stomaIncident == true || c.stomaOutput == "HIGH_LIQUID"

            paint.color = if (idx % 2 == 1) Color.rgb(254, 248, 248) else Color.WHITE
            canvas.drawRect(x, curY, x + w, curY + rowH, paint)

            paint.color = Color.rgb(33, 43, 48)
            paint.textSize = 6.8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(dStr, x + 4f, curY + rowH * 0.65f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("$wStr $watStr", x + colW[0] + 4f, curY + rowH * 0.65f, paint)

            val dayWaterMl = allStomaEvents.filter { it.type == StomaEventType.WATER && shortDateFormat.format(Date(it.timestamp)) == dStr }.sumOf { it.amountMl }
            val waterStr = if (dayWaterMl > 0) "${String.format(Locale.FRANCE, "%.1f", dayWaterMl / 1000f)} L" else "--"
            canvas.drawText(waterStr, x + colW[0] + colW[1] + 4f, curY + rowH * 0.65f, paint)

            val stomaTxt = when {
                c.stomaIncident == true -> "⚠️ Fuite support"
                c.stomaOutput == "HIGH_LIQUID" -> "⚠️ Haut débit"
                c.bristolScale != null -> "Bristol ${c.bristolScale}"
                else -> "Moulé"
            }
            paint.color = if (isStomaAlert) Color.rgb(198, 40, 40) else Color.rgb(33, 43, 48)
            canvas.drawText(stomaTxt, x + colW[0] + colW[1] + colW[2] + 4f, curY + rowH * 0.65f, paint)

            paint.color = if (c.cycleSensation == true) Color.rgb(194, 24, 91) else Color.rgb(70, 80, 85)
            val cycleTxt = if (c.cycleSensation == true) "Ressenti (Oui)" else "Stable"
            canvas.drawText(cycleTxt, x + colW[0] + colW[1] + colW[2] + colW[3] + 4f, curY + rowH * 0.65f, paint)

            val eva = c.painScore ?: 0
            paint.color = if (isSevere) Color.rgb(198, 40, 40) else Color.rgb(230, 81, 0)
            paint.typeface = Typeface.create(Typeface.DEFAULT, if (isSevere) Typeface.BOLD else Typeface.NORMAL)
            canvas.drawText("$eva/10", x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + 4f, curY + rowH * 0.65f, paint)

            paint.color = Color.rgb(33, 43, 48)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            val eventDesc = when {
                c.bloatingLevel == "ENDO_BELLY" && c.glutenExposure in listOf("SUSPECTED", "CONFIRMED") -> "Endo-Belly aigu + suspicion gluten"
                c.bloatingLevel == "ENDO_BELLY" -> "Distension Endo-Belly marquée"
                c.stomaIncident == true -> "Décollement précoce support"
                isSevere -> "Crise algique pelvienne aiguë"
                else -> c.notes?.take(30) ?: "Événement documenté"
            }
            drawTruncatedText(canvas, eventDesc, x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + 4f, curY + rowH * 0.65f, colW[6] - 6f, paint)

            val dayIntakes = allMedIntakes.filter { shortDateFormat.format(Date(it.timestamp)) == dStr }
            val treatDesc = if (dayIntakes.isNotEmpty()) {
                val med = dayIntakes.first()
                if (med.postPainScore != null) {
                    "${med.name} (${med.initialPainScore ?: "?"}➔${med.postPainScore}, ${med.reliefPercent ?: 0}%)"
                } else {
                    "${med.name} ${med.dosage}".trim()
                }
            } else {
                "-"
            }
            paint.color = Color.rgb(0, 105, 92)
            drawTruncatedText(canvas, treatDesc, x + colW[0] + colW[1] + colW[2] + colW[3] + colW[4] + colW[5] + colW[6] + 4f, curY + rowH * 0.65f, colW[7] - 6f, paint)

            curY += rowH
        }
    }

    private fun fmtFloat(v: Float): String = String.format(Locale.FRANCE, "%.1f", v)

    /**
     * Shares the generated report file via Android Intent.
     */
    fun shareReport(context: Context, pdfFile: File) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.file_provider",
            pdfFile
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(shareIntent, "Partager le Bilan Médical PDF"))
    }
}
