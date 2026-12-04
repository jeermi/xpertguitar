package fr.xpert.guitar.practice

import fr.xpert.guitar.audio.NoteMatcher
import fr.xpert.guitar.audio.PitchSample
import fr.xpert.guitar.music.Notes
import fr.xpert.guitar.music.TabNote
import fr.xpert.guitar.music.Tech
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/** Une note de tablature attendue, placée dans le temps (frames audio). */
class NoteEvent(val frame: Long, val endFrame: Long, val note: TabNote, val prev: TabNote?) {
    @Volatile var result: Judgement? = null
    @Volatile var deltaMs: Int = 0
    /** Note entendue à la place (fausse note), ou null. */
    @Volatile var heard: Int? = null
}

/** Résultat du jugement d'une note. */
class NoteResult(val judgement: Judgement, val deltaMs: Int, val heard: Int?)

/** Bilan d'une séance en tablature. */
class NoteStats {
    var perfect = 0; var early = 0; var late = 0; var missed = 0

    val judged get() = perfect + early + late + missed
    val notesOk get() = perfect + early + late
    private var sumDelta = 0L
    private var nDelta = 0

    fun record(r: NoteResult) {
        when (r.judgement) {
            Judgement.PERFECT -> perfect++
            Judgement.EARLY -> early++
            Judgement.LATE -> late++
            else -> missed++
        }
        if (r.judgement == Judgement.EARLY || r.judgement == Judgement.LATE || r.judgement == Judgement.PERFECT) {
            sumDelta += r.deltaMs; nDelta++
        }
    }

    /** Notes justes en %. */
    val noteAccuracy: Int get() = if (judged == 0) 0 else notesOk * 100 / judged

    /** Note globale : juste et en place = 1, juste mais décalée = 0,5, fausse ou ratée = 0. */
    val accuracy: Int get() = if (judged == 0) 0 else ((perfect + 0.5 * (early + late)) * 100.0 / judged).toInt()

    val meanDeltaMs: Int get() = if (nDelta == 0) 0 else (sumDelta / nDelta).toInt()
}

/**
 * Jugement d'une note seule, au micro. Pur Kotlin.
 *
 * Justesse : la bonne hauteur doit être entendue pendant la note (NoteMatcher).
 * Placement : l'attaque du médiator entendue la plus proche (si on peut se fier aux attaques,
 * c'est-à-dire sans batterie dans le haut-parleur), sinon le moment où la bonne hauteur
 * apparaît, moins le temps que met le détecteur à la reconnaître.
 * Les notes liées (hammer-on, pull-off, slide, relâché) ne sont jugées que sur la justesse.
 */
object NoteJudge {
    /** Retard moyen du détecteur de hauteur après l'attaque (fenêtre de 43 ms), mesuré sur les échantillons. */
    const val PITCH_LATENCY_NS = 30_000_000L
    const val PERFECT_MS = 50
    /** Marge avant le début de la note (une note jouée un peu en avance reste comptée). */
    const val BEFORE_NS = 120_000_000L
    /** On ignore le tout début d'une note liée (la note précédente sonne encore). */
    const val ONSET_WINDOW_NS = 140_000_000L
    /** Début de la fenêtre où la note doit dominer : après la fin de la note précédente et le temps de détection. */
    const val DOMINANCE_SKIP_NS = 20_000_000L

    fun judge(
        note: TabNote,
        startNs: Long,
        endNs: Long,
        samples: List<PitchSample>,
        onsets: List<Long>?,
        tuning: Double = 0.0,
        /** Note précédente (MIDI) : si c'est la même, sa hauteur ne dit rien du moment de l'attaque. */
        prevTarget: Int? = null,
    ): NoteResult {
        val from = startNs - BEFORE_NS
        val to = endNs + 60_000_000L
        val inWindow = samples.filter { it.atNanos in from..to }
        val shortNote = endNs - startNs < 160_000_000L
        val v = NoteMatcher.judge(inWindow, note.targetMidi, tuning, minHits = if (shortNote) 1 else 2)
        if (!v.ok) return NoteResult(Judgement.MISS, 0, v.heard?.takeIf { it != note.targetMidi })
        // La bonne note doit dominer pendant la note elle-même, pas seulement traîner en fin de note
        // précédente (sinon un doigt une case trop loin passerait en montant une gamme chromatique).
        if (note.tech == Tech.PICK || note.tech == Tech.HAMMER || note.tech == Tech.PULL) {
            val core = inWindow.filter { it.atNanos >= startNs + DOMINANCE_SKIP_NS && it.atNanos <= endNs + 60_000_000L }
            val target = NoteMatcher.judge(core, note.targetMidi, tuning, minHits = 1)
            val other = core.filter { it.clarity >= 0.6 }
                .map { Math.round(it.midi - tuning).toInt() }
                .filter { Notes.pc(it) != Notes.pc(note.targetMidi) }
                .groupingBy { it }.eachCount().maxByOrNull { it.value }
            val hits = core.count { it.clarity >= 0.6 && Notes.pc(Math.round(it.midi - tuning).toInt()) == Notes.pc(note.targetMidi) &&
                kotlin.math.abs((it.midi - tuning) - Math.round(it.midi - tuning)) <= NoteMatcher.TOLERANCE }
            if (!target.ok || (other != null && hits < other.value)) {
                return NoteResult(Judgement.MISS, 0, other?.key ?: v.heard)
            }
        }
        if (!note.tech.picked) return NoteResult(Judgement.PERFECT, 0, null)
        var delta: Long? = null
        if (onsets != null) {
            delta = onsets.map { it - startNs }.filter { abs(it) <= ONSET_WINDOW_NS }.minByOrNull { abs(it) }
        }
        if (delta == null && prevTarget != null && Notes.pc(prevTarget) == Notes.pc(note.targetMidi)) {
            return NoteResult(Judgement.PERFECT, 0, null)
        }
        if (delta == null) {
            // Pour un bend, la note visée arrive après la montée : on se fie à la note de départ.
            val firstAny = if (note.tech == Tech.BEND) {
                NoteMatcher.judge(inWindow, note.fretMidi, tuning, minHits = 1).firstHitNanos.takeIf { it > 0 } ?: v.firstHitNanos
            } else v.firstHitNanos
            delta = firstAny - PITCH_LATENCY_NS - startNs
        }
        val ms = (delta / 1_000_000L).toInt()
        val j = when {
            abs(ms) <= PERFECT_MS -> Judgement.PERFECT
            ms < 0 -> Judgement.EARLY
            else -> Judgement.LATE
        }
        return NoteResult(j, ms, null)
    }

    /**
     * Variation de hauteur (demi-tons) au cours d'une note, pour la jouer avec les échantillons :
     * montée d'un bend, relâché, glissé case par case d'un slide, vibrato. null = note fixe.
     */
    fun pitchCurve(note: TabNote, prev: TabNote?): ((Double) -> Double)? {
        val vib: (Double) -> Double = if (note.vibrato) {
            { t -> if (t < 0.15) 0.0 else 0.3 * minOf(1.0, (t - 0.15) / 0.15) * sin(2 * PI * 5.5 * (t - 0.15)) }
        } else {
            { 0.0 }
        }
        return when (note.tech) {
            Tech.BEND -> { t ->
                val b = note.bend.toDouble()
                val up = when {
                    t < 0.06 -> 0.0
                    t < 0.2 -> b * (t - 0.06) / 0.14
                    else -> b
                }
                up + if (t > 0.3) vib(t - 0.15) else 0.0
            }
            Tech.RELEASE -> { t ->
                val b = note.bend.toDouble()
                when {
                    t < 0.04 -> b
                    t < 0.18 -> b * (1 - (t - 0.04) / 0.14)
                    else -> 0.0
                } + vib(t)
            }
            Tech.SLIDE_UP, Tech.SLIDE_DOWN -> {
                val d = ((prev?.fret ?: note.fret) - note.fret).toDouble()
                if (d == 0.0) null else { t ->
                    val crossed = floor(t / 0.03)
                    val left = maxOf(0.0, abs(d) - crossed)
                    Math.signum(d) * left + vib(t)
                }
            }
            else -> if (note.vibrato) vib else null
        }
    }
}
