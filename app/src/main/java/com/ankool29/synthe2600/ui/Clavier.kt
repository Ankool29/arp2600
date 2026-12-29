package com.ankool29.synthe2600.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val BLANCHES = intArrayOf(0, 2, 4, 5, 7, 9, 11)
private const val NB_BLANCHES = 15
private const val HAUT_NOIRE = .6f

/** Demi-ton de la touche sous le doigt, compté depuis le do de gauche. */
internal fun toucheSous(x: Float, y: Float, largeur: Float, hauteur: Float): Int {
    val l = largeur / NB_BLANCHES
    if (y < hauteur * HAUT_NOIRE) {
        val bord = Math.round(x / l) // limite entre deux touches blanches
        if (bord in 1 until NB_BLANCHES && kotlin.math.abs(x - bord * l) < l * .32f && (bord - 1) % 7 != 2 && (bord - 1) % 7 != 6) return blanche(bord - 1) + 1
    }
    return blanche((x / l).toInt().coerceIn(0, NB_BLANCHES - 1))
}

private fun blanche(i: Int) = i / 7 * 12 + BLANCHES[i % 7]

/** Deux octaves. Plusieurs doigts, et on peut glisser d'une touche à l'autre. */
@Composable
fun Clavier(octave: Int, note: (Int, Boolean) -> Unit, modifier: Modifier) {
    val doigts = remember { mutableStateMapOf<Long, Int>() }
    val base by rememberUpdatedState(octave)
    val jouer by rememberUpdatedState(note)
    val mesure = rememberTextMeasurer()
    DisposableEffect(Unit) { onDispose { doigts.values.toList().forEach { jouer(it, false) }; doigts.clear() } }
    Canvas(
        modifier.semantics { contentDescription = "Clavier" }.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent()
                    for (c in ev.changes) {
                        val id = c.id.value
                        val avant = doigts[id]
                        if (!c.pressed) {
                            if (avant != null) { doigts.remove(id); if (avant !in doigts.values) jouer(avant, false) }
                        } else if (c.changedToDownIgnoreConsumed() || avant != null) {
                            val n = base + toucheSous(c.position.x, c.position.y, size.width.toFloat(), size.height.toFloat())
                            if (n != avant) {
                                val deja = n in doigts.values
                                doigts[id] = n
                                if (!deja) jouer(n, true)
                                if (avant != null && avant !in doigts.values) jouer(avant, false)
                            }
                        }
                        c.consume()
                    }
                }
            }
        },
    ) {
        val l = size.width / NB_BLANCHES
        val r = CornerRadius(4.dp.toPx())
        for (i in 0 until NB_BLANCHES) {
            val n = octave + blanche(i)
            drawRoundRect(if (n in doigts.values) Ambre else Clair, Offset(i * l + 1.dp.toPx(), 0f), Size(l - 2.dp.toPx(), size.height), r)
            if (i % 7 == 0) {
                val t = mesure.measure("C${n / 12 - 1}", TextStyle(color = Color(0xFF6B6F75), fontSize = 10.sp))
                drawText(t, topLeft = Offset(i * l + (l - t.size.width) / 2, size.height - t.size.height - 4.dp.toPx()))
            }
        }
        for (i in 0 until NB_BLANCHES - 1) if (i % 7 != 2 && i % 7 != 6) {
            val n = octave + blanche(i) + 1
            drawRoundRect(if (n in doigts.values) Ambre else Fond, Offset((i + 1) * l - l * .3f, 0f), Size(l * .6f, size.height * HAUT_NOIRE), r)
        }
    }
}
