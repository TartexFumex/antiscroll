package app.antiscroll.core.puzzle

import kotlin.random.Random

/** Les cinq casse-têtes du mode jeu. */
enum class PuzzleKind(val title: String) {
    ARITHMETIC("Calcul mental"),
    SEQUENCE("Suite logique"),
    MEMORY("Mémoire de cases"),
    NUMBER_ORDER("Nombres dans l'ordre"),
    ANAGRAM("Mot mélangé"),
}

/** Un casse-tête tiré au hasard. Pur Kotlin : la génération et la vérification sont testées sans téléphone. */
sealed interface Puzzle {
    val kind: PuzzleKind
}

/** Calcul mental : « a op b », réponse tapée au pavé numérique. */
data class Arithmetic(val a: Int, val op: Op, val b: Int) : Puzzle {
    enum class Op(val symbol: String) { PLUS("+"), MINUS("−"), TIMES("×") }

    override val kind get() = PuzzleKind.ARITHMETIC
    val answer: Int get() = when (op) {
        Op.PLUS -> a + b
        Op.MINUS -> a - b
        Op.TIMES -> a * b
    }
    val question: String get() = "$a ${op.symbol} $b"

    fun check(input: String): Boolean = input.trim().toIntOrNull() == answer
}

/** Suite logique : trouver le terme suivant parmi quatre [options]. */
data class NumberSequence(val terms: List<Int>, val answer: Int, val options: List<Int>) : Puzzle {
    override val kind get() = PuzzleKind.SEQUENCE

    fun check(choice: Int): Boolean = choice == answer
}

/** Mémoire de cases : retenir les cases allumées ([lit], indices de 0 à [cells] - 1), puis les toucher. */
data class MemoryGrid(val lit: Set<Int>, val columns: Int = 3, val cells: Int = 9) : Puzzle {
    override val kind get() = PuzzleKind.MEMORY

    /** Faux dès qu'une case éteinte est touchée. */
    fun isCorrectTap(cell: Int): Boolean = cell in lit
    fun isComplete(tapped: Set<Int>): Boolean = tapped == lit
}

/** Nombres dans l'ordre : toucher 1, 2, 3… jusqu'à [count], disposés selon [layout]. */
data class NumberOrder(val layout: List<Int>) : Puzzle {
    override val kind get() = PuzzleKind.NUMBER_ORDER
    val count: Int get() = layout.size

    /** Le nombre touché est-il celui attendu après [done] bons appuis ? */
    fun isCorrectTap(done: Int, tapped: Int): Boolean = tapped == done + 1
}

/** Mot mélangé : reconstituer [word] avec ses [letters] mélangées. */
data class Anagram(val word: String, val letters: List<Char>) : Puzzle {
    override val kind get() = PuzzleKind.ANAGRAM

    fun check(input: String): Boolean = input.equals(word, ignoreCase = true)
}

/** Tire des casse-têtes au hasard. [random] est injectable pour des tests reproductibles. */
class PuzzleFactory(private val random: Random = Random.Default) {

    fun create(kind: PuzzleKind): Puzzle = when (kind) {
        PuzzleKind.ARITHMETIC -> arithmetic()
        PuzzleKind.SEQUENCE -> sequence()
        PuzzleKind.MEMORY -> memory()
        PuzzleKind.NUMBER_ORDER -> numberOrder()
        PuzzleKind.ANAGRAM -> anagram()
    }

    /** Une série : [count] casse-têtes de types tous différents, dans un ordre aléatoire. */
    fun series(count: Int = SERIES_SIZE): List<Puzzle> =
        PuzzleKind.entries.shuffled(random).take(count).map(::create)

    fun arithmetic(): Arithmetic = when (Arithmetic.Op.entries.random(random)) {
        Arithmetic.Op.PLUS -> Arithmetic(random.nextInt(12, 90), Arithmetic.Op.PLUS, random.nextInt(12, 90))
        Arithmetic.Op.MINUS -> {
            val a = random.nextInt(31, 100)
            Arithmetic(a, Arithmetic.Op.MINUS, random.nextInt(11, a - 5))
        }
        Arithmetic.Op.TIMES -> Arithmetic(random.nextInt(3, 13), Arithmetic.Op.TIMES, random.nextInt(3, 10))
    }

    fun sequence(): NumberSequence {
        val all: List<Int> = when (random.nextInt(4)) {
            // +k
            0 -> { val s = random.nextInt(1, 21); val k = random.nextInt(2, 10); List(5) { s + it * k } }
            // ×2 ou ×3
            1 -> { val s = random.nextInt(1, 6); val k = random.nextInt(2, 4); List(5) { i -> (0 until i).fold(s) { v, _ -> v * k } } }
            // carrés
            2 -> { val s = random.nextInt(1, 7); List(5) { (s + it) * (s + it) } }
            // chaque terme est la somme des deux précédents
            else -> {
                val l = mutableListOf(random.nextInt(1, 6), random.nextInt(1, 6))
                repeat(3) { l += l[l.size - 1] + l[l.size - 2] }
                l
            }
        }
        val answer = all.last()
        val terms = all.dropLast(1)
        val step = (answer - terms.last()).coerceAtLeast(1)
        val candidates = linkedSetOf(
            answer + 1, answer - 1, answer + 2, answer - 2,
            terms.last() + step / 2 + 1, answer + step, terms.last() * 2, answer + 10, answer - 10,
        ).filter { it > 0 && it != answer }.shuffled(random)
        val options = (candidates.take(3) + answer).shuffled(random)
        return NumberSequence(terms, answer, options)
    }

    fun memory(lit: Int = MEMORY_LIT): MemoryGrid = MemoryGrid((0 until 9).shuffled(random).take(lit).toSet())

    fun numberOrder(count: Int = ORDER_COUNT): NumberOrder = NumberOrder((1..count).shuffled(random))

    fun anagram(): Anagram {
        val word = WORDS.random(random)
        var letters = word.toList()
        while (String(letters.toCharArray()) == word) letters = word.toList().shuffled(random)
        return Anagram(word, letters)
    }

    companion object {
        const val SERIES_SIZE = 3
        const val MEMORY_LIT = 4
        const val ORDER_COUNT = 12
        /** Mots courts sans accent (le clavier de lettres n'en a pas). */
        val WORDS = listOf(
            "RESPIRE", "CALME", "JARDIN", "NUAGE", "SOLEIL", "CHEMIN", "VOYAGE", "LIVRE",
            "MUSIQUE", "BALADE", "PLAGE", "ORANGE", "CERISE", "TORTUE", "LAPIN", "FROMAGE",
            "BOUGIE", "CITRON", "POMME", "MONTAGNE", "SAPIN", "BATEAU", "PLUIE", "LUNDI",
        )
    }
}
