package app.antiscroll.core.puzzle

import app.antiscroll.core.Limits

/**
 * Niveau du mode jeu, choisi dans l'onglet Limites.
 * Facile est le jeu d'origine ; les niveaux suivants ajoutent des défis, durcissent chaque
 * casse-tête et, en Extrême, réduisent le temps.
 */
enum class Difficulty(
    val label: String,
    /** Nombre de casse-têtes d'une série (tous de types différents). */
    val seriesSize: Int,
    /** Temps pour toute la série. */
    val timeLimitMs: Long,
    /** Mémoire de cases : côté de la grille, cases allumées, durée d'affichage. */
    val memoryColumns: Int,
    val memoryLit: Int,
    val memoryShowMs: Long,
    /** Pays et drapeaux : nombre de paires à relier. */
    val flagPairs: Int,
    /** Planisphère : pays à trouver d'affilée, et propositions par pays. */
    val mapStreak: Int,
    val mapOptions: Int,
) {
    EASY("Facile", 3, Limits.MINUTE, 3, 4, 2_000, flagPairs = 3, mapStreak = 2, mapOptions = 4),
    HARD("Difficile", 4, Limits.MINUTE, 4, 6, 1_500, flagPairs = 4, mapStreak = 3, mapOptions = 4),
    EXTREME("Extrême", 5, 45 * Limits.SECOND, 5, 8, 1_200, flagPairs = 5, mapStreak = 4, mapOptions = 6),
    ;

    companion object {
        fun fromName(name: String?): Difficulty = entries.firstOrNull { it.name == name } ?: EASY
    }
}
