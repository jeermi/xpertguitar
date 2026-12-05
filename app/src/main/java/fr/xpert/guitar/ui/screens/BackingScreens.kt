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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.xpert.guitar.audio.AudioEngine
import fr.xpert.guitar.music.Notes
import fr.xpert.guitar.music.Scales
import fr.xpert.guitar.practice.BackingPlayer
import fr.xpert.guitar.practice.Backings
import fr.xpert.guitar.practice.ExStatus
import fr.xpert.guitar.practice.ExerciseKind
import fr.xpert.guitar.practice.Progression
import androidx.compose.ui.draw.alpha
import fr.xpert.guitar.practice.Exercises
import fr.xpert.guitar.ui.Nav
import fr.xpert.guitar.ui.Screen
import fr.xpert.guitar.ui.components.Pill
import fr.xpert.guitar.ui.components.PrimaryButton
import fr.xpert.guitar.ui.components.ScaleDiagram
import fr.xpert.guitar.ui.components.ScreenHeader
import fr.xpert.guitar.ui.components.SectionLabel
import fr.xpert.guitar.ui.components.XCard
import fr.xpert.guitar.ui.theme.X

/** Liste des accompagnements pour improviser. */
@Composable
fun BackingsScreen(nav: Nav) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Backing tracks") { nav.back() }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Des accompagnements (batterie, basse, guitare rythmique) pour t'entraîner à improviser ou rejouer tes licks. " +
                    "Ils sont générés par l'appli : tu choisis le tempo et les instruments.",
                color = X.Texte2,
            )
            for (t in Backings.all) {
                XCard(onClick = { nav.go(Screen.Backing(t.id)) }) {
                    Text(t.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        t.chords.joinToString(" · ") { if (it.bars > 1) "${it.shape.symbol} ×${it.bars}" else it.shape.symbol },
                        color = X.Jaune, style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(t.description, color = X.Texte2, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(t.style.name)
                        Pill("${t.bpm} BPM")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Lecture d'un accompagnement, avec la grille qui avance et la gamme à utiliser. */
@Composable
fun BackingScreen(id: String, engine: AudioEngine, store: fr.xpert.guitar.data.ProgressStore, nav: Nav) {
    val track = Backings.byId(id) ?: return
    var bpm by remember { mutableIntStateOf(track.bpm) }
    var player by remember { mutableStateOf<BackingPlayer?>(null) }
    var drums by remember { mutableStateOf(true) }
    var bass by remember { mutableStateOf(true) }
    var guitar by remember { mutableStateOf(true) }
    var click by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.nanoTime()) }

    fun stop() {
        if (engine.scheduler === player) engine.scheduler = null
        player = null
    }
    DisposableEffect(Unit) { onDispose { stop() } }
    val p = player
    LaunchedEffect(p) {
        if (p == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            now = System.nanoTime()
        }
    }
    p?.let {
        it.bpm = bpm
        it.mix.drums = drums
        it.mix.bass = bass
        it.mix.guitar = guitar
        it.click = click
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(track.title) { nav.back() }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(track.description, style = MaterialTheme.typography.bodyLarge)

            // Grille : la mesure en cours est surlignée
            val mark = p?.current(now)
            val currentBar = mark?.let { it.bar % track.gridBars } ?: -1
            XCard {
                Text("La grille (${track.gridBars} mesures, en boucle)", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val perRow = 4
                for (row in 0 until (track.gridBars + perRow - 1) / perRow) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in 0 until perRow) {
                            val bar = row * perRow + c
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .background(
                                        when {
                                            bar >= track.gridBars -> X.Carte
                                            bar == currentBar -> X.Orange
                                            else -> X.Fond
                                        },
                                        RoundedCornerShape(10.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bar < track.gridBars) {
                                    Text(track.slotAt(bar).shape.symbol, fontSize = 20.sp, color = X.Texte, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }

            XCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tempo", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text("$bpm BPM", color = X.Jaune, style = MaterialTheme.typography.titleLarge)
                }
                Slider(
                    value = bpm.toFloat(),
                    onValueChange = { bpm = it.toInt() },
                    valueRange = track.minBpm.toFloat()..track.maxBpm.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = X.Orange, activeTrackColor = X.Orange),
                )
                ToggleRow("Batterie", "Échantillons de vraie batterie", drums) { drums = it }
                ToggleRow("Basse", "La fondamentale de chaque accord", bass) { bass = it }
                ToggleRow("Guitare rythmique", "Coupe-la pour jouer toi-même les accords", guitar) { guitar = it }
                ToggleRow("Métronome", "Un clic sur chaque temps", click) { click = it }
            }

            if (p == null) {
                PrimaryButton("▶ Lancer l'accompagnement", Modifier.fillMaxWidth()) {
                    val np = BackingPlayer(engine, track, bpm)
                    player = np
                    engine.scheduler = np
                }
            } else {
                PrimaryButton("■ Arrêter", Modifier.fillMaxWidth()) { stop() }
            }

            val sc = Scales.get(track.scaleId)
            XCard {
                Text("🎯 Pour improviser : ${sc.name}", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                ScaleDiagram(sc)
                Text(sc.tip, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "En orange : ${Notes.FR[sc.root]}, la note « maison ». Finis tes phrases dessus, ou sur une note de l'accord en cours.",
                    color = X.Texte2, style = MaterialTheme.typography.bodyMedium,
                )
            }

            val related = Exercises.all.filter { it.kind == ExerciseKind.NOTES && it.backing == track.id }
            if (related.isNotEmpty()) {
                SectionLabel("Licks et solos sur cet accompagnement")
                val passed = remember { Progression.passedIds(store.history()) }
                val forced = remember { store.forcedUnlocks() }
                for (ex in related) {
                    val locked = Progression.status(ex, passed, forced) == ExStatus.LOCKED
                    XCard(
                        Modifier.alpha(if (locked) 0.55f else 1f),
                        onClick = if (locked) null else ({ nav.go(Screen.Exercise(ex.id)) }),
                    ) {
                        Text((if (locked) "🔒 " else "") + ex.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (locked) "${Exercises.levelTitle(ex.level)} : se débloque dans le parcours." else ex.description,
                            color = X.Texte2, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
