package fr.xpert.guitar.practice

import fr.xpert.guitar.audio.Drum

/** Un coup de batterie : pas dans la mesure, élément, accent. */
data class DrumHit(val step: Int, val drum: Drum, val accent: Boolean = false)

/**
 * Rythme de batterie d'une mesure, une ligne par élément, un caractère par pas :
 * « x » = coup, « X » = coup accentué, « . » = rien. Pour la ligne des cymbales,
 * « x »/« X » = charleston, « r » = ride, « f » = charleston au pied.
 */
fun drums(stepsPerBeat: Int, kick: String, snare: String, cymbals: String, beatsPerBar: Int = 4): List<DrumHit> {
    val n = stepsPerBeat * beatsPerBar
    require(kick.length == n && snare.length == n && cymbals.length == n) { "Batterie de longueur invalide : $kick / $snare / $cymbals" }
    val hits = ArrayList<DrumHit>()
    for (i in 0 until n) {
        when (kick[i]) { 'x' -> hits.add(DrumHit(i, Drum.KICK)); 'X' -> hits.add(DrumHit(i, Drum.KICK, true)); '.' -> {}; else -> error("kick : ${kick[i]}") }
        when (snare[i]) { 'x' -> hits.add(DrumHit(i, Drum.SNARE)); 'X' -> hits.add(DrumHit(i, Drum.SNARE, true)); '.' -> {}; else -> error("snare : ${snare[i]}") }
        when (cymbals[i]) {
            'x' -> hits.add(DrumHit(i, Drum.HAT)); 'X' -> hits.add(DrumHit(i, Drum.HAT, true))
            'r' -> hits.add(DrumHit(i, Drum.RIDE)); 'R' -> hits.add(DrumHit(i, Drum.RIDE, true))
            'f' -> hits.add(DrumHit(i, Drum.HAT_FOOT)); '.' -> {}
            else -> error("cymbales : ${cymbals[i]}")
        }
    }
    return hits
}

/** Une note de basse : pas, intervalle en demi-tons au-dessus de la fondamentale de l'accord. */
data class BassNote(val step: Int, val interval: Int)

/**
 * Ligne de basse d'une mesure, un jeton par pas : un nombre = demi-tons au-dessus de la fondamentale
 * de l'accord en cours (0 fondamentale, 7 quinte, 12 octave…), « . » = rien.
 * Sur un accord mineur, la tierce majeure (4) devient mineure (3).
 */
fun bass(spec: String): List<BassNote> = spec.trim().split(Regex("\\s+")).mapIndexedNotNull { i, t ->
    if (t == ".") null else BassNote(i, t.toInt())
}

/** Un style d'accompagnement : batterie, basse et guitare rythmique, sur une mesure. */
data class BackingStyle(
    val id: String,
    val name: String,
    val beatsPerBar: Int,
    val stepsPerBeat: Int,
    val drums: List<DrumHit>,
    val bass: List<BassNote>,
    /** Rythmique de la guitare d'accompagnement (même découpage), ou null. */
    val comp: Rhythm?,
    /** Volume de la guitare d'accompagnement. */
    val compGain: Float = 0.45f,
) {
    val stepsPerBar get() = beatsPerBar * stepsPerBeat
}

/** Un morceau d'accompagnement : un style, une grille d'accords, un tempo et la gamme conseillée. */
data class BackingTrack(
    val id: String,
    val title: String,
    val style: BackingStyle,
    val chords: List<Slot>,
    val bpm: Int,
    val scaleId: String,
    val description: String,
    val minBpm: Int = 50,
    val maxBpm: Int = 140,
) {
    val gridBars: Int get() = chords.sumOf { it.bars }

    fun slotAt(bar: Int): Slot {
        var b = ((bar % gridBars) + gridBars) % gridBars
        for (s in chords) {
            if (b < s.bars) return s
            b -= s.bars
        }
        return chords.last()
    }
}

/**
 * Les accompagnements (« backing tracks ») de l'appli. Ils sont générés en direct :
 * batterie (vrais échantillons CC0 de Versilian Studios), basse et guitare rythmique
 * (échantillons CC0 de Karoryfer). Rien n'est téléchargé, tout se joue à n'importe quel tempo.
 */
object Backings {
    val SHUFFLE = BackingStyle(
        "shuffle", "Blues shuffle", 4, 3,
        drums(3, "x.....x.....", "...X.....X..", "x.xx.xx.xx.x"),
        bass("0 . 4 7 . 9 10 . 9 7 . 4"),
        rhythm(3, "D.uD.uD.uD.u", accents = ">..>..>..>.."),
        compGain = 0.32f,
    )
    val SLOW_BLUES = BackingStyle(
        "slow-blues", "Blues lent", 4, 3,
        drums(3, "x.....x..x..", "...X.....X..", "rrrrrrrrrrrr"),
        bass("0 . . 4 . . 7 . . 10 . 7"),
        rhythm(3, "D.....D....."),
        compGain = 0.38f,
    )
    val ROCK = BackingStyle(
        "rock", "Rock", 4, 2,
        drums(2, "x...x.x.", "..X...X.", "xxxxxxxx"),
        bass("0 0 0 0 0 0 0 0"),
        rhythm(2, "dddddddd"),
        compGain = 0.4f,
    )
    val POP = BackingStyle(
        "pop", "Pop", 4, 2,
        drums(2, "x..x.x..", "..X...X.", "xxxxxxxx"),
        bass("0 . . 0 7 . 0 ."),
        rhythm(2, "D.DU.UDU"),
        compGain = 0.36f,
    )
    val BALLAD = BackingStyle(
        "ballade", "Ballade", 4, 2,
        drums(2, "x....x..", "..x...x.", "r.r.r.r."),
        bass("0 . . . 7 . . 12"),
        rhythm(2, "D...D.U."),
        compGain = 0.4f,
    )
    val FUNK = BackingStyle(
        "funk", "Funk", 4, 4,
        drums(4, "x..x......x..x..", "....X.......X...", "xxxxXxxxxxxxXxxx"),
        bass("0 . . 12 . . 0 . . . 10 . 0 . 7 ."),
        rhythm(4, "DuduDuduDuduDudu", accents = "....>.>.....>.>."),
        compGain = 0.3f,
    )

    val all: List<BackingTrack> = listOf(
        BackingTrack(
            "rock-mi", "Rock en Mi mineur", ROCK, grid("Em:2 C D"), 100, "penta-mi-0",
            "Un rock droit en croches. Improvise avec la pentatonique de Mi en position ouverte.",
            minBpm = 70, maxBpm = 140,
        ),
        BackingTrack(
            "pop-sol", "Pop en Sol", POP, grid("G D Em C"), 92, "penta-sol-maj-0",
            "La grille pop la plus connue. Pentatonique majeure de Sol : mêmes notes que Mi mineur, mais on vise le Sol.",
            minBpm = 60, maxBpm = 130,
        ),
        BackingTrack(
            "ballade-lam", "Ballade en La mineur", BALLAD, grid("Am F C G"), 70, "penta-la-5",
            "Lent et aéré : parfait pour les bends et le vibrato. Pentatonique de La en 5e case.",
            minBpm = 50, maxBpm = 100,
        ),
        BackingTrack(
            "blues-la", "Blues shuffle en La", SHUFFLE, grid("A7:4 D7:2 A7:2 E7 D7 A7 E7"), 84, "blues-la-5",
            "La grille de blues en 12 mesures, avec le balancement shuffle. Gamme blues de La en 5e case.",
            minBpm = 60, maxBpm = 130,
        ),
        BackingTrack(
            "blues-mi-lent", "Blues lent en Mi", SLOW_BLUES, grid("E7:4 A7:2 E7:2 B7 A7 E7 B7"), 58, "blues-mi-0",
            "Un blues lent en 12/8 : prends ton temps, chaque note doit chanter. Gamme blues de Mi en position ouverte.",
            minBpm = 45, maxBpm = 80,
        ),
        BackingTrack(
            "funk-mi", "Funk en Mi", FUNK, grid("E7:2 A7:2"), 92, "penta-mi-0",
            "Deux accords, beaucoup de groove. Des notes courtes et percussives de la pentatonique de Mi.",
            minBpm = 70, maxBpm = 115,
        ),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }
}
