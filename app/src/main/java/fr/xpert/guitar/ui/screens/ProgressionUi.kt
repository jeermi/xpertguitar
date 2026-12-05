package fr.xpert.guitar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import fr.xpert.guitar.data.ProgressStore
import fr.xpert.guitar.practice.ExStatus
import fr.xpert.guitar.practice.Exercise
import fr.xpert.guitar.practice.Exercises
import fr.xpert.guitar.practice.Progression
import fr.xpert.guitar.ui.Nav
import fr.xpert.guitar.ui.Screen
import fr.xpert.guitar.ui.components.PrimaryButton
import fr.xpert.guitar.ui.components.SecondaryButton
import fr.xpert.guitar.ui.theme.X

/** Bandeau coloré : titre + texte. */
@Composable
fun Banner(title: String, text: String, color: Color, titleColor: Color = color) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(title, color = titleColor, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(2.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = X.Texte)
    }
}

/** Sur l'écran de préparation : l'objectif à atteindre pour valider l'exercice (ou « validé »). */
@Composable
fun RequirementBanner(ex: Exercise, store: ProgressStore) {
    if (ex.level == Exercises.WARMUP) return
    val passed = remember(ex.id) { ex.id in Progression.passedIds(store.history()) }
    if (passed) {
        Banner("✔ Exercice validé", "Tu peux le rejouer autant que tu veux pour t'améliorer.", X.Vert)
    } else {
        Banner("🎯 Objectif pour débloquer la suite", Progression.requirement(ex), X.Orange, X.OrangeTexte)
    }
}

/** Fin de séance : l'exercice est-il validé, et qu'est-ce que ça débloque ? À placer sous le score. */
@Composable
fun ValidationBanner(ex: Exercise, store: ProgressStore) {
    if (ex.level == Exercises.WARMUP) return
    val passed = Progression.passedIds(store.history())
    val next = Exercises.next(ex)
    when {
        ex.id in passed && next != null && next.level != ex.level ->
            Banner("🏆 Niveau ${ex.level} terminé !", "Le niveau ${next.level} est débloqué : ${Exercises.levelName(next.level)}.", X.Vert)
        ex.id in passed && next != null -> Banner("✔ Exercice validé", "« ${next.title} » est débloqué.", X.Vert)
        ex.id in passed -> Banner("🏆 Parcours terminé !", "Tu as validé tous les exercices. Bravo !", X.Vert)
        else -> Banner("Pas encore validé", "Objectif : ${Progression.requirement(ex)}", X.Orange, X.OrangeTexte)
    }
}

/** « Recommencer » et « Exercice suivant » (seulement si le suivant est ouvert, sinon retour à la liste). */
@Composable
fun SummaryButtons(ex: Exercise, store: ProgressStore, nav: Nav, onRetry: () -> Unit) {
    val passed = Progression.passedIds(store.history())
    val next = Exercises.next(ex)
    val nextOpen = next != null && Progression.status(next, passed, store.forcedUnlocks()) != ExStatus.LOCKED
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SecondaryButton("↻ Recommencer", Modifier.weight(1f), onRetry)
        if (next != null && nextOpen) {
            PrimaryButton("Exercice suivant", Modifier.weight(1f)) {
                nav.back()
                nav.go(Screen.Exercise(next.id))
            }
        } else {
            PrimaryButton("Retour à la liste", Modifier.weight(1f)) { nav.back() }
        }
    }
}
