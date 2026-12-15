/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.ui.screen.stoma

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.health.openscale.core.stoma.StomaEventType
import com.health.openscale.ui.navigation.Routes
import com.health.openscale.ui.shared.ClinicalTrackingViewModel
import com.health.openscale.ui.shared.SharedViewModel
import com.health.openscale.ui.theme.clinicalColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StomaTabScreen(
    navController: NavController,
    sharedViewModel: SharedViewModel,
    clinicalTrackingViewModel: ClinicalTrackingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val colors = clinicalColors()

    val todaySummary by clinicalTrackingViewModel.todayStomaSummary.collectAsStateWithLifecycle()
    val allEvents by clinicalTrackingViewModel.stomaEvents.collectAsStateWithLifecycle()
    val orderHistory by clinicalTrackingViewModel.stomaOrderHistory.collectAsStateWithLifecycle()
    val lastOrder = orderHistory.firstOrNull()

    val stomaEvents = remember(allEvents) {
        allEvents.filter { it.type == StomaEventType.POUCH_CHANGE || it.type == StomaEventType.SUPPORT_CHANGE }
            .sortedByDescending { it.timestamp }
    }

    val timeFormat = remember { SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE) }
    val orderDateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                clinicalTrackingViewModel.reloadStomaOrders()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        sharedViewModel.setTopBarTitle("Stomie")
        sharedViewModel.setTopBarActions(emptyList())
        clinicalTrackingViewModel.reloadStomaOrders()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(2.dp)) }

        // 1. Commande de matériel Banner
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (colors.isDark) Color(0xFF0A263D) else Color(0xFF00365B)
                ),
                border = if (colors.isDark) BorderStroke(1.dp, colors.cardBorder) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ShoppingCart,
                                contentDescription = null,
                                tint = Color(0xFF4DD0E1),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Matériel de Stomie & Accessoires",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Catalogue personnalisé, estimation des besoins & bon pharmacie PDF",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB0BEC5)
                        )
                        if (lastOrder != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF004B7A)
                            ) {
                                Text(
                                    text = "Dernière commande : ${orderDateFormat.format(Date(lastOrder.timestamp))} • ${lastOrder.totalBoxes} boîte${if (lastOrder.totalBoxes > 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFF80DEEA),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { navController.navigate(Routes.STOMA_ORDER) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF009DA8),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gérer & Commander le matériel", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Statut actuel & Changements
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "ÉTAT DU DISPOSITIF AUJOURD'HUI",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.brandEmerald
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Days since support
                        val days = todaySummary.daysSinceLastSupportChange
                        val isOldSupport = days >= 3
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOldSupport) colors.warningBg else colors.optimalBg,
                            border = BorderStroke(
                                1.dp,
                                (if (isOldSupport) colors.warningBorder else colors.optimalBorder).copy(alpha = 0.55f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Support posé depuis",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                                Text(
                                    text = when {
                                        todaySummary.lastSupportChangeTimestamp == null -> "Non renseigné"
                                        days == 0 -> "Aujourd'hui"
                                        else -> "$days jour${if (days > 1) "s" else ""}"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isOldSupport) colors.warningFg else colors.optimalFg
                                )
                                if (isOldSupport) {
                                    Text(
                                        text = "⚠️ Renouvellement conseillé",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.warningFg,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Pouch changes today
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.softBlueContainer
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Poches changées / j",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                                Text(
                                    text = "${todaySummary.pouchChangeCount} aujourd'hui",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.brandNavy
                                )
                            }
                        }
                    }

                    // Boutons rapides d'enregistrement
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clinicalTrackingViewModel.logPouchChange {
                                    Toast.makeText(context, "Changement de poche enregistré ✓", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("🚽 Poche seule", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = {
                                clinicalTrackingViewModel.logSupportChange {
                                    Toast.makeText(context, "Changement complet enregistré ✓", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.brandEmerald,
                                contentColor = if (colors.isDark) Color(0xFF002924) else Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("🛡️ Complet", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 3. Historique complet des changements
        item {
            Text(
                text = "HISTORIQUE DES CHANGEMENTS (${stomaEvents.size})",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.brandNavy,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (stomaEvents.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Aucun changement consigné pour le moment.\nUtilisez les boutons ci-dessus ou le bouton (+) pour enregistrer vos soins.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    }
                }
            }
        } else {
            items(stomaEvents, key = { it.id }) { ev ->
                val isSupport = ev.type == StomaEventType.SUPPORT_CHANGE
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
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isSupport) colors.softBlueContainer else colors.softTealContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MedicalServices,
                                contentDescription = null,
                                tint = if (isSupport) colors.brandNavy else colors.brandEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSupport) "Changement complet (Support + Poche)" else "Changement de poche (Poche seule)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSupport) colors.brandNavy else colors.brandEmerald
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = timeFormat.format(Date(ev.timestamp)),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                            if (!ev.note.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = ev.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                clinicalTrackingViewModel.deleteStomaEvent(ev.id) { deleted ->
                                    if (deleted) {
                                        Toast.makeText(context, "Événement supprimé", Toast.LENGTH_SHORT).show()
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
}
