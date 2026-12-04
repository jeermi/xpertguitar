package fr.xpert.guitar.practice

import fr.xpert.guitar.audio.AudioEngine
import fr.xpert.guitar.audio.Drum
import fr.xpert.guitar.audio.GuitarSounds
import fr.xpert.guitar.audio.Scheduler
import fr.xpert.guitar.audio.Sound
import fr.xpert.guitar.music.ChordType
import java.util.concurrent.CopyOnWriteArrayList

/** Quels instruments de l'accompagnement jouent. Modifiable pendant la lecture. */
class BackingMix {
    @Volatile var drums = true
    @Volatile var bass = true
    @Volatile var guitar = true
}

/** Écrit une mesure d'accompagnement (batterie, basse, guitare rythmique) dans le planning audio. */
class BackingBar(private val sounds: GuitarSounds) {
    fun schedule(
        track: BackingTrack, bar: Int, barStart: Double, framesPerBeat: Double, mix: BackingMix,
        sink: (Long, Sound, Float, Int) -> Unit, firstBar: Boolean = false,
    ) {
        val st = track.style
        val stepFrames = framesPerBeat / st.stepsPerBeat
        fun at(step: Int) = (barStart + step * stepFrames).toLong()
        if (mix.drums) {
            for (h in st.drums) {
                val snd = sounds.drum(h.drum, h.accent) ?: continue
                val g = when (h.drum) {
                    Drum.KICK -> 0.9f
                    Drum.SNARE -> if (h.accent) 0.75f else 0.6f
                    Drum.HAT, Drum.HAT_FOOT -> if (h.accent) 0.45f else 0.32f
                    Drum.RIDE -> 0.3f
                    Drum.CRASH -> 0.45f
                }
                sink(at(h.step), snd, g, -1)
            }
            // Une cymbale crash au début de la grille
            if (bar % track.gridBars == 0 && (firstBar || bar > 0)) {
                sounds.drum(Drum.CRASH)?.let { sink(at(0), it, 0.4f, -1) }
            }
        }
        val slot = track.slotAt(bar)
        val chord = slot.shape.chord
        if (mix.bass) {
            // Fondamentale entre Mi1 (28) et Ré#2 (39)
            val root = 28 + ((chord.root - 4 + 12) % 12)
            val minor = chord.type == ChordType.MIN || chord.type == ChordType.MIN7
            for (b in st.bass) {
                val iv = if (minor && b.interval == 4) 3 else b.interval
                val snd = sounds.bass(root + iv) ?: continue
                sink(at(b.step), snd, 0.85f, BASS_GROUP)
            }
        }
        val comp = st.comp
        if (mix.guitar && comp != null) {
            for (s in comp.strums) {
                sounds.strum(slot.shape, at(s.step), s.dir, s.kind, comp.gainOf(s) * st.compGain, sink = sink)
            }
        }
    }

    companion object {
        /** Groupe de voix de la basse (une note coupe la précédente). */
        const val BASS_GROUP = 7
    }
}

/** Marque d'une mesure d'accompagnement, pour l'affichage (accord en cours). */
class BackingMark(val frame: Long, val bar: Int, val bpm: Int)

/** Lecteur d'accompagnement libre (« backing tracks ») : la grille en boucle, au tempo choisi. */
class BackingPlayer(
    private val engine: AudioEngine,
    val track: BackingTrack,
    bpm: Int,
    val mix: BackingMix = BackingMix(),
) : Scheduler {
    @Volatile var bpm: Int = bpm
    @Volatile var click = false
    private val bar = BackingBar(engine.sounds)
    private var nextBar = -1.0
    private var barIndex = 0
    val marks = CopyOnWriteArrayList<BackingMark>()

    init {
        // Prépare les notes de basse hors du thread audio.
        for (r in 28..39) for (iv in listOf(0, 3, 4, 7, 9, 10, 12)) engine.sounds.bass(r + iv)
    }

    override fun fill(writeFrame: Long, untilFrame: Long, sink: (Long, Sound, Float, Int) -> Unit) {
        val sr = engine.sampleRate
        if (nextBar < 0) {
            nextBar = (writeFrame + sr / 5).toDouble()
            barIndex = 0
        }
        while (nextBar < untilFrame + sr / 10) {
            val fpb = sr * 60.0 / bpm.coerceIn(30, 250)
            marks.add(BackingMark(nextBar.toLong(), barIndex, bpm))
            if (marks.size > 16) marks.removeAt(0)
            bar.schedule(track, barIndex, nextBar, fpb, mix, sink, firstBar = barIndex == 0)
            if (click) for (b in 0 until track.style.beatsPerBar) {
                val s = if (b == 0) engine.sounds.clickAccent else engine.sounds.click
                sink((nextBar + b * fpb).toLong(), s, 0.4f, -1)
            }
            nextBar += track.style.beatsPerBar * fpb
            barIndex++
        }
    }

    /** Mesure en train de sonner. */
    fun current(nowNanos: Long): BackingMark? {
        var cur: BackingMark? = null
        for (m in marks) if (engine.frameToNanos(m.frame) <= nowNanos) cur = m else break
        return cur
    }
}
