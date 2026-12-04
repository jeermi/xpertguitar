package fr.xpert.guitar.music

/** Façon d'obtenir une note de la tablature. */
enum class Tech(val symbol: String, val nameFr: String) {
    PICK("", "note attaquée au médiator"),
    HAMMER("h", "hammer-on"),
    PULL("p", "pull-off"),
    SLIDE_UP("/", "slide vers l'aigu"),
    SLIDE_DOWN("\\", "slide vers le grave"),
    BEND("b", "bend"),
    RELEASE("r", "relâché de bend"),
    ;

    /** Vrai si la note est attaquée au médiator (les autres sont « liées » : main gauche seule). */
    val picked: Boolean get() = this == PICK || this == BEND
}

/**
 * Une note de tablature.
 * @param step position dans la phrase (en pas : croches, triolets ou doubles croches selon la phrase)
 * @param string corde 0..5, de la 6e (Mi grave) à la 1re (Mi aigu), comme les positions d'accords
 * @param bend demi-tons montés par le bend (1 = demi-ton, 2 = un ton), pour BEND et RELEASE
 * @param len durée en pas (jusqu'à la note suivante)
 */
data class TabNote(
    val step: Int,
    val string: Int,
    val fret: Int,
    val tech: Tech = Tech.PICK,
    val bend: Int = 0,
    val vibrato: Boolean = false,
    val len: Int = 1,
) {
    /** Note de la case appuyée. */
    val fretMidi: Int get() = Notes.STANDARD_TUNING[string] + fret

    /** Note qu'on doit entendre à la fin du geste (bend monté compris). */
    val targetMidi: Int get() = fretMidi + if (tech == Tech.BEND) bend else 0

    /** Numéro de corde des guitaristes : 1 = Mi aigu … 6 = Mi grave. */
    val stringNumber: Int get() = 6 - string

    /** Texte affiché dans la tablature : « 7 », « 7b », « 7~ ». */
    val label: String
        get() = buildString {
            append(fret)
            if (tech == Tech.BEND) append(if (bend == 1) "b½" else "b")
            if (tech == Tech.RELEASE) append("r")
            if (vibrato) append("~")
        }
}

/**
 * Une phrase en tablature, jouée en boucle.
 * @param stepsPerBeat 2 = croches, 3 = triolets (ou shuffle), 4 = doubles croches
 */
data class Phrase(val beatsPerBar: Int, val stepsPerBeat: Int, val totalSteps: Int, val notes: List<TabNote>) {
    val stepsPerBar: Int get() = beatsPerBar * stepsPerBeat
    val bars: Int get() = totalSteps / stepsPerBar
    val techniques: Set<Tech> get() = notes.map { it.tech }.toSet()
    val lowestFret: Int get() = notes.minOf { it.fret }
    val highestFret: Int get() = notes.maxOf { it.fret }
}

/**
 * Tablature écrite note par note, un jeton par pas, séparés par des espaces.
 *
 *  - « 3:7 » = 3e corde (Sol), 7e case. Les cordes se comptent comme les guitaristes : 1 = Mi aigu, 6 = Mi grave.
 *  - « - » = rien de nouveau sur ce pas (la note précédente continue de sonner).
 *  - suffixes : « h » hammer-on, « p » pull-off, « / » slide vers l'aigu, « \ » slide vers le grave,
 *    « b » bend d'un ton, « b1 » bend d'un demi-ton, « r » relâché d'un bend d'un ton, « ~ » vibrato
 *    (combinable : « 2:8b~ »).
 *  - « | » sépare les mesures (ignoré, mais la longueur de chaque mesure est vérifiée).
 */
fun tab(stepsPerBeat: Int, spec: String, beatsPerBar: Int = 4): Phrase {
    val stepsPerBar = stepsPerBeat * beatsPerBar
    val raw = spec.trim().split(Regex("\\s+"))
    // Vérifie la longueur de chaque mesure écrite entre des « | ».
    var inBar = 0
    for (t in raw) {
        if (t == "|") {
            require(inBar == stepsPerBar) { "Mesure de $inBar pas au lieu de $stepsPerBar : $spec" }
            inBar = 0
        } else inBar++
    }
    val tokens = raw.filter { it != "|" }
    require(tokens.isNotEmpty() && tokens.size % stepsPerBar == 0) { "Tablature de longueur invalide (${tokens.size} pas) : $spec" }
    val notes = ArrayList<TabNote>()
    tokens.forEachIndexed { step, t ->
        if (t == "-") return@forEachIndexed
        val m = Regex("""^([1-6]):(\d{1,2})(h|p|/|\\|b1|b|r)?(~)?$""").matchEntire(t) ?: error("Jeton inconnu « $t » dans $spec")
        val string = 6 - m.groupValues[1].toInt()
        val fret = m.groupValues[2].toInt()
        require(fret in 0..17) { "Case hors du manche : $t" }
        val (tech, bend) = when (m.groupValues[3]) {
            "h" -> Tech.HAMMER to 0
            "p" -> Tech.PULL to 0
            "/" -> Tech.SLIDE_UP to 0
            "\\" -> Tech.SLIDE_DOWN to 0
            "b" -> Tech.BEND to 2
            "b1" -> Tech.BEND to 1
            "r" -> Tech.RELEASE to 2
            else -> Tech.PICK to 0
        }
        notes.add(TabNote(step, string, fret, tech, bend, m.groupValues[4] == "~"))
    }
    require(notes.isNotEmpty()) { "Tablature sans note : $spec" }
    // Durée de chaque note : jusqu'à la suivante (la dernière va jusqu'au bout de la phrase).
    val withLen = notes.mapIndexed { i, n ->
        val end = notes.getOrNull(i + 1)?.step ?: tokens.size
        n.copy(len = end - n.step)
    }
    // Les notes liées doivent suivre une note sur la même corde, dans le bon sens.
    for (i in 1 until withLen.size) {
        val n = withLen[i]
        val p = withLen[i - 1]
        when (n.tech) {
            Tech.HAMMER -> require(p.string == n.string && n.fret > p.fret) { "Hammer-on impossible : $p → $n" }
            Tech.PULL -> require(p.string == n.string && n.fret < p.fret) { "Pull-off impossible : $p → $n" }
            Tech.SLIDE_UP -> require(p.string == n.string && n.fret > p.fret) { "Slide impossible : $p → $n" }
            Tech.SLIDE_DOWN -> require(p.string == n.string && n.fret < p.fret) { "Slide impossible : $p → $n" }
            Tech.RELEASE -> require(p.string == n.string && p.fret == n.fret && p.tech == Tech.BEND) { "Relâché sans bend : $p → $n" }
            else -> {}
        }
    }
    require(withLen.first().tech.picked) { "La première note doit être attaquée : $spec" }
    return Phrase(beatsPerBar, stepsPerBeat, tokens.size, withLen)
}
