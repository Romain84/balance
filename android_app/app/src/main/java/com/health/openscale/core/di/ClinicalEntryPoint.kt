/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.core.di

import android.content.Context
import com.health.openscale.core.data.StomaOrderHistoryRepository
import com.health.openscale.core.data.StomaProductRepository
import com.health.openscale.core.healthconnect.ClinicalHealthConnectReader
import com.health.openscale.core.medication.MedicationRepository
import com.health.openscale.core.stoma.StomaTrackingRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ClinicalEntryPoint {
    fun stomaTrackingRepository(): StomaTrackingRepository
    fun medicationRepository(): MedicationRepository
    fun stomaProductRepository(): StomaProductRepository
    fun stomaOrderHistoryRepository(): StomaOrderHistoryRepository
    fun clinicalHealthConnectReader(): ClinicalHealthConnectReader
}

fun Context.clinicalEntryPoint(): ClinicalEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, ClinicalEntryPoint::class.java)
