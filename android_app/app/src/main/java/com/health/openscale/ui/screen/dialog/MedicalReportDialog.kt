/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.ui.screen.dialog

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.health.openscale.core.data.HealthCheckin
import com.health.openscale.core.data.User
import com.health.openscale.core.di.clinicalEntryPoint
import com.health.openscale.core.model.MeasurementWithValues
import com.health.openscale.core.service.MedicalReportGenerator
import com.health.openscale.ui.theme.clinicalColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MedicalReportDialog(
    user: User,
    measurements: List<MeasurementWithValues>,
    checkins: List<HealthCheckin>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = clinicalColors()
    var selectedMonths by remember { mutableIntStateOf(3) }
    var selectedSpecialist by remember { mutableStateOf("Gastro-entérologue") }
    var motifText by remember { mutableStateOf("Bilan d'observance stomique, évaluation des douleurs en phase lutéale et tolérance digestive.") }
    var isGenerating by remember { mutableStateOf(false) }

    val specialists = remember {
        listOf(
            "Gastro-entérologue",
            "Gynécologue",
            "Algologue",
            "Stomathérapeute",
            "Chirurgien",
            "Médecin traitant"
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.softBlueContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = colors.brandNavy,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Bilan Médical PDF",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.primaryText
                    )
                    Text(
                        text = "Synthèse décisionnelle pluridisciplinaire",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Période clinique :",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText
                )

                Spacer(modifier = Modifier.height(8.dp))

                val periodOptions = remember {
                    listOf(
                        0 to "7 jours (Ajustement aigu)",
                        1 to "1 mois (30 jours)",
                        3 to "3 mois (Recommandé consultation)",
                        6 to "6 mois (Suivi semestriel)"
                    )
                }

                periodOptions.forEach { (months, label) ->
                    val isSelected = selectedMonths == months
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clickable(enabled = !isGenerating) { selectedMonths = months },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) colors.softBlueContainer else colors.softNeutralContainer,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) colors.brandNavy else colors.cardBorder.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) colors.brandNavy else colors.primaryText,
                                fontSize = 13.sp
                            )
                            if (isSelected) {
                                Text(
                                    text = "✓",
                                    color = colors.brandNavy,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Spécialiste consulté :",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText
                )

                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(specialists, key = { it }) { spec ->
                        FilterChip(
                            selected = selectedSpecialist == spec,
                            onClick = { selectedSpecialist = spec },
                            label = { Text(spec, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Motif & Questions du jour (imprimé en haut du rapport) :",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = motifText,
                    onValueChange = { motifText = it },
                    placeholder = { Text("Ex: Douleurs pelviennes en phase lutéale, tenue support stomie...", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    textStyle = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isGenerating = true
                    scope.launch(Dispatchers.IO) {
                        try {
                            val calendar = java.util.Calendar.getInstance()
                            val now = calendar.timeInMillis
                            if (selectedMonths == 0) {
                                calendar.add(java.util.Calendar.DAY_OF_YEAR, -7)
                            } else {
                                calendar.add(java.util.Calendar.MONTH, -selectedMonths)
                            }
                            val startDate = calendar.timeInMillis

                            val reader = context.clinicalEntryPoint().clinicalHealthConnectReader()
                            val sleepSummary = reader.readSleepSummary(startDate, now)
                            val tempSummary = reader.readBasalTempSummary(startDate, now)
                            val hrSummary = reader.readHeartRateSummary(startDate, now)
                            val stepsSummary = reader.readStepsSummary(startDate, now)
                            val hrvSummary = reader.readHrvSummary(startDate, now)
                            val spo2Summary = reader.readOxygenSaturationSummary(startDate, now)

                            val pdfFile = MedicalReportGenerator.generateReport(
                                context = context,
                                user = user,
                                months = selectedMonths,
                                measurements = measurements,
                                checkins = checkins,
                                sleepSummary = sleepSummary,
                                tempSummary = tempSummary,
                                hrSummary = hrSummary,
                                stepsSummary = stepsSummary,
                                hrvSummary = hrvSummary,
                                spo2Summary = spo2Summary,
                                specialist = selectedSpecialist,
                                consultationMotif = motifText.trim(),
                                periodDays = if (selectedMonths == 0) 7 else null
                            )
                            withContext(Dispatchers.Main) {
                                isGenerating = false
                                onDismiss()
                                MedicalReportGenerator.shareReport(context, pdfFile)
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                isGenerating = false
                                Toast.makeText(context, "Erreur génération PDF : ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                enabled = !isGenerating,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (colors.isDark) MaterialTheme.colorScheme.primary else colors.brandNavy,
                    contentColor = if (colors.isDark) MaterialTheme.colorScheme.onPrimary else Color.White
                )
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = if (colors.isDark) MaterialTheme.colorScheme.onPrimary else Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Génération vectorielle…")
                } else {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedMonths == 0) "Générer Bilan 7 Jours" else "Générer Bilan $selectedMonths Mois",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isGenerating
            ) {
                Text("Annuler")
            }
        }
    )
}