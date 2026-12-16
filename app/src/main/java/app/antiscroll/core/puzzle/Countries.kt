package app.antiscroll.core.puzzle

/**
 * Un pays des jeux de géographie. [code] : code ISO 3166-1 alpha-2, qui nomme aussi le drapeau
 * (assets/flags/xx.webp) et la forme du pays sur la carte (assets/world.txt).
 * [tier] : 1 très connu (Facile), 2 connu (Difficile), 3 moins connu (Extrême).
 */
data class Country(val code: String, val name: String, val tier: Int)

/**
 * Pays retenus : tous ceux de la carte embarquée (Natural Earth 1:110m, domaine public),
 * hors territoires et zones disputées. Les noms sont en français courant.
 */
object Countries {
    private fun list(tier: Int, vararg pairs: Pair<String, String>) = pairs.map { Country(it.first, it.second, tier) }

    val ALL: List<Country> = list(
        1,
        "FR" to "France", "DE" to "Allemagne", "ES" to "Espagne", "IT" to "Italie", "GB" to "Royaume-Uni",
        "PT" to "Portugal", "BE" to "Belgique", "CH" to "Suisse", "NL" to "Pays-Bas", "IE" to "Irlande",
        "SE" to "Suède", "NO" to "Norvège", "FI" to "Finlande", "DK" to "Danemark", "PL" to "Pologne",
        "GR" to "Grèce", "RU" to "Russie", "UA" to "Ukraine", "TR" to "Turquie", "US" to "États-Unis",
        "CA" to "Canada", "MX" to "Mexique", "BR" to "Brésil", "AR" to "Argentine", "CL" to "Chili",
        "CO" to "Colombie", "PE" to "Pérou", "CN" to "Chine", "JP" to "Japon", "KR" to "Corée du Sud",
        "IN" to "Inde", "AU" to "Australie", "NZ" to "Nouvelle-Zélande", "EG" to "Égypte", "MA" to "Maroc",
        "DZ" to "Algérie", "TN" to "Tunisie", "ZA" to "Afrique du Sud", "SN" to "Sénégal", "CI" to "Côte d'Ivoire",
        "SA" to "Arabie saoudite", "IL" to "Israël", "CM" to "Cameroun", "AT" to "Autriche",
    ) + list(
        2,
        "IS" to "Islande", "CZ" to "Tchéquie", "HU" to "Hongrie", "RO" to "Roumanie", "BG" to "Bulgarie",
        "HR" to "Croatie", "RS" to "Serbie", "SK" to "Slovaquie", "SI" to "Slovénie", "LU" to "Luxembourg",
        "EE" to "Estonie", "LV" to "Lettonie", "LT" to "Lituanie", "BY" to "Biélorussie", "AL" to "Albanie",
        "CU" to "Cuba", "JM" to "Jamaïque", "VE" to "Venezuela", "BO" to "Bolivie", "UY" to "Uruguay",
        "PY" to "Paraguay", "EC" to "Équateur", "HT" to "Haïti", "DO" to "Rép. dominicaine", "CR" to "Costa Rica",
        "PA" to "Panama", "NG" to "Nigeria", "KE" to "Kenya", "ET" to "Éthiopie", "GH" to "Ghana",
        "ML" to "Mali", "MG" to "Madagascar", "CD" to "RD Congo", "LY" to "Libye", "AO" to "Angola",
        "TH" to "Thaïlande", "VN" to "Viêt Nam", "ID" to "Indonésie", "PH" to "Philippines", "MY" to "Malaisie",
        "PK" to "Pakistan", "IR" to "Iran", "IQ" to "Irak", "AF" to "Afghanistan", "KZ" to "Kazakhstan",
        "MN" to "Mongolie", "KP" to "Corée du Nord", "LB" to "Liban", "SY" to "Syrie", "JO" to "Jordanie",
        "AE" to "Émirats arabes unis", "QA" to "Qatar", "NP" to "Népal",
    ) + list(
        3,
        "GT" to "Guatemala", "HN" to "Honduras", "SV" to "Salvador", "NI" to "Nicaragua", "BZ" to "Belize",
        "GY" to "Guyana", "SR" to "Suriname", "BS" to "Bahamas", "TT" to "Trinité-et-Tobago", "MD" to "Moldavie",
        "BA" to "Bosnie-Herzégovine", "ME" to "Monténégro", "MK" to "Macédoine du Nord", "CY" to "Chypre",
        "GE" to "Géorgie", "AM" to "Arménie", "AZ" to "Azerbaïdjan", "UZ" to "Ouzbékistan", "TM" to "Turkménistan",
        "TJ" to "Tadjikistan", "KG" to "Kirghizistan", "BD" to "Bangladesh", "BT" to "Bhoutan", "LK" to "Sri Lanka",
        "MM" to "Birmanie", "LA" to "Laos", "KH" to "Cambodge", "BN" to "Brunei", "TL" to "Timor oriental",
        "PG" to "Papouasie-Nouvelle-Guinée", "FJ" to "Fidji", "VU" to "Vanuatu", "SB" to "Îles Salomon",
        "KW" to "Koweït", "OM" to "Oman", "YE" to "Yémen", "ER" to "Érythrée", "DJ" to "Djibouti",
        "SO" to "Somalie", "SD" to "Soudan", "SS" to "Soudan du Sud", "UG" to "Ouganda", "RW" to "Rwanda",
        "BI" to "Burundi", "TZ" to "Tanzanie", "MW" to "Malawi", "MZ" to "Mozambique", "ZM" to "Zambie",
        "ZW" to "Zimbabwe", "BW" to "Botswana", "NA" to "Namibie", "LS" to "Lesotho", "SZ" to "Eswatini",
        "GA" to "Gabon", "GQ" to "Guinée équatoriale", "CG" to "Congo", "CF" to "Centrafrique", "TD" to "Tchad",
        "NE" to "Niger", "BF" to "Burkina Faso", "BJ" to "Bénin", "TG" to "Togo", "GN" to "Guinée",
        "GW" to "Guinée-Bissau", "SL" to "Sierra Leone", "LR" to "Liberia", "GM" to "Gambie", "MR" to "Mauritanie",
    )

    /** Pays proposés au niveau [d] : connus en Facile, puis de plus en plus rares. */
    fun forDifficulty(d: Difficulty): List<Country> = when (d) {
        Difficulty.EASY -> ALL.filter { it.tier == 1 }
        Difficulty.HARD -> ALL.filter { it.tier <= 2 }
        Difficulty.EXTREME -> ALL.filter { it.tier >= 2 }
    }

    fun byCode(code: String): Country? = ALL.firstOrNull { it.code == code }

    /** Centre de chaque pays sur la carte embarquée (1000 de large) : sert à proposer des voisins. */
    val CENTERS: Map<String, Pair<Int, Int>> = (
        "AE:648,177 AF:676,145 AL:552,121 AM:617,124 AO:549,295 AR:329,369 AT:535,100 AU:865,338 AZ:624,124 " +
        "BA:545,111 BD:747,177 BE:511,90 BF:495,215 BG:565,116 BI:584,266 BJ:507,224 BN:823,240 BO:321,310 " +
        "BR:352,290 BS:287,175 BT:745,166 BW:565,327 BY:567,82 BZ:254,199 CA:265,71 CD:566,264 CF:557,234 " +
        "CG:543,258 CH:520,103 CI:484,231 CL:313,375 CM:535,237 CN:772,137 CO:295,242 CR:264,223 CU:283,185 " +
        "CY:587,141 CZ:538,93 DE:525,89 DJ:619,217 DK:522,73 DO:305,194 DZ:507,163 EC:280,260 EE:560,66 " +
        "EG:581,169 ER:608,205 ES:491,123 ET:611,227 FI:558,49 FJ:993,313 FR:506,103 GA:533,257 GB:494,81 " +
        "GE:612,118 GH:497,229 GM:457,211 GN:469,221 GQ:529,250 GR:559,127 GT:249,204 GW:458,216 GY:334,240 " +
        "HN:259,207 HR:542,108 HT:299,194 HU:548,101 ID:821,256 IE:481,83 IL:594,152 IN:718,181 IQ:617,147 " +
        "IR:645,149 IS:459,47 IT:531,113 JM:286,196 JO:599,153 JP:861,138 KE:606,253 KG:692,120 KH:793,214 " +
        "KP:830,124 KR:836,136 KW:628,159 KZ:667,99 LA:787,195 LB:595,144 LK:726,230 LR:474,234 LS:576,352 " +
        "LT:557,76 LU:515,93 LV:559,71 LY:549,167 MA:477,158 MD:571,101 ME:549,115 MG:629,318 MK:556,119 " +
        "ML:490,199 MM:766,187 MN:758,103 MR:472,189 MW:595,298 MX:220,177 MY:822,244 MZ:598,311 NA:547,327 " +
        "NE:526,199 NG:522,224 NI:263,213 NL:513,85 NO:530,50 NP:727,163 NZ:934,398 OM:655,188 PA:276,227 " +
        "PE:292,285 PG:905,277 PH:838,204 PK:687,157 PL:547,86 PT:479,126 PY:340,331 QA:640,173 RO:563,106 " +
        "RS:553,111 RU:719,59 RW:584,262 SA:622,177 SB:946,281 SD:583,203 SE:537,54 SI:538,105 SK:548,96 " +
        "SL:467,227 SN:460,208 SO:628,240 SR:343,242 SS:585,231 SV:252,210 SY:602,141 SZ:585,341 TD:552,205 " +
        "TG:503,228 TH:781,206 TJ:685,129 TL:853,284 TM:654,128 TN:525,144 TR:592,128 TT:328,221 TZ:597,275 " +
        "UA:577,95 UG:591,251 US:243,127 UY:351,362 UZ:663,119 VE:314,232 VN:795,201 VU:964,305 YE:632,203 " +
        "ZA:568,349 ZM:577,299 ZW:582,317 "
    ).trim().split(' ').associate { entry ->
        val (code, xy) = entry.split(':')
        val (x, y) = xy.split(',').map(String::toInt)
        code to (x to y)
    }

    /** Pays de [pool] les plus proches de [c] sur la carte, du plus proche au plus lointain. */
    fun nearest(c: Country, pool: List<Country>): List<Country> {
        val (x, y) = CENTERS[c.code] ?: return pool.filter { it != c }
        return pool.filter { it != c }.sortedBy { o ->
            val (ox, oy) = CENTERS[o.code] ?: return@sortedBy Int.MAX_VALUE
            (ox - x) * (ox - x) + (oy - y) * (oy - y)
        }
    }
}
