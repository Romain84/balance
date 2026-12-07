"""Default stoma supply catalog (Coloplast Mio Click 50mm + full Brava range + others)."""

from __future__ import annotations

DEFAULT_CATEGORIES: list[dict[str, str]] = [
    {
        "id": "Mio Click 50mm - Poches fermées",
        "title": "Mio Click 50mm — Poches fermées",
        "subtitle": "Système 2 pièces couplage mécanique clic · Boîte de 30",
        "image": "/commande_stomie_static/assets/cat-pouch.jpg",
        "badge": "Anneau 50mm"
    },
    {
        "id": "Mio Click 50mm - Supports",
        "title": "Mio Click 50mm — Supports",
        "subtitle": "Supports plats (b/10), semi-convexes (b/5) et convexes profonds (b/5)",
        "image": "/commande_stomie_static/assets/cat-wafer.jpg",
        "badge": "Anneau 50mm"
    },
    {
        "id": "Brava® Support Plus",
        "title": "Brava® Support Plus",
        "subtitle": "Renforts adhésifs demi-lune · Boîte de 20",
        "image": "/commande_stomie_static/assets/cat-accessories.jpg",
        "badge": "Renforts"
    },
    {
        "id": "Brava® - Prévenir les fuites",
        "title": "Brava® — Prévenir les fuites",
        "subtitle": "Anneaux protecteurs, convexes, modelables et pâtes sans alcool",
        "image": "/commande_stomie_static/assets/cat-accessories.jpg",
        "badge": "Étanchéité"
    },
    {
        "id": "Brava® - Protéger la peau",
        "title": "Brava® — Protéger la peau",
        "subtitle": "Poudre, crème, plaques, sprays et lingettes retrait & protection",
        "image": "/commande_stomie_static/assets/cat-accessories.jpg",
        "badge": "Soin cutané"
    },
    {
        "id": "Brava® - Faciliter le quotidien",
        "title": "Brava® — Faciliter le quotidien",
        "subtitle": "Déo-lubrifiant, lingettes intimes, sachets service et ceintures",
        "image": "/commande_stomie_static/assets/cat-accessories.jpg",
        "badge": "Confort"
    },
    {
        "id": "Autres & Compresses",
        "title": "Autres & Compresses",
        "subtitle": "Comfeel, Duoderm, Hollister et compresses non stériles Mölnlycke",
        "image": "/commande_stomie_static/assets/cat-accessories.jpg",
        "badge": "Soins"
    }
]

DEFAULT_PRODUCTS: list[dict[str, str | int]] = [
    {
        "id": "coloplast_114129",
        "category": "Mio Click 50mm - Poches fermées",
        "name": "Poche fermée grise Midi",
        "detail": "Anneau 50mm / Midi 430ml · Boîte de 30",
        "ref": "114129",
        "gtin": "5701780170062",
        "sort_order": 1
    },
    {
        "id": "coloplast_114139",
        "category": "Mio Click 50mm - Poches fermées",
        "name": "Poche fermée grise Maxi",
        "detail": "Anneau 50mm / Maxi 530ml · Boîte de 30",
        "ref": "114139",
        "gtin": "5701780170079",
        "sort_order": 2
    },
    {
        "id": "coloplast_114149",
        "category": "Mio Click 50mm - Poches fermées",
        "name": "Poche fermée transparente Maxi",
        "detail": "Anneau 50mm / Maxi 530ml · Boîte de 30",
        "ref": "114149",
        "gtin": "5701780170086",
        "sort_order": 3
    },
    {
        "id": "coloplast_105120",
        "category": "Mio Click 50mm - Supports",
        "name": "Support plat (10-45mm)",
        "detail": "Anneau 50mm · Découpe 10-45mm · Boîte de 10",
        "ref": "105120",
        "gtin": "5708932922784",
        "sort_order": 4
    },
    {
        "id": "coloplast_105130",
        "category": "Mio Click 50mm - Supports",
        "name": "Support plat (30-45mm)",
        "detail": "Anneau 50mm · Découpe 30-45mm · Boîte de 10",
        "ref": "105130",
        "gtin": "5708932922777",
        "sort_order": 5
    },
    {
        "id": "coloplast_105150",
        "category": "Mio Click 50mm - Supports",
        "name": "Support plat (35-45mm)",
        "detail": "Anneau 50mm · Découpe 35-45mm · Boîte de 10",
        "ref": "105150",
        "gtin": "5708932922760",
        "sort_order": 6
    },
    {
        "id": "coloplast_165650",
        "category": "Mio Click 50mm - Supports",
        "name": "Support Semi-Convexe (15-30mm)",
        "detail": "Anneau 50mm · Découpe 15-30mm · Boîte de 5",
        "ref": "165650",
        "gtin": "5708932612340",
        "sort_order": 7
    },
    {
        "id": "coloplast_165660",
        "category": "Mio Click 50mm - Supports",
        "name": "Support Semi-Convexe (21-30mm)",
        "detail": "Anneau 50mm · Découpe 21-30mm · Boîte de 5",
        "ref": "165660",
        "gtin": "5708932612364",
        "sort_order": 8
    },
    {
        "id": "coloplast_165670",
        "category": "Mio Click 50mm - Supports",
        "name": "Support Semi-Convexe (25-30mm)",
        "detail": "Anneau 50mm · Découpe 25-30mm · Boîte de 5",
        "ref": "165670",
        "gtin": "5708932612388",
        "sort_order": 9
    },
    {
        "id": "coloplast_165680",
        "category": "Mio Click 50mm - Supports",
        "name": "Support Semi-Convexe (28-30mm)",
        "detail": "Anneau 50mm · Découpe 28-30mm · Boîte de 5",
        "ref": "165680",
        "gtin": "5708932612401",
        "sort_order": 10
    },
    {
        "id": "coloplast_165830",
        "category": "Mio Click 50mm - Supports",
        "name": "Support Convexe profond (15-30mm)",
        "detail": "Anneau 50mm · Découpe 15-30mm · Boîte de 5",
        "ref": "165830",
        "gtin": "5708932612524",
        "sort_order": 11
    },
    {
        "id": "coloplast_165840",
        "category": "Mio Click 50mm - Supports",
        "name": "Support Convexe profond (21-30mm)",
        "detail": "Anneau 50mm · Découpe 21-30mm · Boîte de 5",
        "ref": "165840",
        "gtin": "5708932612548",
        "sort_order": 12
    },
    {
        "id": "coloplast_165850",
        "category": "Mio Click 50mm - Supports",
        "name": "Support Convexe profond (25-30mm)",
        "detail": "Anneau 50mm · Découpe 25-30mm · Boîte de 5",
        "ref": "165850",
        "gtin": "5708932612562",
        "sort_order": 13
    },
    {
        "id": "coloplast_165860",
        "category": "Mio Click 50mm - Supports",
        "name": "Support Convexe profond (28-30mm)",
        "detail": "Anneau 50mm · Découpe 28-30mm · Boîte de 5",
        "ref": "165860",
        "gtin": "5708932612586",
        "sort_order": 14
    },
    {
        "id": "brava_120701",
        "category": "Brava® Support Plus",
        "name": "Demi-lune Standard",
        "detail": "Renfort adhésif Standard (Boîte de 20)",
        "ref": "120701",
        "gtin": "5708932598583",
        "sort_order": 15
    },
    {
        "id": "brava_120760",
        "category": "Brava® Support Plus",
        "name": "Demi-lune XL",
        "detail": "Renfort adhésif XL (Boîte de 20)",
        "ref": "120760",
        "gtin": "5708932676144",
        "sort_order": 16
    },
    {
        "id": "brava_120720",
        "category": "Brava® Support Plus",
        "name": "Demi-lune Large",
        "detail": "Renfort adhésif Large (Boîte de 20)",
        "ref": "120720",
        "gtin": "5708932609852",
        "sort_order": 17
    },
    {
        "id": "brava_120740",
        "category": "Brava® Support Plus",
        "name": "Demi-lune Droite",
        "detail": "Renfort adhésif forme Droite (Boîte de 20)",
        "ref": "120740",
        "gtin": "5708932609876",
        "sort_order": 18
    },
    {
        "id": "brava_120351",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur Brava® (2,5mm · 18/48)",
        "detail": "Ép. 2,5mm / Ø Int. 18mm / Ø Ext. 48mm (Boîte de 10)",
        "ref": "120351",
        "gtin": "5701780173919",
        "sort_order": 19
    },
    {
        "id": "brava_120381",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur Brava® (2,5mm · 18/64)",
        "detail": "Ép. 2,5mm / Ø Int. 18mm / Ø Ext. 64mm (Boîte de 10)",
        "ref": "120381",
        "gtin": "5701780173940",
        "sort_order": 20
    },
    {
        "id": "brava_120321",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur Brava® (2,5mm · 18/76)",
        "detail": "Ép. 2,5mm / Ø Int. 18mm / Ø Ext. 76mm (Boîte de 10)",
        "ref": "120321",
        "gtin": "5708932726559",
        "sort_order": 21
    },
    {
        "id": "brava_120391",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur Brava® (2,5mm · 34/64)",
        "detail": "Ép. 2,5mm / Ø Int. 34mm / Ø Ext. 64mm (Boîte de 10)",
        "ref": "120391",
        "gtin": "5701780173957",
        "sort_order": 22
    },
    {
        "id": "brava_120451",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur Brava® (4,2mm · 18/48)",
        "detail": "Ép. 4,2mm / Ø Int. 18mm / Ø Ext. 48mm (Boîte de 10)",
        "ref": "120451",
        "gtin": "5708932725255",
        "sort_order": 23
    },
    {
        "id": "brava_120481",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur Brava® (4,2mm · 18/64)",
        "detail": "Ép. 4,2mm / Ø Int. 18mm / Ø Ext. 64mm (Boîte de 10)",
        "ref": "120481",
        "gtin": "5708932725286",
        "sort_order": 24
    },
    {
        "id": "brava_120491",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur Brava® (4,2mm · 34/64)",
        "detail": "Ép. 4,2mm / Ø Int. 34mm / Ø Ext. 64mm (Boîte de 10)",
        "ref": "120491",
        "gtin": "5708932725323",
        "sort_order": 25
    },
    {
        "id": "brava_120901",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur convexe (20/60mm)",
        "detail": "Ép. 8mm / Ø Int. 20mm / Ø Ext. 60mm (Boîte de 10)",
        "ref": "120901",
        "gtin": "5708932740777",
        "sort_order": 26
    },
    {
        "id": "brava_120911",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur convexe (25/65mm)",
        "detail": "Ép. 8mm / Ø Int. 25mm / Ø Ext. 65mm (Boîte de 10)",
        "ref": "120911",
        "gtin": "5708932740807",
        "sort_order": 27
    },
    {
        "id": "brava_120921",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur convexe (30/70mm)",
        "detail": "Ép. 8mm / Ø Int. 30mm / Ø Ext. 70mm (Boîte de 10)",
        "ref": "120921",
        "gtin": "5708932740838",
        "sort_order": 28
    },
    {
        "id": "brava_120931",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur convexe (35/75mm)",
        "detail": "Ép. 8mm / Ø Int. 35mm / Ø Ext. 75mm (Boîte de 10)",
        "ref": "120931",
        "gtin": "5708932740869",
        "sort_order": 29
    },
    {
        "id": "brava_120941",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur convexe (40/80mm)",
        "detail": "Ép. 8mm / Ø Int. 40mm / Ø Ext. 80mm (Boîte de 10)",
        "ref": "120941",
        "gtin": "5708932740890",
        "sort_order": 30
    },
    {
        "id": "brava_120951",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau protecteur convexe (45/85mm)",
        "detail": "Ép. 8mm / Ø Int. 45mm / Ø Ext. 85mm (Boîte de 10)",
        "ref": "120951",
        "gtin": "5708932740920",
        "sort_order": 31
    },
    {
        "id": "brava_120307",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau modelable Brava® (2,0mm)",
        "detail": "Ép. 2,0mm / Ø 18mm (Boîte de 10)",
        "ref": "120307",
        "gtin": "5701780173896",
        "sort_order": 32
    },
    {
        "id": "brava_120427",
        "category": "Brava® - Prévenir les fuites",
        "name": "Anneau modelable Brava® (4,2mm)",
        "detail": "Ép. 4,2mm / Ø 18mm (Boîte de 10)",
        "ref": "120427",
        "gtin": "5701780173896",
        "sort_order": 33
    },
    {
        "id": "brava_120501",
        "category": "Brava® - Prévenir les fuites",
        "name": "Pâte en tube Brava® (sans alcool)",
        "detail": "Tube 60g (Une unité)",
        "ref": "120501",
        "gtin": "5708932740579",
        "sort_order": 34
    },
    {
        "id": "brava_120510",
        "category": "Brava® - Prévenir les fuites",
        "name": "Pâte en tube Brava® 25g (sans alcool)",
        "detail": "Tube 25g (Par 12)",
        "ref": "120510",
        "gtin": "5708932557535",
        "sort_order": 35
    },
    {
        "id": "brava_026555",
        "category": "Brava® - Prévenir les fuites",
        "name": "Pâte en barrette Brava®",
        "detail": "Barrette 6g (Par 10)",
        "ref": "026555",
        "gtin": "5708932502702",
        "sort_order": 36
    },
    {
        "id": "coloplast_026501",
        "category": "Brava® - Prévenir les fuites",
        "name": "Coloplast® Pâte en tube",
        "detail": "Tube de 60g (Délivrable à l'unité)",
        "ref": "026501",
        "gtin": "5708932453004",
        "sort_order": 37
    },
    {
        "id": "brava_019075",
        "category": "Brava® - Protéger la peau",
        "name": "Poudre Brava®",
        "detail": "Flacon 25g",
        "ref": "019075",
        "gtin": "5708932721400",
        "sort_order": 38
    },
    {
        "id": "brava_120001",
        "category": "Brava® - Protéger la peau",
        "name": "Crème de protection cutanée Brava®",
        "detail": "Tube 60ml (Une unité)",
        "ref": "120001",
        "gtin": "5708932740555",
        "sort_order": 39
    },
    {
        "id": "brava_032106",
        "category": "Brava® - Protéger la peau",
        "name": "Plaques protection cutanée Brava® (10×10)",
        "detail": "10 × 10 cm (Boîte de 5)",
        "ref": "032106",
        "gtin": "5708932502764",
        "sort_order": 40
    },
    {
        "id": "brava_032155",
        "category": "Brava® - Protéger la peau",
        "name": "Plaques protection cutanée Brava® (15×15)",
        "detail": "15 × 15 cm (Boîte de 5)",
        "ref": "032155",
        "gtin": "5708932502788",
        "sort_order": 41
    },
    {
        "id": "brava_120101",
        "category": "Brava® - Protéger la peau",
        "name": "Spray retrait d'adhésif Brava®",
        "detail": "Spray 50ml (Une unité)",
        "ref": "120101",
        "gtin": "5708932740463",
        "sort_order": 42
    },
    {
        "id": "brava_120115",
        "category": "Brava® - Protéger la peau",
        "name": "Lingettes retrait d'adhésif Brava®",
        "detail": "Boîte de 30 lingettes",
        "ref": "120115",
        "gtin": "5708932503693",
        "sort_order": 43
    },
    {
        "id": "brava_120201",
        "category": "Brava® - Protéger la peau",
        "name": "Spray protection cutanée Brava®",
        "detail": "Spray 50ml (Une unité)",
        "ref": "120201",
        "gtin": "5708932740494",
        "sort_order": 44
    },
    {
        "id": "brava_120215",
        "category": "Brava® - Protéger la peau",
        "name": "Lingettes protection cutanée Brava®",
        "detail": "Boîte de 30 lingettes",
        "ref": "120215",
        "gtin": "5708932503716",
        "sort_order": 45
    },
    {
        "id": "brava_120611",
        "category": "Brava® - Faciliter le quotidien",
        "name": "Flacon déo-lubrifiant Brava®",
        "detail": "Flacon 240ml (Une unité)",
        "ref": "120611",
        "gtin": "5708932740524",
        "sort_order": 46
    },
    {
        "id": "brava_120600",
        "category": "Brava® - Faciliter le quotidien",
        "name": "Dosettes déo-lubrifiant Brava®",
        "detail": "Dosettes 7,5ml (Boîte de 20)",
        "ref": "120600",
        "gtin": "5708932523462",
        "sort_order": 47
    },
    {
        "id": "brava_120801",
        "category": "Brava® - Faciliter le quotidien",
        "name": "Lingettes toilette intime Brava®",
        "detail": "Paquet de 15 lingettes",
        "ref": "120801",
        "gtin": "5708932135146",
        "sort_order": 48
    },
    {
        "id": "coloplast_098060",
        "category": "Brava® - Faciliter le quotidien",
        "name": "Sachets service Coloplast®",
        "detail": "Boîte de 90 sachets poubelle",
        "ref": "098060",
        "gtin": "5708932243322",
        "sort_order": 49
    },
    {
        "id": "brava_004230",
        "category": "Brava® - Faciliter le quotidien",
        "name": "Ceinture Mio Brava® Standard",
        "detail": "Taille Standard 100cm (À l'unité)",
        "ref": "004230",
        "gtin": "5708932135252",
        "sort_order": 50
    },
    {
        "id": "brava_004240",
        "category": "Brava® - Faciliter le quotidien",
        "name": "Ceinture Mio Brava® XL",
        "detail": "Taille XL 155cm (À l'unité)",
        "ref": "004240",
        "gtin": "5708932135245",
        "sort_order": 51
    },
    {
        "id": "brava_004215",
        "category": "Brava® - Faciliter le quotidien",
        "name": "Ceinture Brava®",
        "detail": "Ceinture standard (À l'unité)",
        "ref": "004215",
        "gtin": "5701780181877",
        "sort_order": 52
    },
    {
        "id": "coloplast_335380",
        "category": "Autres & Compresses",
        "name": "Comfeel",
        "detail": "22,5 × 22,5 cm (Boîte de 10)",
        "ref": "335380",
        "gtin": "5708932844741",
        "sort_order": 53
    },
    {
        "id": "convatec_420062",
        "category": "Autres & Compresses",
        "name": "Duoderm",
        "detail": "17,5 × 17,5 cm (Boîte de 10)",
        "ref": "420062",
        "gtin": "420062",
        "sort_order": 54
    },
    {
        "id": "hollister_7737",
        "category": "Autres & Compresses",
        "name": "ADAPT spray retrait d'adhésif",
        "detail": "50ml",
        "ref": "7737",
        "gtin": "---",
        "sort_order": 55
    },
    {
        "id": "hollister_8815",
        "category": "Autres & Compresses",
        "name": "Anneau Hollister",
        "detail": "48mm / 2.3mm",
        "ref": "8815",
        "gtin": "3401060164577",
        "sort_order": 56
    },
    {
        "id": "molnlycke_mesoft",
        "category": "Autres & Compresses",
        "name": "Compresses non stériles Mölnlycke",
        "detail": "Mesoft 10×10",
        "ref": "---",
        "gtin": "7323190152223",
        "sort_order": 57
    }
]
