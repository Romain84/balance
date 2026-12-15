/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.core.medication

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MedicationRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanupFiles()
    }

    @After
    fun tearDown() {
        cleanupFiles()
    }

    private fun cleanupFiles() {
        File(context.filesDir, "medications_intake.json").delete()
        File(context.filesDir, "medications_intake.json.tmp").delete()
    }

    @Test
    fun `logIntake computes reliefPercent and persists across repository instances`() {
        val repo = MedicationRepository(context)
        assertThat(repo.intakes.value).isEmpty()

        val evaluated = repo.logIntake(
            name = "Paracétamol",
            dosage = "1000 mg",
            category = "Antalgique",
            initialPainScore = 8,
            postPainScore = 2,
            notes = "Crise pelvienne"
        )
        assertThat(evaluated.reliefPercent).isEqualTo(75)
        assertThat(evaluated.evaluationTimestamp).isNotNull()

        val zeroPain = repo.logIntake(
            name = "Spasfon",
            dosage = "80 mg",
            initialPainScore = null,
            postPainScore = 0
        )
        assertThat(zeroPain.reliefPercent).isEqualTo(100)

        val worsenedPain = repo.logIntake(
            name = "Néfopam",
            initialPainScore = 4,
            postPainScore = 7
        )
        assertThat(worsenedPain.reliefPercent).isEqualTo(0)

        val reloaded = MedicationRepository(context)
        assertThat(reloaded.intakes.value).hasSize(3)
        val reloadedEval = reloaded.intakes.value.first { it.id == evaluated.id }
        assertThat(reloadedEval.name).isEqualTo("Paracétamol")
        assertThat(reloadedEval.reliefPercent).isEqualTo(75)
        assertThat(reloadedEval.notes).isEqualTo("Crise pelvienne")
    }

    @Test
    fun `evaluateIntake updates reliefPercent and notes then persists`() {
        val repo = MedicationRepository(context)
        val intake = repo.logIntake(
            name = "Tramadol",
            dosage = "50 mg",
            initialPainScore = 10,
            notes = "Note initiale"
        )
        assertThat(intake.postPainScore).isNull()
        assertThat(intake.reliefPercent).isNull()

        repo.evaluateIntake(id = intake.id, postPainScore = 3)
        val afterFirstEval = repo.intakes.value.first { it.id == intake.id }
        assertThat(afterFirstEval.postPainScore).isEqualTo(3)
        assertThat(afterFirstEval.reliefPercent).isEqualTo(70)
        assertThat(afterFirstEval.evaluationTimestamp).isNotNull()
        assertThat(afterFirstEval.notes).isEqualTo("Note initiale")

        repo.evaluateIntake(id = intake.id, postPainScore = 2, notes = "Soulagement net à H+1")
        val reloaded = MedicationRepository(context).intakes.value.first { it.id == intake.id }
        assertThat(reloaded.postPainScore).isEqualTo(2)
        assertThat(reloaded.reliefPercent).isEqualTo(80)
        assertThat(reloaded.notes).isEqualTo("Soulagement net à H+1")
    }

    @Test
    fun `deleteIntake removes entry from flow and disk`() {
        val repo = MedicationRepository(context)
        val first = repo.logIntake(name = "Paracétamol", initialPainScore = 6)
        val second = repo.logIntake(name = "Spasfon", initialPainScore = 5)
        assertThat(repo.intakes.value).hasSize(2)

        repo.deleteIntake(first.id)

        assertThat(repo.intakes.value.map { it.id }).containsExactly(second.id)
        val reloaded = MedicationRepository(context)
        assertThat(reloaded.intakes.value.map { it.id }).containsExactly(second.id)
    }

    @Test
    fun `getPendingEvaluations returns only recent unevaluated intakes with initial pain`() {
        val now = System.currentTimeMillis()
        val recentPending = MedicationIntake(
            id = "pending_recent",
            timestamp = now - 30 * 60 * 1000L,
            name = "Paracétamol",
            initialPainScore = 7,
            postPainScore = null
        )
        val alreadyEvaluated = MedicationIntake(
            id = "evaluated",
            timestamp = now - 20 * 60 * 1000L,
            name = "Spasfon",
            initialPainScore = 6,
            postPainScore = 2,
            reliefPercent = 66
        )
        val missingInitialPain = MedicationIntake(
            id = "no_initial",
            timestamp = now - 10 * 60 * 1000L,
            name = "Vitamine D",
            initialPainScore = null,
            postPainScore = null
        )
        val stalePending = MedicationIntake(
            id = "stale",
            timestamp = now - 7 * 3600 * 1000L,
            name = "Ibuprofène",
            initialPainScore = 8,
            postPainScore = null
        )

        val json = org.json.JSONArray().apply {
            listOf(recentPending, alreadyEvaluated, missingInitialPain, stalePending).forEach { item ->
                put(org.json.JSONObject().apply {
                    put("id", item.id)
                    put("timestamp", item.timestamp)
                    put("name", item.name)
                    put("dosage", item.dosage)
                    put("category", item.category)
                    if (item.initialPainScore != null) put("initialPainScore", item.initialPainScore)
                    if (item.postPainScore != null) put("postPainScore", item.postPainScore)
                    if (item.reliefPercent != null) put("reliefPercent", item.reliefPercent)
                })
            }
        }
        File(context.filesDir, "medications_intake.json").writeText(json.toString(), Charsets.UTF_8)

        val repo = MedicationRepository(context)
        val pending = repo.getPendingEvaluations()

        assertThat(pending.map { it.id }).containsExactly("pending_recent")
    }

    @Test
    fun `computeStats aggregates case-insensitively and respects sinceTimestamp`() {
        val now = System.currentTimeMillis()
        val dayMs = 24 * 3600 * 1000L
        val sampleList = listOf(
            MedicationIntake(
                id = "1",
                timestamp = now - 1 * dayMs,
                name = "Paracétamol",
                initialPainScore = 8,
                postPainScore = 2,
                reliefPercent = 75
            ),
            MedicationIntake(
                id = "2",
                timestamp = now - 2 * dayMs,
                name = " paracétamol ",
                initialPainScore = 6,
                postPainScore = 6,
                reliefPercent = 0 // Failure: drop < 1 and relief < 20
            ),
            MedicationIntake(
                id = "3",
                timestamp = now - 10 * dayMs,
                name = "Paracétamol",
                initialPainScore = 5,
                postPainScore = 1,
                reliefPercent = 80
            ),
            MedicationIntake(
                id = "4",
                timestamp = now - 1 * dayMs,
                name = "Spasfon",
                initialPainScore = 5,
                postPainScore = 2,
                reliefPercent = 60
            )
        )

        val repo = MedicationRepository(context)
        val allStats = repo.computeStats(sampleList)
        assertThat(allStats).hasSize(2)
        assertThat(allStats[0].totalIntakes).isEqualTo(3)
        assertThat(allStats[0].evaluatedIntakes).isEqualTo(3)
        assertThat(allStats[0].failureCount).isEqualTo(1)
        assertThat(allStats[0].failurePercent).isEqualTo(33)
        assertThat(allStats[0].avgReliefPercent).isEqualTo((75 + 0 + 80) / 3)
        assertThat(allStats[1].name).isEqualTo("Spasfon")
        assertThat(allStats[1].avgDrop).isWithin(0.01f).of(3.0f)

        val recentStats = repo.computeStats(sampleList, sinceTimestamp = now - 5 * dayMs)
        val recentPara = recentStats.first { it.name.trim().equals("paracétamol", ignoreCase = true) }
        assertThat(recentPara.totalIntakes).isEqualTo(2)
        assertThat(recentPara.failureCount).isEqualTo(1)
        assertThat(recentPara.failurePercent).isEqualTo(50)

        // Repository stateful overload delegates cleanly
        repo.logIntake(name = "Néfopam", initialPainScore = 9, postPainScore = 3)
        val repoStats = repo.computeStats(sinceTimestamp = now - 1000L)
        assertThat(repoStats).hasSize(1)
        assertThat(repoStats.single().name).isEqualTo("Néfopam")
        assertThat(repoStats.single().avgReliefPercent).isEqualTo(66)
    }
}
