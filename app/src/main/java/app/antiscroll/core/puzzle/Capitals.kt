package app.antiscroll.core.puzzle

/**
 * Capitale de chaque pays de [Countries.ALL], en français courant.
 * Pour les pays à plusieurs capitales, on retient la capitale officielle (constitutionnelle) :
 * Sucre (Bolivie), Pretoria (Afrique du Sud, capitale administrative), Porto-Novo (Bénin),
 * Yamoussoukro (Côte d'Ivoire), Amsterdam (Pays-Bas), Kotte (Sri Lanka, nom court de Sri Jayawardenapura Kotte,
 * trop long pour un bouton en grande police ; Colombo est la capitale économique).
 */
object Capitals {
    private val BY_CODE: Map<String, String> = mapOf(
        "FR" to "Paris", "DE" to "Berlin", "ES" to "Madrid", "IT" to "Rome", "GB" to "Londres",
        "PT" to "Lisbonne", "BE" to "Bruxelles", "CH" to "Berne", "NL" to "Amsterdam", "IE" to "Dublin",
        "SE" to "Stockholm", "NO" to "Oslo", "FI" to "Helsinki", "DK" to "Copenhague", "PL" to "Varsovie",
        "GR" to "Athènes", "RU" to "Moscou", "UA" to "Kiev", "TR" to "Ankara", "US" to "Washington",
        "CA" to "Ottawa", "MX" to "Mexico", "BR" to "Brasília", "AR" to "Buenos Aires", "CL" to "Santiago",
        "CO" to "Bogota", "PE" to "Lima", "CN" to "Pékin", "JP" to "Tokyo", "KR" to "Séoul",
        "IN" to "New Delhi", "AU" to "Canberra", "NZ" to "Wellington", "EG" to "Le Caire", "MA" to "Rabat",
        "DZ" to "Alger", "TN" to "Tunis", "ZA" to "Pretoria", "SN" to "Dakar",
        "CI" to "Yamoussoukro", "SA" to "Riyad", "IL" to "Jérusalem", "CM" to "Yaoundé",
        "AT" to "Vienne", "IS" to "Reykjavik", "CZ" to "Prague", "HU" to "Budapest", "RO" to "Bucarest",
        "BG" to "Sofia", "HR" to "Zagreb", "RS" to "Belgrade", "SK" to "Bratislava", "SI" to "Ljubljana",
        "LU" to "Luxembourg", "EE" to "Tallinn", "LV" to "Riga", "LT" to "Vilnius",
        "BY" to "Minsk", "AL" to "Tirana", "CU" to "La Havane", "JM" to "Kingston", "VE" to "Caracas",
        "BO" to "Sucre", "UY" to "Montevideo", "PY" to "Asuncion", "EC" to "Quito", "HT" to "Port-au-Prince",
        "DO" to "Saint-Domingue", "CR" to "San José", "PA" to "Panama", "NG" to "Abuja",
        "KE" to "Nairobi", "ET" to "Addis-Abeba", "GH" to "Accra", "ML" to "Bamako", "MG" to "Antananarivo",
        "CD" to "Kinshasa", "LY" to "Tripoli", "AO" to "Luanda", "TH" to "Bangkok", "VN" to "Hanoï",
        "ID" to "Jakarta", "PH" to "Manille", "MY" to "Kuala Lumpur", "PK" to "Islamabad", "IR" to "Téhéran",
        "IQ" to "Bagdad", "AF" to "Kaboul", "KZ" to "Astana", "MN" to "Oulan-Bator",
        "KP" to "Pyongyang", "LB" to "Beyrouth", "SY" to "Damas", "JO" to "Amman",
        "AE" to "Abou Dabi", "QA" to "Doha", "NP" to "Katmandou", "GT" to "Guatemala",
        "HN" to "Tegucigalpa", "SV" to "San Salvador", "NI" to "Managua", "BZ" to "Belmopan", "GY" to "Georgetown",
        "SR" to "Paramaribo", "BS" to "Nassau", "TT" to "Port-d'Espagne", "MD" to "Chisinau",
        "BA" to "Sarajevo", "ME" to "Podgorica", "MK" to "Skopje", "CY" to "Nicosie",
        "GE" to "Tbilissi", "AM" to "Erevan", "AZ" to "Bakou", "UZ" to "Tachkent",
        "TM" to "Achgabat", "TJ" to "Douchanbé", "KG" to "Bichkek", "BD" to "Dacca",
        "BT" to "Thimphou", "LK" to "Kotte", "MM" to "Naypyidaw", "LA" to "Vientiane",
        "KH" to "Phnom Penh", "BN" to "Bandar Seri Begawan", "TL" to "Dili", "PG" to "Port Moresby",
        "FJ" to "Suva", "VU" to "Port-Vila", "SB" to "Honiara", "KW" to "Koweït", "OM" to "Mascate",
        "YE" to "Sanaa", "ER" to "Asmara", "DJ" to "Djibouti", "SO" to "Mogadiscio", "SD" to "Khartoum",
        "SS" to "Djouba", "UG" to "Kampala", "RW" to "Kigali", "BI" to "Gitega", "TZ" to "Dodoma",
        "MW" to "Lilongwe", "MZ" to "Maputo", "ZM" to "Lusaka", "ZW" to "Harare", "BW" to "Gaborone",
        "NA" to "Windhoek", "LS" to "Maseru", "SZ" to "Mbabane", "GA" to "Libreville", "GQ" to "Malabo",
        "CG" to "Brazzaville", "CF" to "Bangui", "TD" to "N'Djaména", "NE" to "Niamey",
        "BF" to "Ouagadougou", "BJ" to "Porto-Novo", "TG" to "Lomé", "GN" to "Conakry", "GW" to "Bissau",
        "SL" to "Freetown", "LR" to "Monrovia", "GM" to "Banjul", "MR" to "Nouakchott",
    )

    /** Capitale du pays [code] ; tous les pays de [Countries.ALL] en ont une (vérifié par les tests). */
    fun of(code: String): String = BY_CODE.getValue(code)

    fun has(code: String): Boolean = code in BY_CODE
}
