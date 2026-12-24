package app.antiscroll.core.puzzle

import kotlin.random.Random

/** Les casse-têtes du mode jeu. */
enum class PuzzleKind(val title: String) {
    ARITHMETIC("Calcul mental"),
    SEQUENCE("Suite logique"),
    MEMORY("Mémoire de cases"),
    NUMBER_ORDER("Nombres dans l'ordre"),
    ANAGRAM("Mot mélangé"),
    FLAGS("Pays et drapeaux"),
    WORLD_MAP("Planisphère"),
    CAPITALS("Capitales"),
    CHRONOLOGY("Chronologie"),
    STROOP("Stroop des couleurs"),
    GREEN_LIGHT("Feu vert"),
    ;

    companion object {
        val ALL: Set<PuzzleKind> = entries.toSet()
    }
}

/** Un casse-tête tiré au hasard. Pur Kotlin : la génération et la vérification sont testées sans téléphone. */
sealed interface Puzzle {
    val kind: PuzzleKind
}

/**
 * Calcul mental : « a op b », ou « a op b op2 c » (Extrême), réponse tapée au pavé numérique.
 * La multiplication passe avant l'addition et la soustraction, comme à l'école.
 */
data class Arithmetic(val a: Int, val op: Op, val b: Int, val op2: Op? = null, val c: Int = 0) : Puzzle {
    enum class Op(val symbol: String) {
        PLUS("+"), MINUS("−"), TIMES("×");

        fun apply(x: Int, y: Int) = when (this) {
            PLUS -> x + y
            MINUS -> x - y
            TIMES -> x * y
        }
    }

    override val kind get() = PuzzleKind.ARITHMETIC
    val answer: Int get() = when {
        op2 == null -> op.apply(a, b)
        op2 == Op.TIMES && op != Op.TIMES -> op.apply(a, b * c)
        else -> op2.apply(op.apply(a, b), c)
    }
    val question: String get() = "$a ${op.symbol} $b" + (op2?.let { " ${it.symbol} $c" } ?: "")

    fun check(input: String): Boolean = input.trim().toIntOrNull() == answer
}

/**
 * Suite logique : trouver le terme suivant parmi quatre [options],
 * ou au pavé numérique quand [options] est vide (Difficile, Extrême).
 */
data class NumberSequence(val terms: List<Int>, val answer: Int, val options: List<Int>) : Puzzle {
    override val kind get() = PuzzleKind.SEQUENCE
    val freeInput: Boolean get() = options.isEmpty()

    fun check(choice: Int): Boolean = choice == answer
    fun check(input: String): Boolean = input.trim().toIntOrNull() == answer
}

/** Mémoire de cases : retenir les cases allumées ([lit], indices de 0 à [cells] - 1), puis les toucher. */
data class MemoryGrid(val lit: Set<Int>, val columns: Int = 3, val cells: Int = 9) : Puzzle {
    override val kind get() = PuzzleKind.MEMORY

    /** Faux dès qu'une case éteinte est touchée. */
    fun isCorrectTap(cell: Int): Boolean = cell in lit
    fun isComplete(tapped: Set<Int>): Boolean = tapped == lit
}

/**
 * Nombres dans l'ordre : toucher les étiquettes dans l'ordre de [order] (1, 2, 3… ; en Extrême
 * 1, A, 2, B…), disposées selon [layout].
 */
data class NumberOrder(val order: List<String>, val layout: List<String>) : Puzzle {
    /** Nombres de 1 à n disposés selon [layout]. */
    constructor(layout: List<Int>) : this((1..layout.size).map { it.toString() }, layout.map { it.toString() })

    override val kind get() = PuzzleKind.NUMBER_ORDER
    val count: Int get() = order.size

    /** L'étiquette touchée est-elle celle attendue après [done] bons appuis ? */
    fun isCorrectTap(done: Int, tapped: String): Boolean = order.getOrNull(done) == tapped
}

/** Mot mélangé : reconstituer [word] avec ses [letters] mélangées. */
data class Anagram(val word: String, val letters: List<Char>) : Puzzle {
    override val kind get() = PuzzleKind.ANAGRAM

    fun check(input: String): Boolean = input.equals(word, ignoreCase = true)
}

/**
 * Pays et drapeaux : relier chaque pays de [countries] (colonne de gauche) à son drapeau,
 * les drapeaux étant mélangés dans l'ordre de [flags] (colonne de droite).
 */
data class FlagMatch(val countries: List<Country>, val flags: List<Country>) : Puzzle {
    override val kind get() = PuzzleKind.FLAGS
    val size: Int get() = countries.size

    fun isMatch(country: Country, flag: Country): Boolean = country.code == flag.code
}

/**
 * Planisphère : un pays est en surbrillance, retrouver son nom parmi des propositions.
 * Il faut réussir toutes les [rounds] d'affilée : une erreur relance la série.
 */
data class WorldMapQuiz(val rounds: List<MapRound>) : Puzzle {
    override val kind get() = PuzzleKind.WORLD_MAP
    val streak: Int get() = rounds.size
}

/** Une manche du planisphère : [target] en surbrillance, [options] proposés (dont [target]). */
data class MapRound(val target: Country, val options: List<Country>) {
    fun check(choice: Country): Boolean = choice.code == target.code
}

/**
 * Capitales : un pays s'affiche, choisir sa capitale parmi les propositions.
 * Il faut réussir toutes les [rounds] d'affilée : une erreur relance la série.
 */
data class CapitalQuiz(val rounds: List<CapitalRound>) : Puzzle {
    override val kind get() = PuzzleKind.CAPITALS
    val streak: Int get() = rounds.size
}

/** Une manche des Capitales : la capitale de [country] parmi celles de [options] (dont [country]). */
data class CapitalRound(val country: Country, val options: List<Country>) {
    fun check(choice: Country): Boolean = choice.code == country.code
}

/** Chronologie : toucher les [events] du plus ancien au plus récent ; [layout] est l'ordre affiché. */
data class Chronology(val layout: List<HistoricEvent>) : Puzzle {
    override val kind get() = PuzzleKind.CHRONOLOGY
    val order: List<HistoricEvent> get() = layout.sortedBy { it.year }
    val count: Int get() = layout.size

    /** L'événement touché est-il le bon après [done] bons appuis ? */
    fun isCorrectTap(done: Int, tapped: HistoricEvent): Boolean = order.getOrNull(done) == tapped
}

/** Couleurs du Stroop : le mot affiché et sa teinte (ARGB). */
enum class Ink(val word: String, val argb: Long) {
    RED("ROUGE", 0xFFFF5A5F),
    BLUE("BLEU", 0xFF5B9BFF),
    GREEN("VERT", 0xFF4CD07D),
    YELLOW("JAUNE", 0xFFFFD84A),
    PURPLE("VIOLET", 0xFFC084FC),
    ORANGE("ORANGE", 0xFFFF9330),
}

/**
 * Stroop des couleurs : un nom de couleur écrit dans une autre encre ; toucher la couleur de
 * l'encre, pas le mot. Toutes les [rounds] d'affilée. [choices] : les boutons, dans leur ordre ;
 * [labelInks] : en Extrême, l'encre (trompeuse) du nom écrit sur chaque bouton.
 */
data class StroopQuiz(
    val rounds: List<StroopRound>,
    val choices: List<Ink>,
    val buttons: StroopButtons,
    val labelInks: List<Ink> = choices,
) : Puzzle {
    override val kind get() = PuzzleKind.STROOP
    val streak: Int get() = rounds.size
}

/** Une manche : le mot [word] écrit à l'encre [ink] (toujours différente du mot). */
data class StroopRound(val word: Ink, val ink: Ink) {
    fun check(choice: Ink): Boolean = choice == ink
}

/** Couleurs du Feu vert (ARGB). Le symbole double la couleur, pour les daltoniens. */
enum class Light(val label: String, val symbol: String, val argb: Long) {
    GREEN("Vert", "✓", 0xFF4CD07D),
    RED("Rouge", "✕", 0xFFFF5A5F),
    ORANGE("Orange", "!", 0xFFFF9330),
}

/** Un allumage du rond : gris pendant [delayMs], puis [light]. */
data class LightSignal(val light: Light, val delayMs: Long)

/**
 * Feu vert : toucher le rond moins de [windowMs] après qu'il passe au vert, et jamais quand il est
 * gris ou d'une autre couleur. Tous les [signals] d'affilée ; le dernier est toujours vert.
 */
data class GreenLight(val signals: List<LightSignal>, val windowMs: Long) : Puzzle {
    override val kind get() = PuzzleKind.GREEN_LIGHT
    val greens: Int get() = signals.count { it.light == Light.GREEN }
    /** Couleurs pièges de la partie, sans doublon. */
    val traps: List<Light> get() = Light.entries.filter { l -> l != Light.GREEN && signals.any { it.light == l } }
}

/** Tire des casse-têtes au hasard. [random] est injectable pour des tests reproductibles. */
class PuzzleFactory(
    private val random: Random = Random.Default,
    private val difficulty: Difficulty = Difficulty.EASY,
) {

    fun create(kind: PuzzleKind): Puzzle = when (kind) {
        PuzzleKind.ARITHMETIC -> arithmetic()
        PuzzleKind.SEQUENCE -> sequence()
        PuzzleKind.MEMORY -> memory()
        PuzzleKind.NUMBER_ORDER -> numberOrder()
        PuzzleKind.ANAGRAM -> anagram()
        PuzzleKind.FLAGS -> flagMatch()
        PuzzleKind.WORLD_MAP -> worldMap()
        PuzzleKind.CAPITALS -> capitals()
        PuzzleKind.CHRONOLOGY -> chronology()
        PuzzleKind.STROOP -> stroop()
        PuzzleKind.GREEN_LIGHT -> greenLight()
    }

    /**
     * Une série tirée parmi [kinds] (les jeux cochés dans les réglages), dans un ordre aléatoire.
     * Types tous différents tant qu'il y a assez de jeux cochés ; sinon les jeux reviennent,
     * sans jamais le même deux fois de suite (sauf s'il n'y en a qu'un).
     */
    fun series(count: Int = difficulty.seriesSize, kinds: Set<PuzzleKind> = PuzzleKind.ALL): List<Puzzle> {
        val pool = kinds.ifEmpty { PuzzleKind.ALL }.toList()
        val order = mutableListOf<PuzzleKind>()
        while (order.size < count) {
            val round = pool.shuffled(random).toMutableList()
            if (round.size > 1 && round.first() == order.lastOrNull()) round.add(round.removeAt(0))
            order += round
        }
        return order.take(count).map(::create)
    }

    fun arithmetic(): Arithmetic = when (difficulty) {
        Difficulty.EASY -> when (Arithmetic.Op.entries.random(random)) {
            Arithmetic.Op.PLUS -> Arithmetic(random.nextInt(12, 90), Arithmetic.Op.PLUS, random.nextInt(12, 90))
            Arithmetic.Op.MINUS -> {
                val a = random.nextInt(31, 100)
                Arithmetic(a, Arithmetic.Op.MINUS, random.nextInt(11, a - 5))
            }
            Arithmetic.Op.TIMES -> Arithmetic(random.nextInt(3, 13), Arithmetic.Op.TIMES, random.nextInt(3, 10))
        }
        // Trois chiffres, ou deux chiffres × un chiffre.
        Difficulty.HARD -> when (Arithmetic.Op.entries.random(random)) {
            Arithmetic.Op.PLUS -> Arithmetic(random.nextInt(120, 900), Arithmetic.Op.PLUS, random.nextInt(120, 900))
            Arithmetic.Op.MINUS -> {
                val a = random.nextInt(300, 1000)
                Arithmetic(a, Arithmetic.Op.MINUS, random.nextInt(110, a - 50))
            }
            Arithmetic.Op.TIMES -> Arithmetic(random.nextInt(13, 100), Arithmetic.Op.TIMES, random.nextInt(3, 10))
        }
        // Deux opérations, dont une multiplication.
        Difficulty.EXTREME -> {
            val x = random.nextInt(12, 40)
            val y = random.nextInt(3, 10)
            val z = random.nextInt(11, 100)
            when (random.nextInt(3)) {
                0 -> Arithmetic(x, Arithmetic.Op.TIMES, y, Arithmetic.Op.PLUS, z)
                1 -> Arithmetic(x, Arithmetic.Op.TIMES, y, Arithmetic.Op.MINUS, random.nextInt(11, x * y - 5))
                else -> Arithmetic(z, Arithmetic.Op.PLUS, x, Arithmetic.Op.TIMES, y)
            }
        }
    }

    fun sequence(): NumberSequence {
        val rules = if (difficulty == Difficulty.EASY) 4 else 6
        val all: List<Int> = when (random.nextInt(rules)) {
            // +k
            0 -> { val s = random.nextInt(1, 21); val k = random.nextInt(2, 10); List(5) { s + it * k } }
            // ×2 ou ×3
            1 -> { val s = random.nextInt(1, 6); val k = random.nextInt(2, 4); List(5) { i -> (0 until i).fold(s) { v, _ -> v * k } } }
            // carrés
            2 -> { val s = random.nextInt(1, 7); List(5) { (s + it) * (s + it) } }
            // chaque terme est la somme des deux précédents
            3 -> fibonacci(random.nextInt(1, 6), random.nextInt(1, 6), 5)
            // +a, +b, +a, +b… (Difficile, Extrême)
            4 -> {
                val a = random.nextInt(2, 10); val b = random.nextInt(2, 10)
                (0 until 5).runningFold(random.nextInt(1, 20)) { v, i -> v + if (i % 2 == 0) a else b }.take(6)
            }
            // ×2 + k (Difficile, Extrême)
            else -> { val k = random.nextInt(1, 4); (0 until 4).runningFold(random.nextInt(1, 6)) { v, _ -> v * 2 + k } }
        }
        val answer = all.last()
        val terms = all.dropLast(1)
        if (difficulty != Difficulty.EASY) return NumberSequence(terms, answer, options = emptyList())
        val step = (answer - terms.last()).coerceAtLeast(1)
        val candidates = linkedSetOf(
            answer + 1, answer - 1, answer + 2, answer - 2,
            terms.last() + step / 2 + 1, answer + step, terms.last() * 2, answer + 10, answer - 10,
        ).filter { it > 0 && it != answer }.shuffled(random)
        val options = (candidates.take(3) + answer).shuffled(random)
        return NumberSequence(terms, answer, options)
    }

    private fun fibonacci(a: Int, b: Int, n: Int): List<Int> {
        val l = mutableListOf(a, b)
        while (l.size < n) l += l[l.size - 1] + l[l.size - 2]
        return l
    }

    fun memory(): MemoryGrid {
        val cols = difficulty.memoryColumns
        return MemoryGrid((0 until cols * cols).shuffled(random).take(difficulty.memoryLit).toSet(), cols, cols * cols)
    }

    fun numberOrder(): NumberOrder = when (difficulty) {
        Difficulty.EASY -> NumberOrder((1..12).shuffled(random))
        Difficulty.HARD -> NumberOrder((1..20).shuffled(random))
        // 1, A, 2, B… jusqu'à 8, H.
        Difficulty.EXTREME -> {
            val order = (1..8).flatMap { listOf(it.toString(), ('A' + it - 1).toString()) }
            NumberOrder(order, order.shuffled(random))
        }
    }

    fun anagram(): Anagram {
        val word = wordsFor(difficulty).random(random)
        var letters = word.toList()
        while (String(letters.toCharArray()) == word) letters = word.toList().shuffled(random)
        return Anagram(word, letters)
    }

    /** Pays tirés parmi tous ([Countries.ALL]), chacun avec la même chance, quel que soit le niveau. */
    fun flagMatch(): FlagMatch {
        val picked = Countries.ALL.shuffled(random).take(difficulty.flagPairs)
        var flags = picked.shuffled(random)
        // Jamais déjà dans l'ordre : il faut chercher chaque drapeau.
        while (flags == picked) flags = picked.shuffled(random)
        return FlagMatch(picked, flags)
    }

    /**
     * Pays à trouver et propositions tirés parmi tous ([Countries.ALL]), chacun avec la même chance.
     * Le niveau ne change que le nombre de pays d'affilée et de propositions.
     */
    fun worldMap(): WorldMapQuiz {
        val targets = Countries.ALL.shuffled(random).take(difficulty.mapStreak)
        return WorldMapQuiz(
            targets.map { target ->
                val others = (Countries.ALL - target).shuffled(random).take(difficulty.mapOptions - 1)
                MapRound(target, (others + target).shuffled(random))
            },
        )
    }

    /**
     * Pays et propositions tirés parmi tous ([Countries.ALL]), chacun avec la même chance, quel que
     * soit le niveau (choix de Matthieu) : le niveau ne change que le nombre de pays et de propositions.
     */
    fun capitals(): CapitalQuiz {
        val targets = Countries.ALL.shuffled(random).take(difficulty.capitalStreak)
        return CapitalQuiz(
            targets.map { target ->
                val others = (Countries.ALL - target).shuffled(random).take(difficulty.capitalOptions - 1)
                CapitalRound(target, (others + target).shuffled(random))
            },
        )
    }

    /** Événements espacés d'au moins [Difficulty.chronologyGapYears], jamais présentés dans l'ordre. */
    fun chronology(): Chronology {
        val gap = difficulty.chronologyGapYears
        val picked = mutableListOf<HistoricEvent>()
        for (e in HistoricEvents.ALL.shuffled(random)) {
            if (picked.all { kotlin.math.abs(it.year - e.year) >= gap }) picked += e
            if (picked.size == difficulty.chronologyEvents) break
        }
        var layout = picked.toList()
        while (layout == picked.sortedBy { it.year }) layout = picked.shuffled(random)
        return Chronology(layout)
    }

    /** Couleurs et boutons du niveau ; le mot n'est jamais écrit dans sa propre couleur. */
    fun stroop(): StroopQuiz {
        val colors = Ink.entries.take(difficulty.stroopColors)
        val rounds = mutableListOf<StroopRound>()
        while (rounds.size < difficulty.stroopRounds) {
            val word = colors.random(random)
            val ink = (colors - word).random(random)
            // Jamais deux fois la même encre de suite : chaque manche demande un autre bouton.
            if (rounds.lastOrNull()?.ink != ink) rounds += StroopRound(word, ink)
        }
        val choices = colors.shuffled(random)
        val labelInks = if (difficulty.stroopButtons == StroopButtons.MISLEADING_NAMES) {
            // Chaque nom est écrit dans une autre couleur que la sienne.
            var inks = choices.shuffled(random)
            while (inks.indices.any { inks[it] == choices[it] }) inks = choices.shuffled(random)
            inks
        } else {
            choices
        }
        return StroopQuiz(rounds, choices, difficulty.stroopButtons, labelInks)
    }

    /** Verts et pièges mélangés, chacun après une attente au hasard ; finit par un vert (un piège final ne servirait à rien). */
    fun greenLight(): GreenLight {
        val lights = (List(difficulty.lightGreens - 1) { Light.GREEN } + difficulty.lightTraps).shuffled(random) + Light.GREEN
        val signals = lights.map { LightSignal(it, difficulty.lightDelayMs.random(random)) }
        return GreenLight(signals, difficulty.lightWindowMs)
    }

    companion object {
        const val SERIES_SIZE = 3
        const val MEMORY_LIT = 4
        const val ORDER_COUNT = 12
        /** 100 mots courants, sans accent (le clavier de lettres n'en a pas). Facile : 5 à 7 lettres.
         * Aucun n'a d'anagramme qui soit aussi un mot courant (sinon la réponse serait ambiguë). */
        val WORDS = listOf(
            "CALME", "JARDIN", "NUAGE", "SOLEIL", "CHEMIN", "LIVRE", "MUSIQUE", "BALADE", "PLAGE", "FROMAGE",
            "BOUGIE", "CITRON", "POMME", "BATEAU", "PLUIE", "LUNDI", "FENETRE", "CUISINE", "TABLE", "CHAISE",
            "GATEAU", "BONBON", "BANANE", "MELON", "SALADE", "CAROTTE", "TOMATE", "OIGNON", "OISEAU",
            "CHEVAL", "MOUTON", "COCHON", "VACHE", "BALEINE", "DAUPHIN", "GIRAFE", "ZEBRE", "TIGRE",
            "RIVIERE", "ETOILE", "PRAIRIE", "COLLINE", "VOLCAN", "DESERT", "HIVER", "AUTOMNE", "BALLON",
            "AVION", "FUSEE", "VOITURE", "ROBOT", "CRAYON", "STYLO", "GOMME", "ECOLE", "CHEMISE", "MANTEAU",
            "ECHARPE", "BONNET", "GANTS", "DOUCHE", "MIROIR", "TAPIS", "RIDEAU", "SOUPE", "BEURRE", "GAUFRE",
            "BISCUIT", "YAOURT", "MARDI", "JEUDI", "MATIN", "SOIREE", "SOURIRE", "AMITIE", "BONHEUR",
            "HORLOGE", "ARMOIRE", "THEATRE", "CHATEAU", "MUSEE", "VILLAGE", "TENNIS", "ORAGE", "HORIZON",
            "PAYSAGE", "FAMILLE", "COURAGE", "SILENCE", "LUMIERE", "PANIER", "FLEUR", "PIANO", "VIOLON",
            "GUITARE", "TAMBOUR", "CHANSON", "DANSE", "PANDA", "CHATON",
        )
        /** Difficile : 100 mots de 8 lettres. */
        val WORDS_HARD = listOf(
            "MONTAGNE", "DIMANCHE", "SOUCOUPE", "BOUSSOLE", "PAPILLON", "CHOCOLAT", "PANTALON", "ESCARGOT",
            "AVENTURE", "CARTABLE", "TABOURET", "CHAPEAUX", "GOURMAND", "CAMPAGNE", "MANDARIN", "PINGOUIN",
            "ELEPHANT", "HERISSON", "ECUREUIL", "BLAIREAU", "ABRICOTS", "BROCOLIS", "MYRTILLE", "TOBOGGAN",
            "VACANCES", "VOITURES", "SANDWICH", "BISCUITS", "ASSIETTE", "LUMIERES", "FAUTEUIL", "CHEMINEE",
            "FROMAGES", "DANSEUSE", "MUSICIEN", "PEINTURE", "AQUARIUM", "CREVETTE", "AUTRUCHE", "LEOPARDS",
            "PANTHERE", "MARMOTTE", "ABEILLES", "CHENILLE", "ARAIGNEE", "SCORPION", "VIOLETTE", "CERISIER",
            "TABLEAUX", "ALPHABET", "HISTOIRE", "SCIENCES", "SANDALES", "CEINTURE", "LUNETTES", "BRACELET",
            "AEROPORT", "VOYAGEUR", "PASSAGER", "POLICIER", "CHAPELLE", "FONTAINE", "MONUMENT", "PYRAMIDE",
            "QUARTIER", "TROTTOIR", "TRACTEUR", "PAQUEBOT", "PLONGEUR", "PATINAGE", "RAQUETTE", "FOOTBALL",
            "HANDBALL", "GYMNASTE", "MARATHON", "CHAMPION", "MEDAILLE", "VICTOIRE", "MERINGUE", "OMELETTE",
            "RAVIOLIS", "PASTEQUE", "RHUBARBE", "CANNELLE", "GUIMAUVE", "OREILLER", "TONNERRE", "LANTERNE",
            "FESTIVAL", "CARNAVAL", "SORCIERE", "MAGICIEN", "PORTRAIT", "CHANTEUR", "JEUNESSE", "PATIENCE",
            "HARMONIE", "SOURIANT", "CHAUSSON", "CHAMEAUX",
        )
        /** Extrême : 100 mots de 9 et 10 lettres. */
        val WORDS_EXTREME = listOf(
            "TELEPHONE", "KANGOUROU", "GRENOUILLE", "CROCODILE", "MOUSTIQUE", "COURGETTE", "CONCOMBRE",
            "FRAMBOISE", "BALANCOIRE", "PRINTEMPS", "CONFITURE", "TENDRESSE", "BOUTEILLE", "CASSEROLE",
            "FOURCHETTE", "SPECTACLE", "HIRONDELLE", "PERROQUET", "LIBELLULE", "COCCINELLE", "COQUELICOT",
            "JARDINIER", "TOURNEVIS", "CALENDRIER", "GRAMMAIRE", "GEOGRAPHIE", "ACCORDEON", "HARMONICA",
            "CLARINETTE", "SAXOPHONE", "XYLOPHONE", "MICROPHONE", "TELEVISION", "RADIATEUR", "ASPIRATEUR",
            "BAIGNOIRE", "DENTIFRICE", "SHAMPOOING", "PANTOUFLE", "CHAUSSURE", "BICYCLETTE", "AMBULANCE",
            "INFIRMIER", "BOUCHERIE", "PHARMACIE", "LIBRAIRIE", "CATHEDRALE", "BOULEVARD", "CARREFOUR",
            "AUTOROUTE", "CROISIERE", "BADMINTON", "VAINQUEUR", "OLYMPIQUE", "TARTELETTE", "MADELEINE",
            "SPAGHETTI", "CITROUILLE", "AUBERGINE", "ARTICHAUT", "LENTILLES", "CLEMENTINE", "GROSEILLE",
            "COUVERTURE", "RANDONNEE", "AVALANCHE", "BROUILLARD", "TELESCOPE", "ASTRONAUTE", "SATELLITE",
            "GUIRLANDE", "PRINCESSE", "CHEVALIER", "AVENTURIER", "DETECTIVE", "INSPECTEUR", "CHANTEUSE",
            "ORCHESTRE", "PASSEPORT", "FRONTIERE", "DECOUVERTE", "PROMENADE", "EQUILIBRE", "FORMIDABLE",
            "MAGNIFIQUE", "PARAPLUIE", "CROISSANT", "TOURNESOL", "BOULANGER", "MOUSTACHE", "CORNICHON",
            "PARACHUTE", "ORDINATEUR", "CHAMPIGNON", "COQUILLAGE", "LAMPADAIRE", "MARGUERITE", "TRAMPOLINE",
            "CHAUSSETTE", "TROMPETTE",
        )

        fun wordsFor(d: Difficulty) = when (d) {
            Difficulty.EASY -> WORDS
            Difficulty.HARD -> WORDS_HARD
            Difficulty.EXTREME -> WORDS_EXTREME
        }
    }
}
