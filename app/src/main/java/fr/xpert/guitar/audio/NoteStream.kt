package fr.xpert.guitar.audio

import kotlin.math.log2
import kotlin.math.sqrt

/** Une hauteur entendue : note MIDI fractionnaire (69.0 = La 440), netteté 0..1, niveau, instant de fin de fenêtre. */
class PitchSample(val midi: Double, val clarity: Double, val level: Float, val atNanos: Long)

/**
 * Suivi de hauteur en continu pour les exercices en tablature (notes seules, solos) :
 * sous-échantillonnage par 2, YIN sur ~43 ms, une mesure toutes les ~10 ms.
 * Les mesures récentes (~6 s) sont gardées avec leur instant, ce qui permet de juger
 * la note jouée entre deux instants. Pur Kotlin (testé sur les vrais échantillons).
 */
class NoteStream(sampleRate: Int, private val keep: Int = 600) : MicConsumer {
    private val rate = sampleRate / 2
    private val window = 1024
    private val hop = 256
    private val detector = PitchDetector(rate, window, minHz = 75.0, maxHz = 1400.0).apply { threshold = 0.15 }
    private val ring = FloatArray(window)
    private val lin = FloatArray(window)
    private var pos = 0
    private var odd = false
    private var prev = 0f
    private var since = 0
    private val samples = ArrayDeque<PitchSample>()

    /** Niveau minimal (RMS) pour chercher une hauteur. */
    @Volatile var minLevel = 0.002f

    @Synchronized
    fun clear() = samples.clear()

    override fun process(buf: FloatArray, n: Int, startFrame: Long, toNanos: (Long) -> Long) {
        for (i in 0 until n) {
            if (odd) {
                ring[pos] = (prev + buf[i]) * 0.5f
                pos = (pos + 1) % window
                since++
                if (since >= hop) {
                    since = 0
                    analyze(toNanos(startFrame + i + 1))
                }
            } else {
                prev = buf[i]
            }
            odd = !odd
        }
    }

    private fun analyze(atNanos: Long) {
        var sum = 0.0
        for (i in 0 until window) {
            val v = ring[(pos + i) % window]
            lin[i] = v
            sum += v * v
        }
        val level = sqrt(sum / window).toFloat()
        if (level < minLevel) return
        val r = detector.detect(lin) ?: return
        val midi = 69.0 + 12.0 * log2(r.first / 440.0)
        synchronized(this) {
            samples.addLast(PitchSample(midi, r.second, level, atNanos))
            while (samples.size > keep) samples.removeFirst()
        }
    }

    /** Mesures entre [fromNanos] et [toNanos]. */
    @Synchronized
    fun collect(fromNanos: Long, toNanos: Long): List<PitchSample> = samples.filter { it.atNanos in fromNanos..toNanos }

    /** Dernière mesure (affichage en direct). */
    @Synchronized
    fun latest(): PitchSample? = samples.lastOrNull()

}

/** Verdict sur une note attendue. */
class NoteVerdict(
    val ok: Boolean,
    /** Premier instant où la bonne note a été entendue (ou -1). */
    val firstHitNanos: Long,
    /** Note la plus entendue dans la fenêtre (MIDI arrondi), ou null si rien d'exploitable. */
    val heard: Int?,
)

/** Compare des mesures de hauteur à la note attendue. Pur Kotlin. */
object NoteMatcher {
    /** Tolérance en demi-tons (une guitare un peu désaccordée reste acceptée). */
    const val TOLERANCE = 0.45

    /**
     * La note [target] a-t-elle sonné ? Il faut au moins [minHits] mesures nettes sur la bonne note
     * (à l'octave près : les détecteurs de hauteur se trompent parfois d'octave, et la même note
     * jouée sur une autre corde est juste aussi). [tuning] = écart d'accordage estimé, en demi-tons.
     */
    fun judge(samples: List<PitchSample>, target: Int, tuning: Double = 0.0, minHits: Int = 2): NoteVerdict {
        var hits = 0
        var first = -1L
        val counts = HashMap<Int, Int>()
        for (s in samples) {
            if (s.clarity < 0.6) continue
            val m = s.midi - tuning
            val r = Math.round(m).toInt()
            counts[r] = (counts[r] ?: 0) + 1
            val d = m - target
            val near = kotlin.math.abs(d) <= TOLERANCE || kotlin.math.abs(d - 12) <= TOLERANCE || kotlin.math.abs(d + 12) <= TOLERANCE
            if (near) {
                hits++
                if (first < 0) first = s.atNanos
            }
        }
        val heard = counts.maxByOrNull { it.value }?.takeIf { it.value >= minHits }?.key
        return NoteVerdict(hits >= minHits, if (hits >= minHits) first else -1L, heard)
    }
}

/**
 * Rejoue [src] en faisant varier sa hauteur : [semitones] donne l'écart en demi-tons à l'instant t (s).
 * Sert à fabriquer bends, vibratos et slides à partir des échantillons. [n] échantillons en sortie.
 */
fun renderPitchCurve(src: FloatArray, n: Int, sampleRate: Int, semitones: (Double) -> Double): FloatArray {
    val out = FloatArray(n)
    var pos = 0.0
    val fade = sampleRate / 50
    for (i in 0 until n) {
        val k = pos.toInt()
        if (k + 1 >= src.size) break
        val t = (pos - k).toFloat()
        var y = src[k] * (1 - t) + src[k + 1] * t
        if (i > n - fade) y *= (n - i).toFloat() / fade
        out[i] = y
        pos += Math.pow(2.0, semitones(i.toDouble() / sampleRate) / 12.0)
    }
    return out
}
