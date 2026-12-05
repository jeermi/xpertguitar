package fr.xpert.guitar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.xpert.guitar.data.BestScore
import fr.xpert.guitar.data.ProgressStore
import fr.xpert.guitar.practice.ExStatus
import fr.xpert.guitar.practice.Exercise
import fr.xpert.guitar.practice.ExerciseKind
import fr.xpert.guitar.practice.Exercises
import fr.xpert.guitar.practice.Progression
import fr.xpert.guitar.ui.Nav
import fr.xpert.guitar.ui.Screen
import fr.xpert.guitar.ui.components.Pill
import fr.xpert.guitar.ui.components.ScreenHeader
import fr.xpert.guitar.ui.components.SectionLabel
import fr.xpert.guitar.ui.components.XCard
import fr.xpert.guitar.ui.theme.X

/** Nombre de touches rapprochées qui débloquent un exercice verrouillé. */
private const val FORCE_TAPS = 4
private const val TAP_WINDOW_MS = 1500L

/** État des touches répétées sur une carte verrouillée (quadruple tap pour forcer). */
private class TapCounter {
    var count by mutableIntStateOf(0)
    var last by mutableLongStateOf(0L)

    /** Enregistre une touche ; renvoie vrai à la 4e touche rapprochée. */
    fun tap(): Boolean {
        val now = System.currentTimeMillis()
        count = if (now - last > TAP_WINDOW_MS) 1 else count + 1
        last = now
        if (count >= FORCE_TAPS) {
            count = 0
            return true
        }
        return false
    }

    /** Touches restantes, ou 0 si l'utilisateur n'a pas commencé (ou a trop attendu). */
    fun remaining(): Int = if (count == 0 || System.currentTimeMillis() - last > TAP_WINDOW_MS) 0 else FORCE_TAPS - count
}

/** La liste des niveaux : échauffement à part, puis le parcours, chaque niveau s'ouvrant sur ses exercices. */
@Composable
fun ExercisesScreen(store: ProgressStore, nav: Nav) {
    var version by remember { mutableIntStateOf(0) }
    val passed = remember(version) { Progression.passedIds(store.history()) }
    val forced = remember(version) { store.forcedUnlocks() }
    val current = Progression.current(passed, forced)
    val taps = remember { HashMap<Int, TapCounter>() }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Exercices") { nav.back() }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!store.isMicCalibrated) {
                XCard(onClick = { nav.go(Screen.MicSetup) }) {
                    Text("🎤 Fais d'abord le réglage du micro", style = MaterialTheme.typography.titleMedium, color = X.Jaune)
                    Text(
                        "1 minute pour que l'appli entende bien ta guitare et connaisse le délai de ton téléphone.",
                        color = X.Texte2,
                    )
                }
            }

            // Reprendre là où on en est
            if (current != null) {
                ContinueCard(current) { nav.go(Screen.Exercise(current.id)) }
            } else {
                Banner("🏆 Parcours terminé", "Tous les exercices sont validés. Rejoue-les pour monter le tempo !", X.Vert)
            }

            // L'échauffement, à part
            XCard(onClick = { nav.go(Screen.Level(Exercises.WARMUP)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LevelBadge(Exercises.levelIcon(Exercises.WARMUP), X.Orange.copy(alpha = 0.25f))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Échauffement", style = MaterialTheme.typography.titleMedium)
                        Text(Exercises.levelSummary(Exercises.WARMUP), color = X.Texte2, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Pill("${Exercises.warmups.size} exercices · toujours ouvert", X.OrangeTexte)
                    }
                    Text("›", color = X.Jaune, fontSize = 28.sp)
                }
            }

            SectionLabel("Le parcours")
            Text(
                "Chaque exercice validé débloque le suivant. Pour sauter une étape, touche 4 fois de suite un exercice verrouillé.",
                color = X.Texte2, style = MaterialTheme.typography.bodyMedium,
            )
            for (level in Exercises.levels) {
                val list = Exercises.inLevel(level)
                val done = list.count { it.id in passed }
                val unlocked = Progression.levelUnlocked(level, passed, forced)
                val counter = taps.getOrPut(level) { TapCounter() }
                LevelCard(
                    level = level,
                    done = done,
                    total = list.size,
                    unlocked = unlocked,
                    isCurrent = current?.level == level,
                    remainingTaps = counter.remaining(),
                    onClick = {
                        if (unlocked) {
                            nav.go(Screen.Level(level))
                        } else if (counter.tap()) {
                            store.forceUnlock(list.first().id)
                            version++
                            nav.go(Screen.Level(level))
                        }
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** La carte la plus visible de l'écran : le prochain exercice du parcours, d'un seul geste. */
@Composable
private fun ContinueCard(ex: Exercise, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
    ) {
        Row(
            Modifier
                .background(Brush.horizontalGradient(listOf(Color(0xFFCF4516), X.OrangeFonce)))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("CONTINUER · ${Exercises.levelTitle(ex.level).uppercase()}", color = X.Texte.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Text(ex.title, style = MaterialTheme.typography.titleLarge, color = X.Texte)
                Spacer(Modifier.height(4.dp))
                Text("Objectif : ${Progression.requirement(ex)}", color = X.Texte, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(48.dp).background(X.Texte, RoundedCornerShape(50)),
                contentAlignment = Alignment.Center,
            ) { Text("▶", color = X.Orange, fontSize = 20.sp) }
        }
    }
}

@Composable
private fun LevelBadge(icon: String, bg: Color) {
    Box(
        Modifier
            .size(52.dp)
            .background(bg, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) { Text(icon, fontSize = 26.sp) }
}

/** Barre de progression fine : part validée du niveau. */
@Composable
private fun ProgressBar(done: Int, total: Int, color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(X.Fond, RoundedCornerShape(3.dp))
    ) {
        if (done > 0) {
            Box(
                Modifier
                    .fillMaxWidth(done.toFloat() / total)
                    .height(6.dp)
                    .background(color, RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun LevelCard(
    level: Int, done: Int, total: Int, unlocked: Boolean, isCurrent: Boolean, remainingTaps: Int, onClick: () -> Unit,
) {
    val complete = done == total
    XCard(Modifier.alpha(if (unlocked) 1f else 0.7f), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LevelBadge(
                if (unlocked) Exercises.levelIcon(level) else "🔒",
                when {
                    complete -> X.Vert.copy(alpha = 0.25f)
                    isCurrent -> X.Orange.copy(alpha = 0.3f)
                    else -> X.Pastille
                },
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("NIVEAU $level", color = if (isCurrent) X.OrangeTexte else X.Texte2, style = MaterialTheme.typography.labelMedium)
                Text(Exercises.levelName(level), style = MaterialTheme.typography.titleMedium)
                Text(Exercises.levelSummary(level), color = X.Texte2, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                ProgressBar(done, total, if (complete) X.Vert else X.Orange)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        remainingTaps > 0 -> "Encore $remainingTaps touche${if (remainingTaps > 1) "s" else ""} pour l'ouvrir quand même"
                        !unlocked -> "Verrouillé : termine le niveau ${level - 1}"
                        complete -> "✔ Terminé · $done / $total"
                        else -> "$done / $total validé${if (done > 1) "s" else ""}"
                    },
                    color = when {
                        remainingTaps > 0 -> X.OrangeTexte
                        complete -> X.Vert
                        else -> X.Texte2
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (unlocked) Text("›", color = X.Jaune, fontSize = 28.sp)
        }
    }
}

/** Les exercices d'un niveau (ou de l'échauffement), avec leur état : validé, à faire, verrouillé. */
@Composable
fun LevelScreen(level: Int, store: ProgressStore, nav: Nav) {
    var version by remember { mutableIntStateOf(0) }
    val passed = remember(version) { Progression.passedIds(store.history()) }
    val forced = remember(version) { store.forcedUnlocks() }
    val bests = remember(version) { store.bests() }
    val list = Exercises.inLevel(level)
    val taps = remember { HashMap<String, TapCounter>() }
    val warmup = level == Exercises.WARMUP

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(if (warmup) "Échauffement" else "Niveau $level") { nav.back() }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(Exercises.levelName(level), style = MaterialTheme.typography.headlineSmall, color = X.Jaune)
            Text(
                if (warmup) "À faire au début de chaque séance, lentement, la main détendue. Ces exercices sont toujours ouverts et ne comptent pas dans le parcours."
                else Exercises.levelSummary(level),
                color = X.Texte2,
            )
            if (!warmup) {
                val done = list.count { it.id in passed }
                ProgressBar(done, list.size, if (done == list.size) X.Vert else X.Orange)
                Text("$done / ${list.size} validés", color = X.Texte2, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(4.dp))
            list.forEachIndexed { i, ex ->
                val status = Progression.status(ex, passed, forced)
                val counter = taps.getOrPut(ex.id) { TapCounter() }
                ExerciseCard(
                    number = i + 1,
                    ex = ex,
                    status = status,
                    best = bests[ex.id],
                    blocker = if (status == ExStatus.LOCKED) Progression.blocker(ex, passed) else null,
                    remainingTaps = counter.remaining(),
                    showStatus = !warmup,
                    onClick = {
                        if (status != ExStatus.LOCKED) {
                            nav.go(Screen.Exercise(ex.id))
                        } else if (counter.tap()) {
                            store.forceUnlock(ex.id)
                            version++
                            nav.go(Screen.Exercise(ex.id))
                        }
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ExerciseCard(
    number: Int,
    ex: Exercise,
    status: ExStatus,
    best: BestScore?,
    blocker: Exercise?,
    remainingTaps: Int,
    showStatus: Boolean,
    onClick: () -> Unit,
) {
    val locked = status == ExStatus.LOCKED
    XCard(Modifier.alpha(if (locked) 0.7f else 1f), onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            // Pastille : numéro, ✔ ou cadenas
            Box(
                Modifier
                    .size(36.dp)
                    .background(
                        when (status) {
                            ExStatus.PASSED -> X.Vert
                            ExStatus.OPEN -> if (showStatus) X.Orange else X.Pastille
                            ExStatus.LOCKED -> X.Pastille
                        },
                        RoundedCornerShape(50),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when (status) {
                        ExStatus.PASSED -> if (showStatus) "✔" else "$number"
                        ExStatus.OPEN -> "$number"
                        ExStatus.LOCKED -> "🔒"
                    },
                    color = X.Texte, fontSize = if (locked) 14.sp else 16.sp, textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(ex.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(kindLine(ex), color = X.Jaune, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Text(ex.description, color = X.Texte2, style = MaterialTheme.typography.bodyMedium)
                when {
                    remainingTaps > 0 -> {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Encore $remainingTaps touche${if (remainingTaps > 1) "s" else ""} pour l'ouvrir quand même",
                            color = X.OrangeTexte, style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    locked && blocker != null -> {
                        Spacer(Modifier.height(8.dp))
                        Text("🔒 Valide d'abord « ${blocker.title} »", color = X.Texte2, style = MaterialTheme.typography.labelLarge)
                    }
                    best != null -> {
                        Spacer(Modifier.height(8.dp))
                        Row {
                            if (showStatus && status == ExStatus.PASSED) {
                                Pill("✔ Validé", X.Vert)
                                Spacer(Modifier.width(8.dp))
                            }
                            if (ex.kind == ExerciseKind.CHANGES) {
                                Pill("Record ${best.changes} / min")
                            } else {
                                Pill("Record ${best.accuracy} %")
                            }
                            if (best.bpm > 0 && (ex.kind == ExerciseKind.RHYTHM || ex.kind == ExerciseKind.NOTES)) {
                                Spacer(Modifier.width(8.dp))
                                Pill("${best.bpm} BPM")
                            }
                        }
                    }
                }
            }
        }
    }
}

/** « Accords Em · Am · sans tempo », « Tablature · 50 → 100 BPM »… */
private fun kindLine(ex: Exercise): String {
    val chords = ex.chords.map { it.shape.symbol }.distinct().joinToString(" · ")
    return when (ex.kind) {
        ExerciseKind.CHORD_CHECK -> "$chords · sans tempo"
        ExerciseKind.CHANGES -> "$chords · 1 minute"
        ExerciseKind.RHYTHM -> "$chords · ${ex.rhythm?.arrows ?: ""} · ${ex.startBpm}→${ex.targetBpm} BPM"
        ExerciseKind.NOTES -> "Tablature" + (if (ex.backing != null) " + accompagnement" else "") + " · ${ex.startBpm}→${ex.targetBpm} BPM"
    }
}
