/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Immutable
data class ClinicalColors(
    val isDark: Boolean,
    val brandNavy: Color,
    val brandTeal: Color,
    val brandEmerald: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val softTealContainer: Color,
    val softBlueContainer: Color,
    val softWarmContainer: Color,
    val softNeutralContainer: Color,
    val optimalBg: Color,
    val optimalBorder: Color,
    val optimalFg: Color,
    val warningBg: Color,
    val warningBorder: Color,
    val warningFg: Color,
    val criticalBg: Color,
    val criticalBorder: Color,
    val criticalFg: Color,
    val hormonalBg: Color,
    val hormonalBorder: Color,
    val hormonalFg: Color,
    val primaryText: Color,
    val secondaryText: Color,
)

@Composable
fun clinicalColors(): ClinicalColors {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f

    return remember(isDark, colorScheme) {
        if (isDark) {
            ClinicalColors(
                isDark = true,
                brandNavy = Color(0xFF82CFFF),
                brandTeal = Color(0xFF4DD0E1),
                brandEmerald = Color(0xFF4DB6AC),
                cardSurface = colorScheme.surfaceContainerLow,
                cardBorder = colorScheme.outlineVariant,
                softTealContainer = Color(0xFF0F2D2B),
                softBlueContainer = Color(0xFF0F2938),
                softWarmContainer = Color(0xFF2E2112),
                softNeutralContainer = colorScheme.surfaceContainer,
                optimalBg = Color(0xFF132A18),
                optimalBorder = Color(0xFF2E7D32),
                optimalFg = Color(0xFF81C784),
                warningBg = Color(0xFF2E1E0F),
                warningBorder = Color(0xFFEF6C00),
                warningFg = Color(0xFFFFB74D),
                criticalBg = Color(0xFF331418),
                criticalBorder = Color(0xFFC62828),
                criticalFg = Color(0xFFEF9A9A),
                hormonalBg = Color(0xFF311422),
                hormonalBorder = Color(0xFFC2185B),
                hormonalFg = Color(0xFFF48FB1),
                primaryText = colorScheme.onSurface,
                secondaryText = colorScheme.onSurfaceVariant,
            )
        } else {
            ClinicalColors(
                isDark = false,
                brandNavy = Color(0xFF00365B),
                brandTeal = Color(0xFF009DA8),
                brandEmerald = Color(0xFF00695C),
                cardSurface = colorScheme.surfaceContainerLowest,
                cardBorder = colorScheme.outlineVariant,
                softTealContainer = Color(0xFFE0F2F1),
                softBlueContainer = Color(0xFFE1F5FE),
                softWarmContainer = Color(0xFFFFF3E0),
                softNeutralContainer = colorScheme.surfaceContainerLow,
                optimalBg = Color(0xFFE8F5E9),
                optimalBorder = Color(0xFFA5D6A7),
                optimalFg = Color(0xFF1B5E20),
                warningBg = Color(0xFFFFF3E0),
                warningBorder = Color(0xFFFFCC80),
                warningFg = Color(0xFFE65100),
                criticalBg = Color(0xFFFFEBEE),
                criticalBorder = Color(0xFFEF9A9A),
                criticalFg = Color(0xFFC62828),
                hormonalBg = Color(0xFFFCE4EC),
                hormonalBorder = Color(0xFFF48FB1),
                hormonalFg = Color(0xFFAD1457),
                primaryText = colorScheme.onSurface,
                secondaryText = colorScheme.onSurfaceVariant,
            )
        }
    }
}
