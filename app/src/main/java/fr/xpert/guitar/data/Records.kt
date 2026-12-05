package fr.xpert.guitar.data

/** Une séance enregistrée. Pur Kotlin (utilisé par les tests de progression). */
data class SessionRecord(
    val exerciseId: String,
    val title: String,
    val atMillis: Long,
    val durationSec: Int,
    val accuracy: Int,
    val bpm: Int,
    val meanDeltaMs: Int,
    /** Accords justes en % (-1 si non jugé). */
    val chordAccuracy: Int = -1,
    /** Changements d'accords justes en une minute (exercices de changement), sinon 0. */
    val changes: Int = 0,
    /** Exercice mené jusqu'au bout (accords un par un : tous les accords validés). */
    val completed: Boolean = true,
)

data class BestScore(val accuracy: Int, val bpm: Int, val sessions: Int, val chordAccuracy: Int = -1, val changes: Int = 0)

