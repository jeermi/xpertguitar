package fr.xpert.guitar.practice

import fr.xpert.guitar.data.SessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionTest {
    private fun rec(id: String, acc: Int = 0, bpm: Int = 0, chords: Int = -1, changes: Int = 0, done: Boolean = true) =
        SessionRecord(id, id, 0L, 60, acc, bpm, 0, chords, changes, done)

    @Test
    fun echauffementAPartEtToujoursOuvert() {
        assertTrue(Exercises.warmups.size >= 4)
        assertTrue(Exercises.warmups.all { it.level == Exercises.WARMUP })
        assertTrue(Exercises.path.none { it.level == Exercises.WARMUP })
        assertEquals((1..13).toList(), Exercises.levels)
        for (w in Exercises.warmups) assertEquals(ExStatus.OPEN, Progression.status(w, emptySet(), emptySet()))
        assertNull(Exercises.next(Exercises.warmups.last()))
        assertEquals(Exercises.path[1], Exercises.next(Exercises.path[0]))
    }

    @Test
    fun progressionObligatoire() {
        val p = Exercises.path
        // Au départ : seul le premier exercice est ouvert
        assertEquals(ExStatus.OPEN, Progression.status(p[0], emptySet(), emptySet()))
        assertEquals(ExStatus.LOCKED, Progression.status(p[1], emptySet(), emptySet()))
        assertEquals(p[0], Progression.current(emptySet(), emptySet()))
        assertTrue(Progression.levelUnlocked(1, emptySet(), emptySet()))
        assertFalse(Progression.levelUnlocked(2, emptySet(), emptySet()))
        // Valider le premier ouvre le deuxième
        val passed = setOf(p[0].id)
        assertEquals(ExStatus.PASSED, Progression.status(p[0], passed, emptySet()))
        assertEquals(ExStatus.OPEN, Progression.status(p[1], passed, emptySet()))
        assertEquals(p[1], Progression.current(passed, emptySet()))
        // Le premier exercice d'un niveau s'ouvre quand le dernier du niveau précédent est validé
        val lastOf1 = Exercises.inLevel(1).last()
        val firstOf2 = Exercises.inLevel(2).first()
        assertEquals(ExStatus.OPEN, Progression.status(firstOf2, setOf(lastOf1.id), emptySet()))
        // Quadruple tap : exercice débloqué à la main, mais le suivant reste fermé
        val forced = setOf(p[10].id)
        assertEquals(ExStatus.OPEN, Progression.status(p[10], emptySet(), forced))
        assertEquals(ExStatus.LOCKED, Progression.status(p[11], emptySet(), forced))
        assertEquals(p[9], Progression.blocker(p[10], emptySet()))
    }

    @Test
    fun criteresDeValidation() {
        val chordCheck = Exercises.byId("acc-em-e")!!
        assertTrue(Progression.passes(chordCheck, rec("acc-em-e", acc = 60)))
        assertFalse("arrêté avant la fin", Progression.passes(chordCheck, rec("acc-em-e", acc = 100, done = false)))
        val changes = Exercises.byId("chg-em-am")!!
        assertTrue(Progression.passes(changes, rec("chg-em-am", changes = 20)))
        assertFalse(Progression.passes(changes, rec("chg-em-am", changes = 19)))
        val rhythm = Exercises.byId("rq-em")!!
        assertTrue(Progression.passes(rhythm, rec("rq-em", acc = 80, bpm = rhythm.startBpm, chords = 75)))
        assertFalse("tempo trop lent", Progression.passes(rhythm, rec("rq-em", acc = 90, bpm = rhythm.startBpm - 10, chords = 90)))
        assertFalse("accords faux", Progression.passes(rhythm, rec("rq-em", acc = 90, bpm = 90, chords = 50)))
        val notes = Exercises.byId("tech-hammer")!!
        assertTrue(Progression.passes(notes, rec("tech-hammer", acc = 40, bpm = notes.startBpm, chords = 80)))
        assertFalse(Progression.passes(notes, rec("tech-hammer", acc = 90, bpm = notes.startBpm, chords = 60)))
        assertEquals(setOf("chg-em-am"), Progression.passedIds(listOf(rec("chg-em-am", changes = 25), rec("rq-em", acc = 10))))
        for (ex in Exercises.all) assertTrue(Progression.requirement(ex).isNotEmpty())
    }
}
