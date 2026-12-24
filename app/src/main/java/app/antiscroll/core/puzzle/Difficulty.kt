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
    /** Capitales : pays d'affilée, et capitales proposées par pays. */
    val capitalStreak: Int,
    val capitalOptions: Int,
    /** Chronologie : événements à ranger, et écart minimum entre deux d'entre eux (en années). */
    val chronologyEvents: Int,
    val chronologyGapYears: Int,
    /** Stroop des couleurs : manches d'affilée, couleurs en jeu, et allure des boutons. */
    val stroopRounds: Int,
    val stroopColors: Int,
    val stroopButtons: StroopButtons,
    /**
     * Feu vert : verts à attraper, pièges, temps pour réagir, et attente (au hasard) avant chaque
     * couleur. Les attentes raccourcissent avec le niveau pour que la partie tienne dans la série.
     */
    val lightGreens: Int,
    val lightTraps: List<Light>,
    val lightWindowMs: Long,
    val lightDelayMs: LongRange,
) {
    EASY(
        "Facile", 3, Limits.MINUTE, 3, 4, 2_000, flagPairs = 3, mapStreak = 2, mapOptions = 4,
        capitalStreak = 2, capitalOptions = 4, chronologyEvents = 3, chronologyGapYears = 100,
        stroopRounds = 3, stroopColors = 4, stroopButtons = StroopButtons.SWATCHES,
        lightGreens = 3, lightTraps = emptyList(), lightWindowMs = 800, lightDelayMs = 1_000L..2_500L,
    ),
    HARD(
        "Difficile", 4, Limits.MINUTE, 4, 6, 1_500, flagPairs = 4, mapStreak = 3, mapOptions = 4,
        capitalStreak = 3, capitalOptions = 4, chronologyEvents = 4, chronologyGapYears = 30,
        stroopRounds = 4, stroopColors = 5, stroopButtons = StroopButtons.NAMES,
        lightGreens = 4, lightTraps = listOf(Light.RED, Light.RED), lightWindowMs = 600, lightDelayMs = 700L..1_800L,
    ),
    EXTREME(
        "Extrême", 5, 45 * Limits.SECOND, 5, 8, 1_200, flagPairs = 5, mapStreak = 4, mapOptions = 6,
        capitalStreak = 4, capitalOptions = 6, chronologyEvents = 5, chronologyGapYears = 10,
        stroopRounds = 5, stroopColors = 6, stroopButtons = StroopButtons.MISLEADING_NAMES,
        lightGreens = 5, lightTraps = listOf(Light.RED, Light.ORANGE), lightWindowMs = 450, lightDelayMs = 400L..1_100L,
    ),
    ;

    companion object {
        fun fromName(name: String?): Difficulty = entries.firstOrNull { it.name == name } ?: EASY
    }
}

/** Boutons de réponse du Stroop des couleurs. */
enum class StroopButtons {
    /** Pastilles de couleur, sans texte. */
    SWATCHES,
    /** Noms des couleurs, écrits en clair. */
    NAMES,
    /** Noms des couleurs, chacun écrit dans une autre couleur (piège de plus). */
    MISLEADING_NAMES,
}
