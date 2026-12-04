package fr.xpert.guitar.practice

import fr.xpert.guitar.audio.AudioEngine
import fr.xpert.guitar.audio.NoteStream
import fr.xpert.guitar.audio.Scheduler
import fr.xpert.guitar.audio.Sound
import fr.xpert.guitar.music.TabNote
import java.util.concurrent.CopyOnWriteArrayList

/** Retour affiché après chaque note jugée. */
class NoteFeedback(val event: NoteEvent, val atNanos: Long)

/**
 * Une séance en tablature : décompte d'une mesure, puis la phrase en boucle avec métronome,
 * accompagnement éventuel et tempo qui monte.
 *
 * Chaque note est jugée au micro (NoteJudge) : justesse d'après la hauteur entendue,
 * placement d'après l'attaque du médiator. Pendant que l'appli joue la batterie, les attaques
 * entendues ne sont plus fiables : le placement est alors déduit de l'arrivée de la note.
 * En mode « Écouter », l'appli joue la phrase elle-même avec les échantillons de guitare.
 */
class NoteSession(
    private val engine: AudioEngine,
    val exercise: Exercise,
    startBpm: Int,
    private val rampEnabled: Boolean,
    val demo: Boolean,
    private val metronome: Boolean,
    /** Accompagnement : en mode « Écouter », tout l'accompagnement ; sinon la batterie seule. */
    private val withBacking: Boolean,
    private val calibrationMs: Int,
    private val notes: NoteStream?,
    private val countInBars: Int = 1,
) : Scheduler {
    private val sr = engine.sampleRate
    val phrase = exercise.phrase ?: error("Exercice sans tablature")
    private val sounds = engine.sounds
    private val aheadFrames = (sr * 3.0).toLong()
    val track: BackingTrack? = exercise.backing?.let { Backings.byId(it) }
    private val backingBar = BackingBar(sounds)
    private val mix = BackingMix().apply {
        drums = withBacking
        bass = withBacking && demo
        guitar = withBacking && demo
    }
    /** Sans accompagnement prévu, la batterie suit un rythme rock simple. */
    private val drumOnly: BackingTrack? = if (track == null && withBacking) {
        val style = if (phrase.stepsPerBeat == 3) Backings.SHUFFLE else Backings.ROCK
        BackingTrack("drums", "Batterie", style, grid("E5"), 80, "penta-mi-0", "")
    } else null

    /** Les attaques entendues ne servent au placement que si l'appli ne joue pas de batterie. */
    val useOnsets: Boolean get() = !withBacking

    private var bpm = startBpm
    private var nextBarFrame = -1.0
    private var barIndex = 0
    private var barsSinceRamp = 0

    val events = CopyOnWriteArrayList<NoteEvent>()
    val barMarks = CopyOnWriteArrayList<BarMark>()
    /** Mesures jouées (hors décompte), pour afficher l'accord de l'accompagnement. */
    private val playMarks = CopyOnWriteArrayList<BackingMark>()
    val beatMarks = CopyOnWriteArrayList<BeatMark>()
    val stats = NoteStats()
    var maxBpmPlayed = startBpm
        private set
    val startedAtMillis = System.currentTimeMillis()
    @Volatile var lastFeedback: NoteFeedback? = null
        private set
    private val sustained = HashMap<String, Sound?>()

    init {
        // Prépare hors du thread audio les notes à hauteur variable (bends, slides, vibratos) et la basse.
        if (demo) phrase.notes.forEachIndexed { i, n -> soundFor(n, phrase.notes.getOrNull(i - 1) ?: phrase.notes.last()) }
        if (withBacking) for (r in 28..39) for (iv in listOf(0, 3, 4, 7, 9, 10, 12)) sounds.bass(r + iv)
    }

    private fun soundFor(n: TabNote, prev: TabNote?): Sound? {
        val curve = NoteJudge.pitchCurve(n, prev) ?: return sounds.note(n.fretMidi)
        val key = "${n.string}:${n.fret}:${n.tech}:${n.bend}:${n.vibrato}:${prev?.fret}:${n.len}:${phrase.stepsPerBeat}"
        return sustained.getOrPut(key) {
            // Durée fixe (tempo de départ + marge) : la note suivante coupe celle-ci de toute façon.
            val seconds = (n.len * 60.0 / exercise.startBpm / phrase.stepsPerBeat + 0.4).coerceAtMost(4.0)
            sounds.bent("lead-$key", n.fretMidi, seconds, curve)
        }
    }

    override fun fill(writeFrame: Long, untilFrame: Long, sink: (Long, Sound, Float, Int) -> Unit) {
        if (nextBarFrame < 0) {
            nextBarFrame = (writeFrame + sr / 4).toDouble()
            barIndex = -countInBars
        }
        val target = maxOf(untilFrame, writeFrame + aheadFrames)
        while (nextBarFrame < target) generateBar(sink)
    }

    private fun generateBar(sink: (Long, Sound, Float, Int) -> Unit) {
        val framesPerBeat = sr * 60.0 / bpm
        val stepFrames = framesPerBeat / phrase.stepsPerBeat
        val barStart = nextBarFrame
        val countIn = barIndex < 0
        barMarks.add(BarMark(barStart.toLong(), countIn, bpm))
        for (b in 0 until phrase.beatsPerBar) {
            val f = (barStart + b * framesPerBeat).toLong()
            if (metronome || countIn) {
                sink(f, if (b == 0) sounds.clickAccent else sounds.click, if (countIn) 0.9f else 0.5f, -1)
            }
            beatMarks.add(BeatMark(f, b + 1, countIn))
        }
        if (!countIn) {
            playMarks.add(BackingMark(barStart.toLong(), barIndex, bpm))
            (track ?: drumOnly)?.let { t -> backingBar.schedule(t, barIndex, barStart, framesPerBeat, mix, sink, firstBar = barIndex == 0) }
            val firstStep = (barIndex % phrase.bars) * phrase.stepsPerBar
            phrase.notes.forEachIndexed { i, n ->
                if (n.step < firstStep || n.step >= firstStep + phrase.stepsPerBar) return@forEachIndexed
                val f = (barStart + (n.step - firstStep) * stepFrames).toLong()
                val end = f + (n.len * stepFrames).toLong()
                val prev = if (i > 0) phrase.notes[i - 1] else phrase.notes.last()
                events.add(NoteEvent(f, end, n, prev))
                if (demo) {
                    val snd = soundFor(n, prev)
                    if (snd != null) sink(f, snd, if (n.tech.picked) 0.75f else 0.6f, LEAD_GROUP)
                    // Fin de phrase : on étouffe la dernière note avant la reprise.
                    if (i == phrase.notes.lastIndex && n.step + n.len >= phrase.totalSteps) {
                        sink(end - (stepFrames * 0.1).toLong(), sounds.silence, 0f, LEAD_GROUP)
                    }
                }
            }
        }
        nextBarFrame += phrase.beatsPerBar * framesPerBeat
        barIndex++
        if (barIndex > 0) barsSinceRamp++
        // Le tempo monte au début d'une reprise de la phrase.
        if (rampEnabled && barIndex > 0 && barIndex % phrase.bars == 0 && barsSinceRamp >= exercise.rampEveryBars &&
            bpm < exercise.targetBpm
        ) {
            bpm = minOf(bpm + exercise.rampStep, exercise.targetBpm)
            barsSinceRamp = 0
        }
    }

    fun frameNanos(frame: Long): Long = engine.frameToNanos(frame)

    fun currentBpm(nowNanos: Long): Int {
        var b = barMarks.firstOrNull()?.bpm ?: bpm
        for (m in barMarks) {
            if (engine.frameToNanos(m.frame) <= nowNanos) b = m.bpm else break
        }
        return b
    }

    fun countInBeat(nowNanos: Long): Int? {
        var current: BeatMark? = null
        for (m in beatMarks) {
            if (engine.frameToNanos(m.frame) <= nowNanos) current = m else break
        }
        return if (current == null) 0 else if (current.countIn) current.number else null
    }

    /** Accord de l'accompagnement à l'instant [nowNanos], et le suivant. */
    fun chordAt(nowNanos: Long): Pair<String?, String?> {
        val t = track ?: return null to null
        var cur: BackingMark? = null
        for (m in playMarks) if (engine.frameToNanos(m.frame) <= nowNanos) cur = m else break
        val bar = cur?.bar ?: return null to t.slotAt(0).shape.symbol
        return t.slotAt(bar).shape.symbol to t.slotAt(bar + 1).shape.symbol
    }

    /** Attaques entendues (instants), à passer chaque image depuis le micro. */
    private val onsets = ArrayDeque<Long>()

    fun onOnset(nanos: Long) {
        if (!useOnsets) return
        onsets.addLast(nanos - calibrationMs * 1_000_000L)
        while (onsets.size > 200) onsets.removeFirst()
    }

    /** À appeler à chaque image : juge les notes terminées, fait le ménage. */
    fun tick(nowNanos: Long) {
        val calib = calibrationMs * 1_000_000L
        if (!demo && notes != null) {
            for (ev in events) {
                if (ev.result != null) continue
                val start = engine.frameToNanos(ev.frame)
                val end = engine.frameToNanos(ev.endFrame)
                if (nowNanos < end + calib + 200_000_000L) continue
                // Les mesures de hauteur sont horodatées comme les attaques : on les ramène sur l'horloge de sortie.
                val samples = notes.collect(start + calib - 300_000_000L, end + calib + 200_000_000L)
                    .map { fr.xpert.guitar.audio.PitchSample(it.midi, it.clarity, it.level, it.atNanos - calib) }
                val r = NoteJudge.judge(
                    ev.note, start, end, samples, if (useOnsets) onsets.toList() else null,
                    prevTarget = ev.prev?.targetMidi,
                )
                ev.result = r.judgement
                ev.deltaMs = r.deltaMs
                ev.heard = r.heard
                stats.record(r)
                lastFeedback = NoteFeedback(ev, nowNanos)
            }
            val playing = currentBpm(nowNanos)
            if (countInBeat(nowNanos) == null && playing > maxBpmPlayed) maxBpmPlayed = playing
        }
        events.removeAll { nowNanos - engine.frameToNanos(it.endFrame) > 4_000_000_000L }
        barMarks.removeAll { nowNanos - engine.frameToNanos(it.frame) > 8_000_000_000L }
        beatMarks.removeAll { nowNanos - engine.frameToNanos(it.frame) > 8_000_000_000L }
        playMarks.removeAll { nowNanos - engine.frameToNanos(it.frame) > 20_000_000_000L }
        while (onsets.isNotEmpty() && nowNanos - onsets.first() > 4_000_000_000L) onsets.removeFirst()
    }

    companion object {
        /** Groupe de voix de la guitare solo : une seule note à la fois. */
        const val LEAD_GROUP = 8
    }
}
