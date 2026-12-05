package fr.xpert.guitar.practice

import fr.xpert.guitar.data.SessionRecord

/** Où en est un exercice du parcours. */
enum class ExStatus { PASSED, OPEN, LOCKED }

/**
 * Progression obligatoire : chaque exercice du parcours doit être validé pour ouvrir le suivant.
 * L'échauffement reste toujours ouvert. Un quadruple tap sur un exercice verrouillé l'ouvre quand même
 * (débloqué « à la main », mémorisé). Pur Kotlin.
 */
object Progression {
    const val RHYTHM_MIN = 75
    const val CHORDS_MIN = 70
    const val NOTES_MIN = 75
    const val CHANGES_MIN = 20
    const val CHORD_CHECK_MIN = 50

    /** Ce qu'il faut réussir pour valider l'exercice, en une phrase. */
    fun requirement(ex: Exercise): String = when (ex.kind) {
        ExerciseKind.CHORD_CHECK -> "Faire sonner juste tous les accords de l'exercice, jusqu'au bout."
        ExerciseKind.CHANGES -> "$CHANGES_MIN changements justes en une minute."
        ExerciseKind.RHYTHM -> "$RHYTHM_MIN % de précision rythmique et $CHORDS_MIN % d'accords justes, à ${ex.startBpm} BPM ou plus."
        ExerciseKind.NOTES -> "$NOTES_MIN % de notes justes, à ${ex.startBpm} BPM ou plus."
    }

    /** Une séance valide-t-elle l'exercice ? */
    fun passes(ex: Exercise, r: SessionRecord): Boolean = when (ex.kind) {
        ExerciseKind.CHORD_CHECK -> r.completed && r.accuracy >= CHORD_CHECK_MIN
        ExerciseKind.CHANGES -> r.changes >= CHANGES_MIN
        ExerciseKind.RHYTHM -> r.accuracy >= RHYTHM_MIN && (r.chordAccuracy < 0 || r.chordAccuracy >= CHORDS_MIN) && r.bpm >= ex.startBpm
        ExerciseKind.NOTES -> r.chordAccuracy >= NOTES_MIN && r.bpm >= ex.startBpm
    }

    /** Identifiants des exercices validés au moins une fois. */
    fun passedIds(history: List<SessionRecord>): Set<String> =
        history.filter { r -> Exercises.byId(r.exerciseId)?.let { passes(it, r) } == true }.map { it.exerciseId }.toSet()

    fun status(ex: Exercise, passed: Set<String>, forced: Set<String>): ExStatus {
        if (ex.id in passed) return ExStatus.PASSED
        if (ex.level == Exercises.WARMUP || ex.id in forced) return ExStatus.OPEN
        val i = Exercises.path.indexOf(ex)
        if (i <= 0) return ExStatus.OPEN
        val prev = Exercises.path[i - 1]
        return if (prev.id in passed) ExStatus.OPEN else ExStatus.LOCKED
    }

    fun levelUnlocked(level: Int, passed: Set<String>, forced: Set<String>): Boolean =
        Exercises.inLevel(level).any { status(it, passed, forced) != ExStatus.LOCKED }

    /** Le prochain exercice à travailler dans le parcours (le premier ouvert non validé). */
    fun current(passed: Set<String>, forced: Set<String>): Exercise? =
        Exercises.path.firstOrNull { status(it, passed, forced) == ExStatus.OPEN }

    /** Exercice du parcours qu'il faut valider pour ouvrir [ex]. */
    fun blocker(ex: Exercise, passed: Set<String>): Exercise? {
        val i = Exercises.path.indexOf(ex)
        if (i <= 0) return null
        return Exercises.path.subList(0, i).lastOrNull { it.id !in passed }
    }
}
