package fr.xpert.guitar.music

/** Une position de gamme sur le manche (une « boîte »), pour improviser. */
data class ScaleBox(
    val id: String,
    val name: String,
    /** Fondamentale (classe de hauteur 0..11) : les notes de ce nom sont mises en avant. */
    val root: Int,
    /** Notes de la position : (corde 0..5 de la grave à l'aiguë, case). */
    val notes: List<Pair<Int, Int>>,
    val tip: String,
) {
    val minFret: Int get() = notes.minOf { it.second }
    val maxFret: Int get() = notes.maxOf { it.second }

    fun isRoot(string: Int, fret: Int) = Notes.pc(Notes.STANDARD_TUNING[string] + fret) == root

    /** Doigt conseillé : un doigt par case à partir de la plus basse (cordes à vide : aucun). */
    fun finger(fret: Int): Int {
        if (fret == 0) return 0
        val base = maxOf(1, minFret)
        return (fret - base + 1).coerceIn(1, 4)
    }

    val pitchClasses: Set<Int> get() = notes.map { Notes.pc(Notes.STANDARD_TUNING[it.first] + it.second) }.toSet()
}

/** Les gammes du parcours solo. */
object Scales {
    /** « 6:0,3 5:0,2 … » → liste (corde interne, case). */
    private fun box(spec: String): List<Pair<Int, Int>> = spec.trim().split(Regex("\\s+")).flatMap { tok ->
        val (s, frets) = tok.split(':')
        frets.split(',').map { (6 - s.toInt()) to it.toInt() }
    }

    val all: List<ScaleBox> = listOf(
        ScaleBox(
            "penta-mi-0", "Pentatonique mineure de Mi (cordes à vide)", 4,
            box("6:0,3 5:0,2 4:0,2 3:0,2 2:0,3 1:0,3"),
            "La plus simple : deux notes par corde, toutes les cordes à vide en font partie. Idéale sur les grilles en Mi mineur et en Sol.",
        ),
        ScaleBox(
            "blues-mi-0", "Gamme blues de Mi (cordes à vide)", 4,
            box("6:0,3 5:0,1,2 4:0,2 3:0,2,3 2:0,3 1:0,3"),
            "La pentatonique de Mi plus la « blue note » (Si bémol), qui donne le côté plaintif du blues. On passe dessus, on ne s'y arrête pas.",
        ),
        ScaleBox(
            "penta-sol-maj-0", "Pentatonique majeure de Sol (cordes à vide)", 7,
            box("6:0,3 5:0,2 4:0,2 3:0,2 2:0,3 1:0,3"),
            "Les mêmes notes que la pentatonique de Mi mineur, mais on tourne autour du Sol : un son joyeux, pop et country.",
        ),
        ScaleBox(
            "penta-la-5", "Pentatonique mineure de La (5e case)", 9,
            box("6:5,8 5:5,7 4:5,7 3:5,7 2:5,8 1:5,8"),
            "LA position de solo du rock et du blues. Index en 5e case, un doigt par case : l'index joue toutes les notes de la 5e case.",
        ),
        ScaleBox(
            "blues-la-5", "Gamme blues de La (5e case)", 9,
            box("6:5,8 5:5,6,7 4:5,7 3:5,7,8 2:5,8 1:5,8"),
            "La pentatonique de La plus la blue note (Mi bémol) en 6e case de la corde de La et en 8e case de la corde de Sol.",
        ),
    )

    fun get(id: String): ScaleBox = all.firstOrNull { it.id == id } ?: error("Gamme inconnue : $id")
}
