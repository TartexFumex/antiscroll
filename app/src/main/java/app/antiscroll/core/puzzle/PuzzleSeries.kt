package app.antiscroll.core.puzzle

import app.antiscroll.core.Limits

/**
 * Une série de casse-têtes à résoudre en [PuzzleRules.TIME_LIMIT_MS] (chrono commun à toute la série).
 * [attempt] compte les séries tirées depuis le blocage (1 pour la première).
 */
data class PuzzleSeries(
    val puzzles: List<Puzzle>,
    val index: Int,
    val startedAtMs: Long,
    val attempt: Int,
    val timeLimitMs: Long = PuzzleRules.TIME_LIMIT_MS,
) {
    val current: Puzzle get() = puzzles[index]
    /** Numéro du défi affiché, à partir de 1. */
    val step: Int get() = index + 1
    val size: Int get() = puzzles.size

    fun remainingMs(nowMs: Long): Long = (startedAtMs + timeLimitMs - nowMs).coerceIn(0, timeLimitMs)
    fun isExpired(nowMs: Long): Boolean = remainingMs(nowMs) == 0L
}

/** Suite d'une série après une réponse ou un tic de l'horloge. */
sealed interface SeriesStep {
    /** Défi suivant de la même série. */
    data class Next(val series: PuzzleSeries) : SeriesStep
    /** Erreur ou temps écoulé : nouvelle série tirée au hasard, chrono remis à zéro. */
    data class Restart(val series: PuzzleSeries, val reason: Reason) : SeriesStep
    /** Toute la série est réussie à temps : les applis se rouvrent. */
    data object Unlocked : SeriesStep

    enum class Reason { WRONG_ANSWER, TIME_UP }
}

/**
 * Règles du mode jeu : une série de casse-têtes tirés au hasard parmi les jeux cochés
 * (3 en Facile, 4 en Difficile, 5 en Extrême), à finir dans le temps du niveau. Une erreur ou le temps écoulé relance une nouvelle série.
 */
class PuzzleRules(
    val difficulty: Difficulty = Difficulty.EASY,
    /** Jeux cochés dans les réglages : les séries ne tirent que parmi eux. */
    val kinds: Set<PuzzleKind> = PuzzleKind.ALL,
    /** Tire les casse-têtes d'une nouvelle série (remplaçable dans les tests). */
    private val draw: () -> List<Puzzle> = { PuzzleFactory(difficulty = difficulty).series(kinds = kinds) },
) {
    /** Raccourci pour les tests : séries fournies par [draw]. */
    constructor(draw: () -> List<Puzzle>) : this(Difficulty.EASY, PuzzleKind.ALL, draw)

    fun newSeries(nowMs: Long, attempt: Int = 1): PuzzleSeries =
        PuzzleSeries(draw(), index = 0, startedAtMs = nowMs, attempt = attempt, timeLimitMs = difficulty.timeLimitMs)

    /** Le défi en cours est réussi. */
    fun onSolved(series: PuzzleSeries, nowMs: Long): SeriesStep = when {
        series.isExpired(nowMs) -> restart(series, nowMs, SeriesStep.Reason.TIME_UP)
        series.index + 1 >= series.size -> SeriesStep.Unlocked
        else -> SeriesStep.Next(series.copy(index = series.index + 1))
    }

    /** Mauvaise réponse. */
    fun onFailed(series: PuzzleSeries, nowMs: Long): SeriesStep =
        restart(series, nowMs, SeriesStep.Reason.WRONG_ANSWER)

    /** Appelé régulièrement : relance la série quand le temps est écoulé, sinon null. */
    fun onTick(series: PuzzleSeries, nowMs: Long): SeriesStep? =
        if (series.isExpired(nowMs)) restart(series, nowMs, SeriesStep.Reason.TIME_UP) else null

    private fun restart(series: PuzzleSeries, nowMs: Long, reason: SeriesStep.Reason) =
        SeriesStep.Restart(newSeries(nowMs, series.attempt + 1), reason)

    companion object {
        const val TIME_LIMIT_MS = Limits.MINUTE
    }
}
