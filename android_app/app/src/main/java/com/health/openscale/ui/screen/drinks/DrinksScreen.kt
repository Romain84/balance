/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.ui.screen.drinks

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.health.openscale.core.stoma.ClinicalHydrationStatus
import com.health.openscale.core.stoma.StomaEventType
import com.health.openscale.ui.shared.ClinicalTrackingViewModel
import com.health.openscale.ui.shared.SharedViewModel
import com.health.openscale.ui.theme.clinicalColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrinksScreen(
    navController: NavController,
    sharedViewModel: SharedViewModel,
    clinicalTrackingViewModel: ClinicalTrackingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = clinicalColors()

    val todaySummary by clinicalTrackingViewModel.todayStomaSummary.collectAsStateWithLifecycle()
    val allEvents by clinicalTrackingViewModel.stomaEvents.collectAsStateWithLifecycle()
    val isLockscreenNotifEnabled by clinicalTrackingViewModel.isLockscreenNotifEnabled.collectAsStateWithLifecycle()
    val targetWaterMl by clinicalTrackingViewModel.targetWaterMl.collectAsStateWithLifecycle()

    var showCustomDialog by remember { mutableStateOf(false) }
    var customAmountText by remember { mutableStateOf("330") }

    var showGoalDialog by remember { mutableStateOf(false) }
    var customGoalText by remember(targetWaterMl) { mutableStateOf(targetWaterMl.toString()) }

    val waterEvents = remember(allEvents) {
        allEvents.filter { it.type == StomaEventType.WATER }
            .sortedByDescending { it.timestamp }
    }

    val timeFormat = remember { SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE) }

    val effectiveTargetMl = targetWaterMl.coerceAtLeast(1)
    val progressRatio = (todaySummary.totalWaterMl.toFloat() / effectiveTargetMl).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = tween(durationMillis = 450),
        label = "drinks_hydration_progress"
    )
    val percent = (progressRatio * 100).toInt()

    LaunchedEffect(Unit) {
        sharedViewModel.setTopBarTitle("Boissons")
        sharedViewModel.setTopBarActions(emptyList())
        clinicalTrackingViewModel.syncWaterWithHealthConnect()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(2.dp)) }

        // 1. Jauge quotidienne d'eau
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = null,
                                tint = colors.brandTeal,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Hydratation du Jour",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.brandNavy
                            )
                        }

                        val (badgeBg, badgeFg) = when {
                            percent >= 100 -> colors.optimalBg to colors.optimalFg
                            todaySummary.clinicalStatus == ClinicalHydrationStatus.CRITICAL -> colors.criticalBg to colors.criticalFg
                            else -> colors.softBlueContainer to colors.brandNavy
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = "$percent%",
                                color = badgeFg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    // Large figures
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${todaySummary.totalWaterMl}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.brandNavy
                        )
                        Text(
                            text = " / $effectiveTargetMl ml",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.secondaryText,
                            modifier = Modifier.padding(bottom = 3.dp, start = 4.dp)
                        )
                    }

                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = colors.brandTeal,
                        trackColor = colors.softTealContainer
                    )

                    // Sélecteur rapide d'objectif hydrique quotidien (1 tap)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Objectif quotidien :",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.secondaryText
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val presets = listOf(
                                2000 to "2,0 L",
                                2500 to "2,5 L",
                                3000 to "3,0 L"
                            )
                            presets.forEach { (ml, label) ->
                                FilterChip(
                                    selected = effectiveTargetMl == ml,
                                    onClick = {
                                        clinicalTrackingViewModel.setTargetWaterMl(ml)
                                        Toast.makeText(context, "Objectif hydrique : $label", Toast.LENGTH_SHORT).show()
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            fontWeight = if (effectiveTargetMl == ml) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                )
                            }
                            val isCustomTarget = presets.none { it.first == effectiveTargetMl }
                            FilterChip(
                                selected = isCustomTarget,
                                onClick = {
                                    customGoalText = effectiveTargetMl.toString()
                                    showGoalDialog = true
                                },
                                label = {
                                    Text(
                                        text = if (isCustomTarget) "${String.format(Locale.FRANCE, "%.2f", effectiveTargetMl / 1000.0)} L" else "Perso…",
                                        fontWeight = if (isCustomTarget) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            )
                        }
                    }

                    // Health Connect Watch Sync Banner
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.softTealContainer,
                        border = BorderStroke(1.dp, colors.brandTeal.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Watch,
                                    contentDescription = null,
                                    tint = colors.brandTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Synchro Montre (Galaxy Watch 6)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.brandEmerald
                                )
                            }

                            TextButton(
                                onClick = {
                                    clinicalTrackingViewModel.syncWaterWithHealthConnect { imported ->
                                        val msg = if (imported > 0) {
                                            "$imported boisson(s) synchronisée(s) avec la montre ⌚"
                                        } else {
                                            "Hydratation à jour avec Connexion Santé ✓"
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(13.dp), tint = colors.brandTeal)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Synchroniser", fontSize = 11.sp, color = colors.brandTeal, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Clinical Advice
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.softNeutralContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = todaySummary.clinicalAdvice,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primaryText,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    // Boutons rapides d'ajout d'eau
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                clinicalTrackingViewModel.addWater(250) {
                                    Toast.makeText(context, "+ 250 ml d'eau enregistré 💧", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (colors.isDark) colors.brandNavy else Color(0xFF0277BD),
                                contentColor = if (colors.isDark) Color(0xFF00263F) else Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+ 25 cl", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                clinicalTrackingViewModel.addWater(500) {
                                    Toast.makeText(context, "+ 500 ml d'eau enregistré 🥤", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.brandEmerald,
                                contentColor = if (colors.isDark) Color(0xFF002924) else Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+ 50 cl", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { showCustomDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Autre…", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 2. Écran de verrouillage Switch Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.softNeutralContainer),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = colors.brandNavy,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Écran de verrouillage",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.brandNavy
                            )
                            Text(
                                text = "Boutons +25cl / +50cl sans déverrouiller",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }

                    Switch(
                        checked = isLockscreenNotifEnabled,
                        onCheckedChange = { enabled ->
                            clinicalTrackingViewModel.setLockscreenNotificationEnabled(enabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = if (colors.isDark) Color(0xFF00292D) else Color.White,
                            checkedTrackColor = colors.brandTeal
                        )
                    )
                }
            }
        }

        // 3. Historique de toutes les boissons
        item {
            Text(
                text = "HISTORIQUE DES BOISSONS (${waterEvents.size})",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.brandNavy,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (waterEvents.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Aucune boisson enregistrée pour l'instant.\nUtilisez les boutons +25 cl ou +50 cl pour suivre votre hydratation.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    }
                }
            }
        } else {
            items(waterEvents, key = { it.id }) { ev ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.softBlueContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = null,
                                tint = colors.brandTeal,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "+ ${ev.amountMl} ml (${if (ev.amountMl >= 1000) String.format(Locale.FRANCE, "%.1f L", ev.amountMl / 1000f) else "${ev.amountMl / 10} cl"})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.brandNavy
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = timeFormat.format(Date(ev.timestamp)),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }

                        IconButton(
                            onClick = {
                                clinicalTrackingViewModel.deleteStomaEvent(ev.id) { deleted ->
                                    if (deleted) {
                                        Toast.makeText(context, "Boisson supprimée", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Supprimer",
                                tint = colors.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(70.dp)) }
    }

    // Dialog Custom Volume
    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Ajouter une boisson", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Indiquez le volume en millilitres (ml) :", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = customAmountText,
                        onValueChange = { customAmountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Volume (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = customAmountText.toIntOrNull() ?: 0
                        if (amount > 0) {
                            clinicalTrackingViewModel.addWater(amount) {
                                Toast.makeText(context, "+ $amount ml d'eau enregistré 💧", Toast.LENGTH_SHORT).show()
                            }
                        }
                        showCustomDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (colors.isDark) colors.brandNavy else Color(0xFF00365B),
                        contentColor = if (colors.isDark) Color(0xFF00263F) else Color.White
                    )
                ) {
                    Text("Ajouter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Annuler") }
            }
        )
    }

    // Dialog Custom Goal
    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text("Objectif hydrique quotidien", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Indiquez votre objectif journalier en millilitres (recommandé : 2000 à 3000 ml) :",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = customGoalText,
                        onValueChange = { customGoalText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Objectif (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val goalMl = customGoalText.toIntOrNull() ?: 0
                        if (goalMl in 500..6000) {
                            clinicalTrackingViewModel.setTargetWaterMl(goalMl)
                            Toast.makeText(
                                context,
                                "Objectif hydrique : ${String.format(Locale.FRANCE, "%.2f L", goalMl / 1000.0)}",
                                Toast.LENGTH_SHORT
                            ).show()
                            showGoalDialog = false
                        } else {
                            Toast.makeText(context, "Valeur attendue entre 500 et 6000 ml", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (colors.isDark) colors.brandNavy else Color(0xFF00365B),
                        contentColor = if (colors.isDark) Color(0xFF00263F) else Color.White
                    )
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Annuler") }
            }
        )
    }
}
