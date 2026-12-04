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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableFloatStateOf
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
import fr.xpert.guitar.audio.MicListener
import fr.xpert.guitar.audio.NoteStream
import fr.xpert.guitar.data.ProgressStore
import fr.xpert.guitar.data.SessionRecord
import fr.xpert.guitar.music.Notes
import fr.xpert.guitar.music.Scales
import fr.xpert.guitar.music.Tech
import fr.xpert.guitar.practice.Backings
import fr.xpert.guitar.practice.Exercise
import fr.xpert.guitar.practice.Exercises
import fr.xpert.guitar.practice.Judgement
import fr.xpert.guitar.practice.NoteSession
import fr.xpert.guitar.practice.NoteStats
import fr.xpert.guitar.ui.Nav
import fr.xpert.guitar.ui.Screen
import fr.xpert.guitar.ui.components.PrimaryButton
import fr.xpert.guitar.ui.components.ScaleDiagram
import fr.xpert.guitar.ui.components.ScreenHeader
import fr.xpert.guitar.ui.components.SecondaryButton
import fr.xpert.guitar.ui.components.TabLane
import fr.xpert.guitar.ui.components.TabStaff
import fr.xpert.guitar.ui.components.XCard
import fr.xpert.guitar.ui.theme.X
import kotlin.math.abs

private class NotesSummary(val record: SessionRecord, val stats: NoteStats)

/** Exercice en tablature : échauffement, technique, gamme, lick ou solo, jugé note par note au micro. */
@Composable
fun NotesExerciseScreen(ex: Exercise, engine: AudioEngine, store: ProgressStore, nav: Nav) {
    var startBpm by remember { mutableIntStateOf(ex.startBpm) }
    var ramp by remember { mutableStateOf(true) }
    var metronome by remember { mutableStateOf(true) }
    var drums by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<NoteSession?>(null) }
    var summary by remember { mutableStateOf<NotesSummary?>(null) }
    var startAfterPermission by remember { mutableStateOf(false) }
    val (micGranted, requestMic) = rememberMicPermission { ok -> if (ok) startAfterPermission = true }
    val listening = session?.let { !it.demo } == true
    val mic = rememberMic(engine, micGranted && listening)
    val noteStream = rememberNoteStream(mic)

    fun stop(showSummary: Boolean) {
        val s = session ?: return
        engine.scheduler = null
        session = null
        if (!s.demo && s.stats.judged > 0) {
            val rec = SessionRecord(
                exerciseId = ex.id,
                title = ex.title,
                atMillis = s.startedAtMillis,
                durationSec = ((System.currentTimeMillis() - s.startedAtMillis) / 1000).toInt(),
                accuracy = s.stats.accuracy,
                bpm = s.maxBpmPlayed,
                meanDeltaMs = s.stats.meanDeltaMs,
                chordAccuracy = s.stats.noteAccuracy,
            )
            store.record(rec)
            if (showSummary) summary = NotesSummary(rec, s.stats)
        }
    }

    fun start(demo: Boolean) {
        if (!demo && !micGranted) {
            requestMic()
            return
        }
        summary = null
        mic.detector.threshold = store.micThreshold
        noteStream.clear()
        val s = NoteSession(
            engine = engine,
            exercise = ex,
            startBpm = startBpm,
            rampEnabled = ramp && !demo,
            demo = demo,
            metronome = metronome,
            // En écoute, l'accompagnement complet ; en jeu, la batterie seule si demandée.
            withBacking = if (demo) ex.backing != null || drums else drums,
            calibrationMs = if (demo) 0 else store.micOffsetMs,
            notes = if (demo) null else noteStream,
        )
        session = s
        engine.scheduler = s
    }

    if (startAfterPermission) {
        startAfterPermission = false
        start(demo = false)
    }

    DisposableEffect(Unit) { onDispose { stop(showSummary = false) } }

    val s = session
    val sum = summary
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(ex.title) { nav.back() }
        when {
            s != null -> NotesRunningView(s, if (!s.demo) mic else null, noteStream, store.micThreshold) { stop(showSummary = true) }
            sum != null -> NotesSummaryView(
                ex, sum,
                onRetry = { summary = null },
                onNext = {
                    val i = Exercises.all.indexOf(ex)
                    val next = Exercises.all.getOrNull(i + 1)
                    nav.back()
                    if (next != null) nav.go(Screen.Exercise(next.id))
                },
            )
            else -> NotesSetupView(
                ex, store, startBpm, { startBpm = it }, ramp, { ramp = it }, metronome, { metronome = it }, drums, { drums = it },
                onListen = { start(demo = true) },
                onPlay = { start(demo = false) },
                onCalibrate = { nav.go(Screen.MicSetup) },
                onJam = ex.backing?.let { b -> { nav.go(Screen.Backing(b)) } },
            )
        }
    }
}

@Composable
private fun NotesSetupView(
    ex: Exercise,
    store: ProgressStore,
    startBpm: Int, setStartBpm: (Int) -> Unit,
    ramp: Boolean, setRamp: (Boolean) -> Unit,
    metronome: Boolean, setMetronome: (Boolean) -> Unit,
    drums: Boolean, setDrums: (Boolean) -> Unit,
    onListen: () -> Unit,
    onPlay: () -> Unit,
    onCalibrate: () -> Unit,
    onJam: (() -> Unit)?,
) {
    val phrase = ex.phrase ?: return
    val track = ex.backing?.let { Backings.byId(it) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(ex.description, style = MaterialTheme.typography.bodyLarge)
        Column(
            Modifier
                .fillMaxWidth()
                .background(X.Jaune.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text("💡 Conseil", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
            Text(ex.tip, style = MaterialTheme.typography.bodyLarge)
        }
        if (!store.isMicCalibrated) {
            XCard(onClick = onCalibrate) {
                Text("🎤 Réglage du micro pas encore fait", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
                Text("Sans lui, l'appli peut mal placer tes notes. Touche ici (1 min).", color = X.Texte2)
            }
        }
        XCard {
            Text("La tablature", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
            Text(
                "Chaque ligne est une corde (Mi aigu en haut), le chiffre est la case. 0 = corde à vide.",
                color = X.Texte2, style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            TabStaff(phrase)
            val techs = phrase.techniques - Tech.PICK
            val vib = phrase.notes.any { it.vibrato }
            if (techs.isNotEmpty() || vib) {
                Spacer(Modifier.height(6.dp))
                Text(
                    (techs.map { legend(it) } + if (vib) listOf("~ vibrato") else emptyList()).joinToString("  ·  "),
                    color = X.Texte2, style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(countLine(phrase.stepsPerBeat, phrase.beatsPerBar), color = X.Texte2, style = MaterialTheme.typography.bodyMedium)
        }
        ex.scaleId?.let { id ->
            val sc = Scales.get(id)
            XCard {
                Text(sc.name, color = X.Jaune, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                ScaleDiagram(sc)
                Text(
                    "En orange : la note ${Notes.FR[sc.root]}, la « maison » de la gamme. Les chiffres sont les doigts.",
                    color = X.Texte2, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        XCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tempo de départ", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("$startBpm BPM", color = X.Jaune, style = MaterialTheme.typography.titleLarge)
            }
            Slider(
                value = startBpm.toFloat(),
                onValueChange = { setStartBpm(it.toInt()) },
                valueRange = 30f..ex.targetBpm.toFloat(),
                colors = SliderDefaults.colors(thumbColor = X.Orange, activeTrackColor = X.Orange),
            )
            ToggleRow("Tempo qui monte", "+${ex.rampStep} BPM à chaque reprise de la phrase, jusqu'à ${ex.targetBpm}", ramp, setRamp)
            ToggleRow("Métronome", "Le clic pendant l'exercice (le décompte reste toujours)", metronome, setMetronome)
            ToggleRow(
                "Batterie pendant l'exercice",
                "Plus vivant. Le micro entend aussi la batterie : le placement des notes est alors un peu moins précis.",
                drums, setDrums,
            )
        }
        if (track != null) {
            XCard(onClick = onJam) {
                Text("🥁 Accompagnement : ${track.title}", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
                Text(
                    "« Écouter » joue la phrase avec tout l'accompagnement (batterie, basse, guitare). " +
                        "Touche ici pour improviser librement dessus.",
                    color = X.Texte2,
                )
            }
        }
        Text(
            "Le micro écoute ta guitare : joue chaque note quand elle touche la barre jaune. Il vérifie la note (bonne case, bonne corde) " +
                "et son placement. Les notes liées (hammer-on, pull-off, slide) sont jugées sur la note seulement.",
            color = X.Texte2,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("▶ Écouter", Modifier.weight(1f), onListen)
            PrimaryButton("🎸 À moi !", Modifier.weight(1f), onPlay)
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun legend(t: Tech): String = when (t) {
    Tech.HAMMER -> "h hammer-on"
    Tech.PULL -> "p pull-off"
    Tech.SLIDE_UP, Tech.SLIDE_DOWN -> "/ \\ slide"
    Tech.BEND -> "↑ bend (1 = un ton, ½ = demi-ton)"
    Tech.RELEASE -> "r relâché"
    Tech.PICK -> ""
}

private fun countLine(stepsPerBeat: Int, beats: Int): String = when (stepsPerBeat) {
    2 -> "En croches : " + (1..beats).joinToString(" ") { "$it et" }
    3 -> "En triolets (ou shuffle) : " + (1..beats).joinToString(" ") { "$it-2-3" }
    4 -> "En doubles croches : " + (1..beats).joinToString(" ") { "$it i et a" }
    else -> ""
}

@Composable
private fun NotesRunningView(s: NoteSession, mic: MicListener?, stream: NoteStream, micThreshold: Float, onStop: () -> Unit) {
    var now by remember { mutableLongStateOf(System.nanoTime()) }
    var micLevel by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(s) {
        mic?.onsets?.clear()
        while (true) {
            withFrameNanos { }
            now = System.nanoTime()
            if (mic != null) {
                micLevel = maxOf(mic.detector.takePeak(), micLevel * 0.85f)
                while (true) {
                    val o = mic.onsets.poll() ?: break
                    if (s.countInBeat(o.nanos) == null) s.onOnset(o.nanos)
                }
            }
            s.tick(now)
        }
    }
    val countIn = s.countInBeat(now)
    val bpm = s.currentBpm(now)
    val fb = s.lastFeedback

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("$bpm", color = X.Jaune, fontSize = 30.sp, style = MaterialTheme.typography.headlineLarge)
                Text("BPM", color = X.Texte2, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(16.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (s.demo) {
                    Text("Écoute et suis la tablature", color = X.Texte2, textAlign = TextAlign.Center)
                } else if (fb != null && now - fb.atNanos < 900_000_000L) {
                    val ev = fb.event
                    val j = ev.result
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (j == Judgement.MISS) {
                            val heard = ev.heard
                            Text(if (heard != null) "Fausse note" else "Pas entendue", color = X.Rouge, fontSize = 22.sp)
                            if (heard != null) {
                                Text(
                                    "${Notes.nameFr(heard)} au lieu de ${Notes.nameFr(ev.note.targetMidi)}",
                                    color = X.Texte2, textAlign = TextAlign.Center,
                                )
                            }
                        } else if (j != null) {
                            Text(j.label, color = X.judgement(j), fontSize = 22.sp)
                            if (ev.note.tech.picked && j != Judgement.PERFECT) Text("${abs(ev.deltaMs)} ms", color = X.Texte2)
                        }
                    }
                }
            }
            if (!s.demo) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("${s.stats.noteAccuracy} %", fontSize = 22.sp, style = MaterialTheme.typography.headlineSmall)
                    Text("NOTES JUSTES", color = X.Texte2, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(230.dp)
                .padding(vertical = 8.dp)
                .background(X.Carte, RoundedCornerShape(20.dp)),
        ) {
            TabLane(s, now, Modifier.fillMaxSize())
            if (countIn != null) {
                Text(
                    if (countIn == 0) "Prêt ?" else "$countIn",
                    color = X.OrangeTexte,
                    fontSize = 56.sp,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        if (!s.demo) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatChip("Pile", s.stats.perfect, X.Vert)
                StatChip("Avance", s.stats.early, X.Bleu)
                StatChip("Retard", s.stats.late, X.Orange)
                StatChip("Fausses", s.stats.missed, X.Rouge)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val (chord, next) = s.chordAt(now)
            if (chord != null) {
                Text("Accord : $chord", color = X.Jaune, fontSize = 24.sp, style = MaterialTheme.typography.headlineSmall)
                if (next != null && next != chord) Text("Ensuite : $next", color = X.Texte2)
                Spacer(Modifier.height(8.dp))
            }
            if (mic != null) {
                if (!mic.active && System.currentTimeMillis() - s.startedAtMillis > 1500) {
                    Text("Le micro n'a pas pu démarrer : vérifie l'autorisation micro dans les réglages Android.", color = X.OrangeTexte)
                } else {
                    val p = stream.latest()
                    val heard = if (p != null && System.nanoTime() - p.atNanos < 250_000_000L && p.clarity > 0.7) Notes.nameFr(Math.round(p.midi).toInt()) else "—"
                    Text("J'entends : $heard", color = X.Texte2, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LevelMeter(micLevel, micThreshold)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        PrimaryButton("■ Arrêter", Modifier.fillMaxWidth(), onStop)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun NotesSummaryView(ex: Exercise, sum: NotesSummary, onRetry: () -> Unit, onNext: () -> Unit) {
    val r = sum.record
    val st = sum.stats
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            "${st.noteAccuracy} %",
            fontSize = 64.sp,
            color = if (st.noteAccuracy >= 80) X.Vert else X.Jaune,
            style = MaterialTheme.typography.headlineLarge,
        )
        Text("de notes justes (${st.notesOk} sur ${st.judged}) · jusqu'à ${r.bpm} BPM", color = X.Texte2, textAlign = TextAlign.Center)
        Text(
            "Note globale (justesse et placement) : ${r.accuracy} %",
            color = if (r.accuracy >= 80) X.Vert else X.Jaune,
            style = MaterialTheme.typography.titleMedium,
        )
        XCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatChip("Pile", st.perfect, X.Vert)
                StatChip("Avance", st.early, X.Bleu)
                StatChip("Retard", st.late, X.Orange)
                StatChip("Fausses", st.missed, X.Rouge)
            }
        }
        XCard {
            Text("🎧 Ton placement", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(placementAdvice(r.meanDeltaMs).replace("gratter", "jouer"), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(10.dp))
            Text("➡️ La suite", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    st.noteAccuracy >= 90 && r.bpm >= ex.targetBpm -> "Objectif atteint ! Passe à l'exercice suivant, et garde celui-ci pour t'échauffer."
                    st.noteAccuracy >= 90 -> "Excellent. Recommence en partant de quelques BPM plus haut."
                    st.noteAccuracy >= 75 -> "Bien joué. Refais-le au même tempo pour le rendre automatique."
                    else -> "Baisse le tempo de départ et regarde bien la tablature : la bonne case sur la bonne corde d'abord, la vitesse ensuite."
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            if (st.missed > 0 && st.noteAccuracy < 80) {
                Spacer(Modifier.height(10.dp))
                Text("🖐️ Les fausses notes", color = X.Jaune, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Vérifie l'accordage, appuie juste derrière la frette et laisse chaque note sonner jusqu'à la suivante. " +
                        "Pour les bends, écoute la note visée et monte jusqu'à elle.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("↻ Recommencer", Modifier.weight(1f), onRetry)
            val isLast = Exercises.all.lastOrNull() == ex
            PrimaryButton(if (isLast) "Retour à la liste" else "Exercice suivant", Modifier.weight(1f), onNext)
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** NoteStream branché sur le micro tant que l'écran est affiché. */
@Composable
fun rememberNoteStream(mic: MicListener): NoteStream {
    val ns = remember { NoteStream(mic.sampleRate) }
    DisposableEffect(mic) {
        mic.consumers.add(ns)
        onDispose { mic.consumers.remove(ns) }
    }
    return ns
}
