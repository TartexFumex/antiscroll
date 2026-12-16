package app.antiscroll.core.puzzle

/**
 * Carte du monde embarquée (assets/world.txt), tirée de Natural Earth 1:110m (domaine public)
 * en projection Natural Earth, Antarctique retirée. Coordonnées entières, [width] × [height].
 *
 * Format : une ligne d'en-tête « largeur hauteur », puis une ligne par pays
 * « code;cx;cy;rayon;x,y x,y …|x,y … » (anneaux séparés par « | »). Le code « -- » marque
 * une terre sans pays retenu (dessinée sans pouvoir être demandée).
 */
class WorldMap(val width: Int, val height: Int, val shapes: List<Shape>) {
    /** [cx], [cy] : centre de la plus grande île du pays ; [radius] : sa demi-taille. */
    class Shape(val code: String, val cx: Int, val cy: Int, val radius: Int, val rings: List<IntArray>)

    private val byCode = shapes.filter { it.code != "--" }.associateBy { it.code }

    fun shape(code: String): Shape? = byCode[code]

    /**
     * Zone à afficher pour [code] : toute la carte si le pays est assez grand pour se voir,
     * sinon un zoom centré sur lui. Renvoie (gauche, haut, largeur) ; la hauteur suit les proportions.
     */
    fun viewport(code: String): Triple<Float, Float, Float> {
        val s = byCode[code] ?: return Triple(0f, 0f, width.toFloat())
        if (s.radius >= ZOOM_BELOW_RADIUS) return Triple(0f, 0f, width.toFloat())
        // Plus le pays est petit, plus on zoome (de 40 % à 20 % de la largeur du monde).
        val w = width * (s.radius * 0.03f).coerceIn(MIN_ZOOM_FRACTION, ZOOM_FRACTION)
        val h = w * height / width
        val left = (s.cx - w / 2).coerceIn(0f, width - w)
        val top = (s.cy - h / 2).coerceIn(0f, height - h)
        return Triple(left, top, w)
    }

    companion object {
        /** En dessous de ce rayon (unités de carte), le pays est trop petit : on zoome. */
        const val ZOOM_BELOW_RADIUS = 14
        /** Part de la largeur du monde montrée en zoom. */
        const val ZOOM_FRACTION = 0.4f
        const val MIN_ZOOM_FRACTION = 0.2f

        fun parse(text: String): WorldMap {
            val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
            val (w, h) = lines.first().trim().split(' ').map(String::toInt)
            val shapes = lines.drop(1).map { line ->
                val f = line.split(';')
                Shape(
                    code = f[0], cx = f[1].toInt(), cy = f[2].toInt(), radius = f[3].toInt(),
                    rings = f[4].split('|').map { ring ->
                        ring.split(' ').flatMap { it.split(',') }.map(String::toInt).toIntArray()
                    },
                )
            }
            return WorldMap(w, h, shapes)
        }
    }
}
