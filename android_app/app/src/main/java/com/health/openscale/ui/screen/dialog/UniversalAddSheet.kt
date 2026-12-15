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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.health.openscale.ui.theme.clinicalColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalAddSheet(
    hasTodayCheckin: Boolean = false,
    onDismiss: () -> Unit,
    onOpenHealthCheckin: () -> Unit = {},
    onLogPouchChange: () -> Unit,
    onLogSupportChange: () -> Unit,
    onAddWater250: () -> Unit,
    onAddWater500: () -> Unit,
    onOpenMedicationDialog: () -> Unit,
    onNewMeasurement: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = clinicalColors()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Ajout Rapide",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.brandNavy
                    )
                    Text(
                        text = "Sélectionnez l'action à enregistrer",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fermer",
                        tint = colors.secondaryText
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 0. Check-in Santé du jour (Action clinique prioritaire)
            QuickActionItem(
                icon = if (hasTodayCheckin) Icons.Default.CheckCircle else Icons.Default.LocalHospital,
                iconTint = if (hasTodayCheckin) colors.optimalFg else colors.hormonalFg,
                iconBg = if (hasTodayCheckin) colors.optimalBg else colors.hormonalBg,
                containerColor = if (hasTodayCheckin) colors.optimalBg.copy(alpha = 0.45f) else colors.hormonalBg.copy(alpha = 0.45f),
                borderColor = if (hasTodayCheckin) colors.optimalBorder else colors.hormonalBorder,
                title = "Check-in Santé du jour",
                subtitle = if (hasTodayCheckin) {
                    "Déjà rempli aujourd'hui — appuyer pour modifier"
                } else {
                    "À remplir : douleur EVA, stomie, cycle hormonal & gluten"
                },
                statusBadge = if (hasTodayCheckin) "Fait ✓" else "À faire",
                statusBadgeBg = if (hasTodayCheckin) colors.optimalBg else colors.hormonalBg,
                statusBadgeFg = if (hasTodayCheckin) colors.optimalFg else colors.hormonalFg,
                onClick = {
                    onDismiss()
                    onOpenHealthCheckin()
                }
            )

            // 1. Changement de poche
            QuickActionItem(
                icon = Icons.Default.MedicalServices,
                iconTint = colors.brandEmerald,
                iconBg = colors.softTealContainer,
                containerColor = colors.cardSurface,
                borderColor = colors.cardBorder,
                title = "Changement de poche",
                subtitle = "Coloplast SenSura® Mio Click 50mm",
                onClick = {
                    onLogPouchChange()
                    onDismiss()
                }
            )

            // 2. Changement complet
            QuickActionItem(
                icon = Icons.Default.MedicalServices,
                iconTint = colors.brandNavy,
                iconBg = colors.softBlueContainer,
                containerColor = colors.cardSurface,
                borderColor = colors.cardBorder,
                title = "Changement complet du support",
                subtitle = "Support semi-convexe + anneau Brava + poche",
                onClick = {
                    onLogSupportChange()
                    onDismiss()
                }
            )

            // 3. Verre d'eau 25cl
            QuickActionItem(
                icon = Icons.Default.LocalDrink,
                iconTint = colors.brandTeal,
                iconBg = colors.softBlueContainer,
                containerColor = colors.cardSurface,
                borderColor = colors.cardBorder,
                title = "1 verre d'eau (25 cl)",
                subtitle = "+ 250 ml d'hydratation",
                onClick = {
                    onAddWater250()
                    onDismiss()
                }
            )

            // 4. Bouteille 50cl
            QuickActionItem(
                icon = Icons.Default.WaterDrop,
                iconTint = colors.brandNavy,
                iconBg = colors.softTealContainer,
                containerColor = colors.cardSurface,
                borderColor = colors.cardBorder,
                title = "1 bouteille 50 cl",
                subtitle = "+ 500 ml d'hydratation",
                onClick = {
                    onAddWater500()
                    onDismiss()
                }
            )

            // 5. Médicament
            QuickActionItem(
                icon = Icons.Default.Medication,
                iconTint = colors.optimalFg,
                iconBg = colors.optimalBg,
                containerColor = colors.cardSurface,
                borderColor = colors.cardBorder,
                title = "Prise de médicament",
                subtitle = "Lamaline, Spasfon, Acupan... avec suivi EVA",
                onClick = {
                    onDismiss()
                    onOpenMedicationDialog()
                }
            )

            // 6. Nouvelle pesée manuelle
            QuickActionItem(
                icon = Icons.Default.MonitorWeight,
                iconTint = colors.warningFg,
                iconBg = colors.softWarmContainer,
                containerColor = colors.cardSurface,
                borderColor = colors.cardBorder,
                title = "Nouvelle pesée manuelle",
                subtitle = "Poids, masse hydrique, impédancemétrie",
                onClick = {
                    onDismiss()
                    onNewMeasurement()
                }
            )
        }
    }
}

@Composable
private fun QuickActionItem(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    containerColor: Color,
    borderColor: Color,
    title: String,
    subtitle: String,
    statusBadge: String? = null,
    statusBadgeBg: Color = Color.Transparent,
    statusBadgeFg: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    val colors = clinicalColors()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (statusBadge != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = statusBadgeBg
                        ) {
                            Text(
                                text = statusBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusBadgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
        }
    }
}
