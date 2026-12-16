package app.antiscroll.core.puzzle

/**
 * Un pays des jeux de géographie. [code] : code ISO 3166-1 alpha-2, qui nomme aussi le drapeau
 * (assets/flags/xx.webp) et la forme du pays sur la carte (assets/world.txt).
 */
data class Country(val code: String, val name: String)

/**
 * Pays retenus : tous ceux de la carte embarquée (Natural Earth 1:110m, domaine public),
 * hors territoires et zones disputées. Les noms sont en français courant.
 * Tous ont la même chance de sortir, à tous les niveaux (choix de Matthieu, 2026-12-16).
 */
object Countries {
    val ALL: List<Country> = listOf(
        "FR" to "France", "DE" to "Allemagne", "ES" to "Espagne", "IT" to "Italie", "GB" to "Royaume-Uni",
        "PT" to "Portugal", "BE" to "Belgique", "CH" to "Suisse", "NL" to "Pays-Bas", "IE" to "Irlande",
        "SE" to "Suède", "NO" to "Norvège", "FI" to "Finlande", "DK" to "Danemark", "PL" to "Pologne",
        "GR" to "Grèce", "RU" to "Russie", "UA" to "Ukraine", "TR" to "Turquie", "US" to "États-Unis",
        "CA" to "Canada", "MX" to "Mexique", "BR" to "Brésil", "AR" to "Argentine", "CL" to "Chili",
        "CO" to "Colombie", "PE" to "Pérou", "CN" to "Chine", "JP" to "Japon", "KR" to "Corée du Sud",
        "IN" to "Inde", "AU" to "Australie", "NZ" to "Nouvelle-Zélande", "EG" to "Égypte", "MA" to "Maroc",
        "DZ" to "Algérie", "TN" to "Tunisie", "ZA" to "Afrique du Sud", "SN" to "Sénégal",
        "CI" to "Côte d'Ivoire", "SA" to "Arabie saoudite", "IL" to "Israël", "CM" to "Cameroun",
        "AT" to "Autriche", "IS" to "Islande", "CZ" to "Tchéquie", "HU" to "Hongrie", "RO" to "Roumanie",
        "BG" to "Bulgarie", "HR" to "Croatie", "RS" to "Serbie", "SK" to "Slovaquie", "SI" to "Slovénie",
        "LU" to "Luxembourg", "EE" to "Estonie", "LV" to "Lettonie", "LT" to "Lituanie",
        "BY" to "Biélorussie", "AL" to "Albanie", "CU" to "Cuba", "JM" to "Jamaïque", "VE" to "Venezuela",
        "BO" to "Bolivie", "UY" to "Uruguay", "PY" to "Paraguay", "EC" to "Équateur", "HT" to "Haïti",
        "DO" to "Rép. dominicaine", "CR" to "Costa Rica", "PA" to "Panama", "NG" to "Nigeria",
        "KE" to "Kenya", "ET" to "Éthiopie", "GH" to "Ghana", "ML" to "Mali", "MG" to "Madagascar",
        "CD" to "RD Congo", "LY" to "Libye", "AO" to "Angola", "TH" to "Thaïlande", "VN" to "Viêt Nam",
        "ID" to "Indonésie", "PH" to "Philippines", "MY" to "Malaisie", "PK" to "Pakistan", "IR" to "Iran",
        "IQ" to "Irak", "AF" to "Afghanistan", "KZ" to "Kazakhstan", "MN" to "Mongolie",
        "KP" to "Corée du Nord", "LB" to "Liban", "SY" to "Syrie", "JO" to "Jordanie",
        "AE" to "Émirats arabes unis", "QA" to "Qatar", "NP" to "Népal", "GT" to "Guatemala",
        "HN" to "Honduras", "SV" to "Salvador", "NI" to "Nicaragua", "BZ" to "Belize", "GY" to "Guyana",
        "SR" to "Suriname", "BS" to "Bahamas", "TT" to "Trinité-et-Tobago", "MD" to "Moldavie",
        "BA" to "Bosnie-Herzégovine", "ME" to "Monténégro", "MK" to "Macédoine du Nord", "CY" to "Chypre",
        "GE" to "Géorgie", "AM" to "Arménie", "AZ" to "Azerbaïdjan", "UZ" to "Ouzbékistan",
        "TM" to "Turkménistan", "TJ" to "Tadjikistan", "KG" to "Kirghizistan", "BD" to "Bangladesh",
        "BT" to "Bhoutan", "LK" to "Sri Lanka", "MM" to "Birmanie", "LA" to "Laos", "KH" to "Cambodge",
        "BN" to "Brunei", "TL" to "Timor oriental", "PG" to "Papouasie-Nouvelle-Guinée", "FJ" to "Fidji",
        "VU" to "Vanuatu", "SB" to "Îles Salomon", "KW" to "Koweït", "OM" to "Oman", "YE" to "Yémen",
        "ER" to "Érythrée", "DJ" to "Djibouti", "SO" to "Somalie", "SD" to "Soudan", "SS" to "Soudan du Sud",
        "UG" to "Ouganda", "RW" to "Rwanda", "BI" to "Burundi", "TZ" to "Tanzanie", "MW" to "Malawi",
        "MZ" to "Mozambique", "ZM" to "Zambie", "ZW" to "Zimbabwe", "BW" to "Botswana", "NA" to "Namibie",
        "LS" to "Lesotho", "SZ" to "Eswatini", "GA" to "Gabon", "GQ" to "Guinée équatoriale", "CG" to "Congo",
        "CF" to "Centrafrique", "TD" to "Tchad", "NE" to "Niger", "BF" to "Burkina Faso", "BJ" to "Bénin",
        "TG" to "Togo", "GN" to "Guinée", "GW" to "Guinée-Bissau", "SL" to "Sierra Leone", "LR" to "Liberia",
        "GM" to "Gambie", "MR" to "Mauritanie",
    ).map { (code, name) -> Country(code, name) }

    fun byCode(code: String): Country? = ALL.firstOrNull { it.code == code }
}
