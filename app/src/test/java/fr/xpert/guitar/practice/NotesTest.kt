package fr.xpert.guitar.practice

import fr.xpert.guitar.audio.NoteStream
import fr.xpert.guitar.audio.renderPitchCurve
import fr.xpert.guitar.music.Chords
import fr.xpert.guitar.music.Notes
import fr.xpert.guitar.music.Phrase
import fr.xpert.guitar.music.Scales
import fr.xpert.guitar.music.Tech
import fr.xpert.guitar.music.tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.random.Random

/** Tablatures, gammes, accompagnements, et jugement des notes seules sur les vrais échantillons. */
class NotesTest {
    private val sr = 48_000

    @Test
    fun tablatureEcrite() {
        val p = tab(2, "5:5 - 5:7h - 4:5 - 4:7/ - | 3:7b - 3:7r 3:5p 2:8~ - - -")
        assertEquals(2, p.bars)
        assertEquals(8, p.notes.size)
        val bend = p.notes[4]
        assertEquals(Tech.BEND, bend.tech)
        assertEquals(2, bend.len)
        // Sol (3e corde) case 7 = Ré, monté d'un ton = Mi
        assertEquals(62, bend.fretMidi)
        assertEquals(64, bend.targetMidi)
        assertEquals(Tech.PULL, p.notes[6].tech)
        assertTrue(p.notes[7].vibrato)
        assertEquals(4, p.notes[7].len)
        // Mauvaises écritures refusées
        for (bad in listOf("5:5 5:3h - - - - - -", "5:5 4:7h - - - - - -", "5:5 - - | - - - - -", "7:1 - - - - - - -")) {
            try {
                tab(2, bad); fail("devrait être refusé : $bad")
            } catch (_: IllegalArgumentException) {
            } catch (_: IllegalStateException) {
            }
        }
    }

    @Test
    fun exercicesEnTablatureValides() {
        val notes = Exercises.all.filter { it.kind == ExerciseKind.NOTES }
        assertTrue("au moins 25 exercices en tablature", notes.size >= 25)
        for (ex in notes) {
            val p = ex.phrase ?: error("${ex.id} : pas de tablature")
            assertTrue("${ex.id} : tempo", ex.startBpm in 30..ex.targetBpm)
            for (n in p.notes) assertTrue("${ex.id} : note jouable par l'appli", n.targetMidi in 40..79)
            val b = ex.backing?.let { Backings.byId(it) ?: error("${ex.id} : accompagnement inconnu $it") }
            if (b != null) {
                assertEquals("${ex.id} : même mesure que l'accompagnement", b.style.beatsPerBar, p.beatsPerBar)
                assertEquals("${ex.id} : même découpage que l'accompagnement", b.style.stepsPerBeat, p.stepsPerBeat)
                assertTrue("${ex.id} : la phrase tombe sur la grille", p.bars % b.gridBars == 0 || b.gridBars % p.bars == 0)
            }
            ex.scaleId?.let { id ->
                val sc = Scales.get(id)
                for (n in p.notes) {
                    val pc = Notes.pc(n.targetMidi)
                    assertTrue("${ex.id} : ${Notes.nameFr(n.targetMidi)} hors de la gamme ${sc.name}", pc in sc.pitchClasses)
                }
            }
        }
    }

    @Test
    fun accompagnementsValides() {
        val shapes = Chords.all.map { it.id }.toSet()
        assertTrue(Backings.all.size >= 5)
        for (b in Backings.all) {
            for (s in b.chords) assertTrue("${b.id} : ${s.shapeId}", s.shapeId in shapes)
            Scales.get(b.scaleId)
            assertTrue(b.bpm in b.minBpm..b.maxBpm)
            val st = b.style
            assertTrue(st.drums.all { it.step in 0 until st.stepsPerBar })
            assertTrue(st.bass.all { it.step in 0 until st.stepsPerBar })
            st.comp?.let { assertEquals(st.stepsPerBar, it.stepsPerBar) }
        }
        assertEquals("A7", Backings.byId("blues-la")!!.slotAt(12).shapeId)
        assertEquals("E7", Backings.byId("blues-la")!!.slotAt(11).shapeId)
    }

    @Test
    fun gammes() {
        val la = Scales.get("penta-la-5")
        assertEquals(setOf(9, 0, 2, 4, 7), la.pitchClasses)
        assertTrue(la.isRoot(0, 5))
        assertEquals(4, la.finger(8))
        val blues = Scales.get("blues-mi-0")
        assertTrue(3 + 7 in blues.pitchClasses) // Si bémol
    }

    // ---- Jugement au micro, sur les vrais échantillons ----

    private val cache = HashMap<Int, FloatArray>()

    private fun assetDir(): File =
        listOf("src/main/assets/guitar", "app/src/main/assets/guitar").map { File(it) }.first { it.isDirectory }

    private fun sample(midi: Int): FloatArray = cache.getOrPut(midi) {
        val bb = ByteBuffer.wrap(File(assetDir(), "ord_$midi.pcm").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val x = FloatArray(bb.remaining() / 2) { bb.short / 32768f }
        FloatArray(x.size * 2) { i -> val k = i / 2; if (i % 2 == 0 || k + 1 >= x.size) x[k] else (x[k] + x[k + 1]) / 2 }
    }

    /** Joue la phrase comme un guitariste : chaque note coupe la précédente. [shift] décale toutes les notes. */
    private fun render(p: Phrase, bpm: Int, shift: Int = 0, noise: Float = 0.002f, jitterMs: Int = 0): Pair<FloatArray, List<Long>> {
        val stepFrames = sr * 60.0 / bpm / p.stepsPerBeat
        val lead = sr / 2
        val total = lead + (p.totalSteps * stepFrames).toInt() + sr
        val out = FloatArray(total)
        val rnd = Random(7)
        val starts = ArrayList<Long>()
        p.notes.forEachIndexed { i, n ->
            val start = lead + (n.step * stepFrames).toInt()
            starts.add(start.toLong())
            val play = start + if (jitterMs > 0) rnd.nextInt(-jitterMs, jitterMs + 1) * sr / 1000 else 0
            val len = (n.len * stepFrames).toInt()
            val curve = NoteJudge.pitchCurve(n, p.notes.getOrNull(i - 1))
            val src = sample(n.fretMidi + shift)
            val data = if (curve != null) renderPitchCurve(src, len + sr / 10, sr, curve) else src
            val gain = if (n.tech.picked) 0.6f else 0.4f
            val fade = sr / 100
            for (j in 0 until minOf(data.size, len + fade)) {
                if (play + j >= total) break
                val g = if (j > len) gain * (len + fade - j) / fade else gain
                out[play + j] += data[j] * g
            }
        }
        for (i in out.indices) out[i] += (rnd.nextFloat() * 2 - 1) * noise
        return out to starts
    }

    private fun analyse(signal: FloatArray): NoteStream {
        val ns = NoteStream(sr, keep = 100_000)
        val chunk = 256
        var f = 0
        while (f < signal.size) {
            val n = minOf(chunk, signal.size - f)
            ns.process(signal.copyOfRange(f, f + n), n, f.toLong()) { it * 1_000_000_000L / sr }
            f += n
        }
        return ns
    }

    private fun judgeAll(p: Phrase, bpm: Int, shift: Int = 0, jitterMs: Int = 0): List<NoteResult> {
        val (sig, starts) = render(p, bpm, shift, jitterMs = jitterMs)
        val ns = analyse(sig)
        val stepNs = 60_000_000_000L / bpm / p.stepsPerBeat
        return p.notes.mapIndexed { i, n ->
            val s = starts[i] * 1_000_000_000L / sr
            NoteJudge.judge(
                n, s, s + n.len * stepNs, ns.collect(s - 300_000_000L, s + n.len * stepNs + 300_000_000L), null,
                prevTarget = p.notes.getOrNull(i - 1)?.targetMidi,
            )
        }
    }

    @Test
    fun notesJustesReconnuesSurTousLesExercices() {
        var total = 0
        var ok = 0
        var sumAbs = 0L
        for (ex in Exercises.all.filter { it.kind == ExerciseKind.NOTES }) {
            val p = ex.phrase!!
            val res = judgeAll(p, ex.startBpm)
            res.forEachIndexed { i, r ->
                total++
                if (r.judgement != Judgement.MISS) {
                    ok++
                    sumAbs += abs(r.deltaMs)
                } else println("${ex.id} : note ${i + 1} (${p.notes[i].label} corde ${p.notes[i].stringNumber}) non reconnue")
            }
        }
        val rate = ok * 100.0 / total
        println("Notes justes reconnues : $ok / $total (${"%.1f".format(rate)} %), écart moyen ${sumAbs / maxOf(1, ok)} ms")
        assertTrue("taux de reconnaissance $rate %", rate >= 97.0)
        assertTrue("placement moyen", sumAbs / maxOf(1, ok) <= 35)
    }

    @Test
    fun faussesNotesRefusees() {
        var total = 0
        var refused = 0
        for (ex in Exercises.all.filter { it.kind == ExerciseKind.NOTES }) {
            val p = ex.phrase!!
            // Toutes les notes un demi-ton trop haut (doigt une case trop loin)
            if (p.notes.any { it.fretMidi + 1 > 76 }) continue
            val res = judgeAll(p, ex.startBpm, shift = 1)
            total += res.size
            refused += res.count { it.judgement == Judgement.MISS }
        }
        val rate = refused * 100.0 / total
        println("Fausses notes refusées : $refused / $total (${"%.1f".format(rate)} %)")
        assertTrue("fausses notes refusées $rate %", rate >= 90.0)
    }

    @Test
    fun jeuHumainEtBruit() {
        // Notes jouées jusqu'à 30 ms trop tôt ou trop tard, dans une pièce plus bruyante
        var total = 0
        var ok = 0
        for (ex in Exercises.all.filter { it.kind == ExerciseKind.NOTES }) {
            val p = ex.phrase!!
            val (sig, starts) = render(p, ex.startBpm, noise = 0.01f, jitterMs = 30)
            val ns = analyse(sig)
            val stepNs = 60_000_000_000L / ex.startBpm / p.stepsPerBeat
            p.notes.forEachIndexed { i, n ->
                val st = starts[i] * 1_000_000_000L / sr
                val r = NoteJudge.judge(n, st, st + n.len * stepNs, ns.collect(st - 300_000_000L, st + 3_000_000_000L), null,
                    prevTarget = p.notes.getOrNull(i - 1)?.targetMidi)
                total++
                if (r.judgement != Judgement.MISS) ok++
            }
        }
        println("Jeu humain : $ok / $total")
        assertTrue(ok * 100 >= total * 95)
    }

    @Test
    fun placementMesure() {
        val p = tab(2, "5:5 - 5:7 - 4:5 - 4:7 - | 3:5 - 3:7 - 2:5 - 2:8 - ")
        val res = judgeAll(p, 80)
        assertTrue(res.all { it.judgement == Judgement.PERFECT })
        // Jouées 90 ms trop tard : en retard
        val (sig, starts) = render(p, 80)
        val late = FloatArray(sig.size)
        val d = 90 * sr / 1000
        for (i in 0 until sig.size - d) late[i + d] = sig[i]
        val ns = analyse(late)
        val stepNs = 60_000_000_000L / 80 / 2
        val lates = p.notes.mapIndexed { i, n ->
            val s = starts[i] * 1_000_000_000L / sr
            NoteJudge.judge(n, s, s + n.len * stepNs, ns.collect(s - 300_000_000L, s + 2_000_000_000L), null)
        }
        assertTrue(lates.count { it.judgement == Judgement.LATE } >= 7)
    }
}
