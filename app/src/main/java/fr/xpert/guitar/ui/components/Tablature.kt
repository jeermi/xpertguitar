package fr.xpert.guitar.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import fr.xpert.guitar.music.Notes
import fr.xpert.guitar.music.Phrase
import fr.xpert.guitar.music.ScaleBox
import fr.xpert.guitar.music.TabNote
import fr.xpert.guitar.music.Tech
import fr.xpert.guitar.practice.NoteSession
import fr.xpert.guitar.ui.theme.X

/** Ordonnée de la corde [string] (0 = Mi grave, en bas ; 5 = Mi aigu, en haut), comme une tablature. */
private fun stringY(string: Int, top: Float, gap: Float) = top + (5 - string) * gap

/** Une note de tablature : le numéro de case dans une pastille posée sur la corde. */
private fun DrawScope.tabNote(tm: TextMeasurer, n: TabNote, x: Float, y: Float, gap: Float, color: Color, bg: Color) {
    val txt = n.fret.toString()
    val w = gap * (if (txt.length > 1) 1.25f else 0.9f)
    val h = gap * 0.9f
    drawRoundRect(bg, Offset(x - w / 2, y - h / 2), Size(w, h), CornerRadius(h * 0.3f))
    label(tm, txt, x, y + gap * 0.27f, gap * 0.72f, color)
    // Bend : flèche vers le haut et l'amplitude
    if (n.tech == Tech.BEND || n.tech == Tech.RELEASE) {
        val x0 = x + w / 2 + gap * 0.1f
        val up = n.tech == Tech.BEND
        val p = Path().apply {
            moveTo(x0, if (up) y else y - gap * 0.9f)
            quadraticBezierTo(x0 + gap * 0.5f, if (up) y else y - gap * 0.9f, x0 + gap * 0.5f, if (up) y - gap * 0.9f else y)
        }
        drawPath(p, X.Jaune, style = Stroke(gap * 0.08f))
        val tipY = if (up) y - gap * 0.9f else y
        val dir = if (up) 1f else -1f
        val head = Path().apply {
            moveTo(x0 + gap * 0.5f, tipY - dir * gap * 0.05f)
            lineTo(x0 + gap * 0.32f, tipY + dir * gap * 0.22f)
            lineTo(x0 + gap * 0.68f, tipY + dir * gap * 0.22f)
            close()
        }
        drawPath(head, X.Jaune)
        if (up) label(tm, if (n.bend == 1) "½" else "1", x0 + gap * 0.5f, y - gap * 1.05f, gap * 0.5f, X.Jaune)
    }
    if (n.vibrato) {
        val vy = y - gap * 0.75f
        val p = Path().apply {
            moveTo(x - w / 2, vy)
            var k = 0
            var xx = x - w / 2
            while (xx < x + w / 2 + gap * 0.6f) {
                val nx = xx + gap * 0.2f
                quadraticBezierTo((xx + nx) / 2, vy + if (k % 2 == 0) -gap * 0.15f else gap * 0.15f, nx, vy)
                xx = nx; k++
            }
        }
        drawPath(p, X.Jaune, style = Stroke(gap * 0.07f))
    }
}

/** Liaison entre deux notes : arc + « h » / « p », ou trait de slide. */
private fun DrawScope.tabLink(tm: TextMeasurer, n: TabNote, prevX: Float, x: Float, y: Float, gap: Float) {
    if (x - prevX > gap * 14) return
    when (n.tech) {
        Tech.HAMMER, Tech.PULL -> {
            val p = Path().apply {
                moveTo(prevX, y - gap * 0.5f)
                quadraticBezierTo((prevX + x) / 2, y - gap * 1.05f, x, y - gap * 0.5f)
            }
            drawPath(p, X.Texte2, style = Stroke(gap * 0.06f))
            label(tm, n.tech.symbol, (prevX + x) / 2, y - gap * 0.85f, gap * 0.5f, X.Jaune)
        }
        Tech.SLIDE_UP, Tech.SLIDE_DOWN -> {
            val up = n.tech == Tech.SLIDE_UP
            val a = prevX + gap * 0.55f
            val b = x - gap * 0.55f
            if (b > a) drawLine(
                X.Jaune, Offset(a, y + if (up) gap * 0.25f else -gap * 0.25f), Offset(b, y + if (up) -gap * 0.25f else gap * 0.25f),
                gap * 0.08f, StrokeCap.Round,
            )
        }
        else -> {}
    }
}

private fun DrawScope.strings(top: Float, gap: Float, from: Float, to: Float) {
    for (s in 0..5) {
        val y = stringY(s, top, gap)
        drawLine(X.CarteBord, Offset(from, y), Offset(to, y), if (s < 3) 2.4f else 1.6f)
    }
}

/**
 * Tablature qui défile de droite à gauche pendant l'exercice. La barre jaune est l'instant présent :
 * on joue la note quand elle la touche. Les notes jugées prennent la couleur du verdict.
 */
@Composable
fun TabLane(s: NoteSession, nowNanos: Long, modifier: Modifier = Modifier) {
    val tm = rememberTextMeasurer()
    Canvas(modifier) { drawTabLane(tm, s, nowNanos) }
}

private const val FUTURE_NS = 3_000_000_000.0

private fun DrawScope.drawTabLane(tm: TextMeasurer, s: NoteSession, now: Long) {
    val w = size.width
    val h = size.height
    val nowX = w * 0.22f
    val pxPerNs = (w - nowX) / FUTURE_NS
    fun xOf(t: Long) = nowX + ((t - now) * pxPerNs).toFloat()
    val top = h * 0.2f
    val gap = (h * 0.72f) / 5f

    for (b in s.beatMarks) {
        if (b.number != 1) continue
        val x = xOf(s.frameNanos(b.frame))
        if (x < -10 || x > w + 10) continue
        drawLine(X.CarteBord, Offset(x, top), Offset(x, top + 5 * gap), 3f)
    }
    strings(top, gap, 0f, w)
    // Noms des cordes à gauche
    for (st in 0..5) label(tm, Notes.EN[Notes.pc(Notes.STANDARD_TUNING[st])].lowercase().let { if (st == 0) it.uppercase() else it },
        gap * 0.35f, stringY(st, top, gap) + gap * 0.18f, gap * 0.45f, X.Texte2)

    var prevX = Float.NaN
    var prevString = -1
    for (ev in s.events) {
        val t = s.frameNanos(ev.frame)
        val x = xOf(t)
        if (x > w + 40) break
        if (x >= -40 && !prevX.isNaN() && prevString == ev.note.string && !ev.note.tech.picked) {
            tabLink(tm, ev.note, prevX, x, stringY(ev.note.string, top, gap), gap)
        }
        prevX = x
        prevString = ev.note.string
        if (x < -40) continue
        val color = ev.result?.let { X.judgement(it) } ?: if (t < now) X.Texte2 else X.Texte
        tabNote(tm, ev.note, x, stringY(ev.note.string, top, gap), gap, color, X.Fond)
    }

    drawLine(X.Jaune, Offset(nowX, top - gap * 0.6f), Offset(nowX, top + 5.6f * gap), 5f)
    drawRect(Color(0xCC1F1F53), Offset.Zero, Size(w * 0.03f, h))
}

/**
 * Tablature fixe d'une phrase (écran de préparation, leçons) : une ou deux mesures par ligne.
 */
@Composable
fun TabStaff(phrase: Phrase, modifier: Modifier = Modifier) {
    val tm = rememberTextMeasurer()
    val perRow = if (phrase.stepsPerBar >= 12) 1 else 2
    val rows = (phrase.bars + perRow - 1) / perRow
    Canvas(modifier.fillMaxWidth().height((rows * 96).dp)) { drawStaff(tm, phrase, perRow, rows) }
}

private fun DrawScope.drawStaff(tm: TextMeasurer, p: Phrase, perRow: Int, rows: Int) {
    val w = size.width
    val rowH = size.height / rows
    val gap = rowH * 0.13f
    val left = gap * 1.1f
    val stepW = (w - left - gap * 0.6f) / (perRow * p.stepsPerBar)
    var prevX = Float.NaN
    var prevString = -1
    var prevRow = -1
    for (r in 0 until rows) {
        val top = r * rowH + rowH * 0.25f
        val barsHere = minOf(perRow, p.bars - r * perRow)
        strings(top, gap, left - gap * 0.4f, left + barsHere * p.stepsPerBar * stepW)
        for (b in 0..barsHere) {
            val x = left - gap * 0.4f + b * p.stepsPerBar * stepW
            drawLine(X.Texte2, Offset(x, top), Offset(x, top + 5 * gap), 2f)
        }
        label(tm, "T", gap * 0.4f, top + 1.6f * gap, gap * 0.8f, X.Texte2)
        label(tm, "A", gap * 0.4f, top + 2.7f * gap, gap * 0.8f, X.Texte2)
        label(tm, "B", gap * 0.4f, top + 3.8f * gap, gap * 0.8f, X.Texte2)
    }
    for (n in p.notes) {
        val bar = n.step / p.stepsPerBar
        val row = bar / perRow
        val inRow = n.step - row * perRow * p.stepsPerBar
        val x = left + (inRow + 0.5f) * stepW
        val top = row * rowH + rowH * 0.25f
        val y = stringY(n.string, top, gap)
        if (row == prevRow && prevString == n.string && !n.tech.picked) tabLink(tm, n, prevX, x, y, gap * 1.0f)
        tabNote(tm, n, x, y, gap * 1.0f, X.Texte, X.Carte)
        prevX = x; prevString = n.string; prevRow = row
    }
}

/**
 * Position de gamme sur le manche, vue comme une tablature (Mi aigu en haut) :
 * pastilles numérotées = doigt conseillé, pastilles orange = fondamentale.
 */
@Composable
fun ScaleDiagram(scale: ScaleBox, modifier: Modifier = Modifier) {
    val tm = rememberTextMeasurer()
    Canvas(modifier.fillMaxWidth().aspectRatio(1.9f)) { drawScale(tm, scale) }
}

private fun DrawScope.drawScale(tm: TextMeasurer, sc: ScaleBox) {
    val w = size.width
    val h = size.height
    val first = maxOf(1, sc.minFret)
    val last = maxOf(first + 3, sc.maxFret)
    val open = sc.minFret == 0
    val left = w * (if (open) 0.12f else 0.06f)
    val right = w * 0.97f
    val top = h * 0.12f
    val gap = h * 0.7f / 5f
    val fretW = (right - left) / (last - first + 1)
    strings(top, gap, left, right)
    // Frettes (le sillet est épais si on est en bas du manche)
    for (f in 0..(last - first + 1)) {
        val x = left + f * fretW
        val nut = f == 0 && first == 1
        drawLine(if (nut) X.Texte else X.Texte2, Offset(x, top), Offset(x, top + 5 * gap), if (nut) 7f else 2f)
    }
    for (f in first..last) {
        label(tm, "$f", left + (f - first + 0.5f) * fretW, top + 5 * gap + gap * 0.95f, gap * 0.55f, X.Texte2)
    }
    for ((s, f) in sc.notes) {
        val y = stringY(s, top, gap)
        val x = if (f == 0) left - w * 0.06f else left + (f - first + 0.5f) * fretW
        val root = sc.isRoot(s, f)
        val r = gap * 0.42f
        if (f == 0) {
            drawCircle(if (root) X.Orange else X.Texte, r * 0.8f, Offset(x, y), style = Stroke(gap * 0.1f))
        } else {
            drawCircle(if (root) X.Orange else X.Jaune, r, Offset(x, y))
            label(tm, "${sc.finger(f)}", x, y + gap * 0.2f, gap * 0.55f, X.Fond)
        }
    }
}
