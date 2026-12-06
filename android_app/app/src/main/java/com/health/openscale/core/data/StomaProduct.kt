/*
 * openScale
 * Copyright (C) 2026 openScale contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.health.openscale.core.data

import java.io.File
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.UUID

data class StomaProduct(
    val id: String = UUID.randomUUID().toString(),
    val ref: String,
    val name: String,
    val detail: String,
    val gtin: String,
    val category: String,
    val defaultQty: Int = 1,
    val monthlyPresetQty: Int = 0,
    val weeklyPresetQty: Int = 0
)

object StomaCatalog {
    const val CATALOG_VERSION = "2024.05-mioclick50-brava"

    private val MOJIBAKE_MARKERS = listOf("Ã", "Â", "â€")
    private val WINDOWS_1252: Charset = Charset.forName("windows-1252")

    /**
     * IDs from the legacy v1 60mm sample catalog replaced by Mio Click 50mm + full Brava catalog.
     */
    val LEGACY_V1_60MM_IDS = setOf(
        "coloplast_114229",
        "coloplast_197329",
        "coloplast_165690"
    )

    val DEFAULT_PRODUCTS = listOf(
        // =========================================================================
        // 1. MIO CLICK 50mm - POCHES FERMÉES (Boîte de 30) - PDF Page 5
        // =========================================================================
        StomaProduct(
            id = "coloplast_114129",
            category = "Mio Click 50mm - Poches fermées",
            name = "Poche fermée grise Midi",
            detail = "Anneau 50mm / Midi 430ml · Boîte de 30",
            ref = "114129",
            gtin = "5701780170062",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_114139",
            category = "Mio Click 50mm - Poches fermées",
            name = "Poche fermée grise Maxi",
            detail = "Anneau 50mm / Maxi 530ml · Boîte de 30",
            ref = "114139",
            gtin = "5701780170079",
            monthlyPresetQty = 2,
            weeklyPresetQty = 1
        ),
        StomaProduct(
            id = "coloplast_114149",
            category = "Mio Click 50mm - Poches fermées",
            name = "Poche fermée transparente Maxi",
            detail = "Anneau 50mm / Maxi 530ml · Boîte de 30",
            ref = "114149",
            gtin = "5701780170086",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),

        // =========================================================================
        // 2. MIO CLICK 50mm - SUPPORTS (Plats b/10, Semi-convexes & Profonds b/5) - PDF Page 5
        // =========================================================================
        StomaProduct(
            id = "coloplast_105120",
            category = "Mio Click 50mm - Supports",
            name = "Support plat (10-45mm)",
            detail = "Anneau 50mm · Découpe 10-45mm · Boîte de 10",
            ref = "105120",
            gtin = "5708932922784",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_105130",
            category = "Mio Click 50mm - Supports",
            name = "Support plat (30-45mm)",
            detail = "Anneau 50mm · Découpe 30-45mm · Boîte de 10",
            ref = "105130",
            gtin = "5708932922777",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_105150",
            category = "Mio Click 50mm - Supports",
            name = "Support plat (35-45mm)",
            detail = "Anneau 50mm · Découpe 35-45mm · Boîte de 10",
            ref = "105150",
            gtin = "5708932922760",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_165650",
            category = "Mio Click 50mm - Supports",
            name = "Support Semi-Convexe (15-30mm)",
            detail = "Anneau 50mm · Découpe 15-30mm · Boîte de 5",
            ref = "165650",
            gtin = "5708932612340",
            monthlyPresetQty = 2,
            weeklyPresetQty = 1
        ),
        StomaProduct(
            id = "coloplast_165660",
            category = "Mio Click 50mm - Supports",
            name = "Support Semi-Convexe (21-30mm)",
            detail = "Anneau 50mm · Découpe 21-30mm · Boîte de 5",
            ref = "165660",
            gtin = "5708932612364",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_165670",
            category = "Mio Click 50mm - Supports",
            name = "Support Semi-Convexe (25-30mm)",
            detail = "Anneau 50mm · Découpe 25-30mm · Boîte de 5",
            ref = "165670",
            gtin = "5708932612388",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_165680",
            category = "Mio Click 50mm - Supports",
            name = "Support Semi-Convexe (28-30mm)",
            detail = "Anneau 50mm · Découpe 28-30mm · Boîte de 5",
            ref = "165680",
            gtin = "5708932612401",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_165830",
            category = "Mio Click 50mm - Supports",
            name = "Support Convexe profond (15-30mm)",
            detail = "Anneau 50mm · Découpe 15-30mm · Boîte de 5",
            ref = "165830",
            gtin = "5708932612524",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_165840",
            category = "Mio Click 50mm - Supports",
            name = "Support Convexe profond (21-30mm)",
            detail = "Anneau 50mm · Découpe 21-30mm · Boîte de 5",
            ref = "165840",
            gtin = "5708932612548",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_165850",
            category = "Mio Click 50mm - Supports",
            name = "Support Convexe profond (25-30mm)",
            detail = "Anneau 50mm · Découpe 25-30mm · Boîte de 5",
            ref = "165850",
            gtin = "5708932612562",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "coloplast_165860",
            category = "Mio Click 50mm - Supports",
            name = "Support Convexe profond (28-30mm)",
            detail = "Anneau 50mm · Découpe 28-30mm · Boîte de 5",
            ref = "165860",
            gtin = "5708932612586",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),

        // =========================================================================
        // 3. BRAVA® SUPPORT PLUS - PDF Page 15
        // =========================================================================
        StomaProduct(
            id = "brava_120701",
            category = "Brava® Support Plus",
            name = "Demi-lune Standard",
            detail = "Renfort adhésif Standard (Boîte de 20)",
            ref = "120701",
            gtin = "5708932598583",
            monthlyPresetQty = 1,
            weeklyPresetQty = 1
        ),
        StomaProduct(
            id = "brava_120760",
            category = "Brava® Support Plus",
            name = "Demi-lune XL",
            detail = "Renfort adhésif XL (Boîte de 20)",
            ref = "120760",
            gtin = "5708932676144",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "brava_120720",
            category = "Brava® Support Plus",
            name = "Demi-lune Large",
            detail = "Renfort adhésif Large (Boîte de 20)",
            ref = "120720",
            gtin = "5708932609852",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "brava_120740",
            category = "Brava® Support Plus",
            name = "Demi-lune Droite",
            detail = "Renfort adhésif forme Droite (Boîte de 20)",
            ref = "120740",
            gtin = "5708932609876",
            monthlyPresetQty = 0,
            weeklyPresetQty = 0
        ),

        // =========================================================================
        // 4. BRAVA® - PRÉVENIR LES FUITES (Anneaux & Pâtes) - PDF Page 14
        // =========================================================================
        StomaProduct(
            id = "brava_120351",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur Brava® (2,5mm · 18/48)",
            detail = "Ép. 2,5mm / Ø Int. 18mm / Ø Ext. 48mm (Boîte de 10)",
            ref = "120351",
            gtin = "5701780173919"
        ),
        StomaProduct(
            id = "brava_120381",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur Brava® (2,5mm · 18/64)",
            detail = "Ép. 2,5mm / Ø Int. 18mm / Ø Ext. 64mm (Boîte de 10)",
            ref = "120381",
            gtin = "5701780173940"
        ),
        StomaProduct(
            id = "brava_120321",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur Brava® (2,5mm · 18/76)",
            detail = "Ép. 2,5mm / Ø Int. 18mm / Ø Ext. 76mm (Boîte de 10)",
            ref = "120321",
            gtin = "5708932726559"
        ),
        StomaProduct(
            id = "brava_120391",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur Brava® (2,5mm · 34/64)",
            detail = "Ép. 2,5mm / Ø Int. 34mm / Ø Ext. 64mm (Boîte de 10)",
            ref = "120391",
            gtin = "5701780173957"
        ),
        StomaProduct(
            id = "brava_120451",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur Brava® (4,2mm · 18/48)",
            detail = "Ép. 4,2mm / Ø Int. 18mm / Ø Ext. 48mm (Boîte de 10)",
            ref = "120451",
            gtin = "5708932725255"
        ),
        StomaProduct(
            id = "brava_120481",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur Brava® (4,2mm · 18/64)",
            detail = "Ép. 4,2mm / Ø Int. 18mm / Ø Ext. 64mm (Boîte de 10)",
            ref = "120481",
            gtin = "5708932725286"
        ),
        StomaProduct(
            id = "brava_120491",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur Brava® (4,2mm · 34/64)",
            detail = "Ép. 4,2mm / Ø Int. 34mm / Ø Ext. 64mm (Boîte de 10)",
            ref = "120491",
            gtin = "5708932725323"
        ),
        StomaProduct(
            id = "brava_120901",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur convexe (20/60mm)",
            detail = "Ép. 8mm / Ø Int. 20mm / Ø Ext. 60mm (Boîte de 10)",
            ref = "120901",
            gtin = "5708932740777"
        ),
        StomaProduct(
            id = "brava_120911",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur convexe (25/65mm)",
            detail = "Ép. 8mm / Ø Int. 25mm / Ø Ext. 65mm (Boîte de 10)",
            ref = "120911",
            gtin = "5708932740807"
        ),
        StomaProduct(
            id = "brava_120921",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur convexe (30/70mm)",
            detail = "Ép. 8mm / Ø Int. 30mm / Ø Ext. 70mm (Boîte de 10)",
            ref = "120921",
            gtin = "5708932740838"
        ),
        StomaProduct(
            id = "brava_120931",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur convexe (35/75mm)",
            detail = "Ép. 8mm / Ø Int. 35mm / Ø Ext. 75mm (Boîte de 10)",
            ref = "120931",
            gtin = "5708932740869"
        ),
        StomaProduct(
            id = "brava_120941",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur convexe (40/80mm)",
            detail = "Ép. 8mm / Ø Int. 40mm / Ø Ext. 80mm (Boîte de 10)",
            ref = "120941",
            gtin = "5708932740890"
        ),
        StomaProduct(
            id = "brava_120951",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau protecteur convexe (45/85mm)",
            detail = "Ép. 8mm / Ø Int. 45mm / Ø Ext. 85mm (Boîte de 10)",
            ref = "120951",
            gtin = "5708932740920"
        ),
        StomaProduct(
            id = "brava_120307",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau modelable Brava® (2,0mm)",
            detail = "Ép. 2,0mm / Ø 18mm (Boîte de 10)",
            ref = "120307",
            gtin = "5701780173896"
        ),
        StomaProduct(
            id = "brava_120427",
            category = "Brava® - Prévenir les fuites",
            name = "Anneau modelable Brava® (4,2mm)",
            detail = "Ép. 4,2mm / Ø 18mm (Boîte de 10)",
            ref = "120427",
            gtin = "5701780173896"
        ),
        StomaProduct(
            id = "brava_120501",
            category = "Brava® - Prévenir les fuites",
            name = "Pâte en tube Brava® (sans alcool)",
            detail = "Tube 60g (Une unité)",
            ref = "120501",
            gtin = "5708932740579",
            monthlyPresetQty = 1,
            weeklyPresetQty = 0
        ),
        StomaProduct(
            id = "brava_120510",
            category = "Brava® - Prévenir les fuites",
            name = "Pâte en tube Brava® 25g (sans alcool)",
            detail = "Tube 25g (Par 12)",
            ref = "120510",
            gtin = "5708932557535"
        ),
        StomaProduct(
            id = "brava_026555",
            category = "Brava® - Prévenir les fuites",
            name = "Pâte en barrette Brava®",
            detail = "Barrette 6g (Par 10)",
            ref = "026555",
            gtin = "5708932502702"
        ),
        StomaProduct(
            id = "coloplast_026501",
            category = "Brava® - Prévenir les fuites",
            name = "Coloplast® Pâte en tube",
            detail = "Tube de 60g (Délivrable à l'unité)",
            ref = "026501",
            gtin = "5708932453004"
        ),

        // =========================================================================
        // 5. BRAVA® - PROTÉGER LA PEAU - PDF Page 14
        // =========================================================================
        StomaProduct(
            id = "brava_019075",
            category = "Brava® - Protéger la peau",
            name = "Poudre Brava®",
            detail = "Flacon 25g",
            ref = "019075",
            gtin = "5708932721400"
        ),
        StomaProduct(
            id = "brava_120001",
            category = "Brava® - Protéger la peau",
            name = "Crème de protection cutanée Brava®",
            detail = "Tube 60ml (Une unité)",
            ref = "120001",
            gtin = "5708932740555"
        ),
        StomaProduct(
            id = "brava_032106",
            category = "Brava® - Protéger la peau",
            name = "Plaques protection cutanée Brava® (10×10)",
            detail = "10 × 10 cm (Boîte de 5)",
            ref = "032106",
            gtin = "5708932502764"
        ),
        StomaProduct(
            id = "brava_032155",
            category = "Brava® - Protéger la peau",
            name = "Plaques protection cutanée Brava® (15×15)",
            detail = "15 × 15 cm (Boîte de 5)",
            ref = "032155",
            gtin = "5708932502788"
        ),
        StomaProduct(
            id = "brava_120101",
            category = "Brava® - Protéger la peau",
            name = "Spray retrait d'adhésif Brava®",
            detail = "Spray 50ml (Une unité)",
            ref = "120101",
            gtin = "5708932740463",
            monthlyPresetQty = 1,
            weeklyPresetQty = 1
        ),
        StomaProduct(
            id = "brava_120115",
            category = "Brava® - Protéger la peau",
            name = "Lingettes retrait d'adhésif Brava®",
            detail = "Boîte de 30 lingettes",
            ref = "120115",
            gtin = "5708932503693"
        ),
        StomaProduct(
            id = "brava_120201",
            category = "Brava® - Protéger la peau",
            name = "Spray protection cutanée Brava®",
            detail = "Spray 50ml (Une unité)",
            ref = "120201",
            gtin = "5708932740494"
        ),
        StomaProduct(
            id = "brava_120215",
            category = "Brava® - Protéger la peau",
            name = "Lingettes protection cutanée Brava®",
            detail = "Boîte de 30 lingettes",
            ref = "120215",
            gtin = "5708932503716"
        ),

        // =========================================================================
        // 6. BRAVA® - FACILITER LE QUOTIDIEN - PDF Page 15
        // =========================================================================
        StomaProduct(
            id = "brava_120611",
            category = "Brava® - Faciliter le quotidien",
            name = "Flacon déo-lubrifiant Brava®",
            detail = "Flacon 240ml (Une unité)",
            ref = "120611",
            gtin = "5708932740524"
        ),
        StomaProduct(
            id = "brava_120600",
            category = "Brava® - Faciliter le quotidien",
            name = "Dosettes déo-lubrifiant Brava®",
            detail = "Dosettes 7,5ml (Boîte de 20)",
            ref = "120600",
            gtin = "5708932523462"
        ),
        StomaProduct(
            id = "brava_120801",
            category = "Brava® - Faciliter le quotidien",
            name = "Lingettes toilette intime Brava®",
            detail = "Paquet de 15 lingettes",
            ref = "120801",
            gtin = "5708932135146"
        ),
        StomaProduct(
            id = "coloplast_098060",
            category = "Brava® - Faciliter le quotidien",
            name = "Sachets service Coloplast®",
            detail = "Boîte de 90 sachets poubelle",
            ref = "098060",
            gtin = "5708932243322"
        ),
        StomaProduct(
            id = "brava_004230",
            category = "Brava® - Faciliter le quotidien",
            name = "Ceinture Mio Brava® Standard",
            detail = "Taille Standard 100cm (À l'unité)",
            ref = "004230",
            gtin = "5708932135252"
        ),
        StomaProduct(
            id = "brava_004240",
            category = "Brava® - Faciliter le quotidien",
            name = "Ceinture Mio Brava® XL",
            detail = "Taille XL 155cm (À l'unité)",
            ref = "004240",
            gtin = "5708932135245"
        ),
        StomaProduct(
            id = "brava_004215",
            category = "Brava® - Faciliter le quotidien",
            name = "Ceinture Brava®",
            detail = "Ceinture standard (À l'unité)",
            ref = "004215",
            gtin = "5701780181877"
        ),

        // =========================================================================
        // 7. AUTRES & COMPRESSES
        // =========================================================================
        StomaProduct(
            id = "coloplast_335380",
            category = "Autres & Compresses",
            name = "Comfeel",
            detail = "22,5 × 22,5 cm (Boîte de 10)",
            ref = "335380",
            gtin = "5708932844741"
        ),
        StomaProduct(
            id = "convatec_420062",
            category = "Autres & Compresses",
            name = "Duoderm",
            detail = "17,5 × 17,5 cm (Boîte de 10)",
            ref = "420062",
            gtin = "420062"
        ),
        StomaProduct(
            id = "hollister_7737",
            category = "Autres & Compresses",
            name = "ADAPT spray retrait d'adhésif",
            detail = "50ml",
            ref = "7737",
            gtin = "---"
        ),
        StomaProduct(
            id = "hollister_8815",
            category = "Autres & Compresses",
            name = "Anneau Hollister",
            detail = "48mm / 2.3mm",
            ref = "8815",
            gtin = "3401060164577"
        ),
        StomaProduct(
            id = "molnlycke_mesoft",
            category = "Autres & Compresses",
            name = "Compresses non stériles Mölnlycke",
            detail = "Mesoft 10×10",
            ref = "---",
            gtin = "7323190152223",
            monthlyPresetQty = 1,
            weeklyPresetQty = 1
        )
    )

    val PRODUCTS get() = DEFAULT_PRODUCTS

    /**
     * Returns the default monthly order preset mapping product IDs to recommended monthly box counts.
     */
    fun getDefaultMonthlyPreset(): Map<String, Int> =
        DEFAULT_PRODUCTS
            .filter { it.monthlyPresetQty > 0 }
            .associate { it.id to it.monthlyPresetQty }

    /**
     * Returns the default weekly order preset mapping product IDs to recommended weekly box counts.
     */
    fun getDefaultWeeklyPreset(): Map<String, Int> =
        DEFAULT_PRODUCTS
            .filter { it.weeklyPresetQty > 0 }
            .associate { it.id to it.weeklyPresetQty }

    /**
     * Repairs UTF-8 strings that were mis-decoded as Windows-1252 / Latin-1 (mojibake).
     */
    fun repairMojibake(input: String): String {
        if (input.isEmpty() || input.none { it.code > 127 }) return input
        var current = input
        repeat(2) {
            if (MOJIBAKE_MARKERS.none { current.contains(it) }) return current
            val decoded = decodeWindows1252AsUtf8(current) ?: return current
            if (decoded == current || decoded.length >= current.length) return current
            current = decoded
        }
        return current
    }

    internal fun normalizeProduct(product: StomaProduct): StomaProduct {
        val cleanName = when (val repaired = repairMojibake(product.name)) {
            "Poche fermée gris" -> if (product.id == "coloplast_114229") "Poche fermée grise" else repaired
            "Poche fermée noir" -> if (product.id == "coloplast_197329") "Poche fermée noire" else repaired
            else -> repaired
        }
        val cleanCategory = when (val repaired = repairMojibake(product.category)) {
            "Mio Click - Fermée 2 pieces" -> "Mio Click - Fermée 2 pièces"
            else -> repaired
        }
        val cleanDetail = when (val repaired = repairMojibake(product.detail)) {
            "22.5 X 22.5 cm (Boîte de 10)" -> if (product.id == "coloplast_335380") "22,5 × 22,5 cm (Boîte de 10)" else repaired
            else -> repaired
        }
        return product.copy(
            ref = repairMojibake(product.ref),
            name = cleanName,
            detail = cleanDetail,
            gtin = repairMojibake(product.gtin),
            category = cleanCategory
        )
    }

    private fun decodeWindows1252AsUtf8(text: String): String? {
        return try {
            val encoder = WINDOWS_1252.newEncoder()
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .onMalformedInput(CodingErrorAction.REPORT)
            val byteBuffer = encoder.encode(CharBuffer.wrap(text))
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(byteBuffer).toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }
}

internal fun writeTextAtomically(targetFile: File, tempFile: File, content: String) {
    tempFile.writeText(content, Charsets.UTF_8)
    if (!tempFile.renameTo(targetFile)) {
        tempFile.copyTo(targetFile, overwrite = true)
        tempFile.delete()
    }
}
