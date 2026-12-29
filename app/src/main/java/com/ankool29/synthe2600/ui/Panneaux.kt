package com.ankool29.synthe2600.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ankool29.synthe2600.Etat
import com.ankool29.synthe2600.modele.Genre
import com.ankool29.synthe2600.modele.Module
import com.ankool29.synthe2600.modele.Reglage

@Composable
fun Panneau(m: Module, etat: Etat, modifier: Modifier) {
    Column(modifier.fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(Panneau).padding(horizontal = 4.dp, vertical = 3.dp)) {
        // La largeur minimale laisse la place au titre des petits panneaux
        val large = maxOf(m.reglages.size * 46, m.titre.length * 8 + 8)
        Texte(m.titre, Modifier.width(large.dp), Color(m.couleur), 11.sp, gras = true)
        Row(Modifier.width(large.dp).weight(1f)) {
            for (r in m.reglages) {
                val place = Modifier.weight(1f).fillMaxHeight()
                if (r.genre == Genre.LEVIER) Levier(r, m, etat, place) else Curseur(r, m, etat, place)
            }
        }
    }
}

@Composable
private fun Nom(r: Reglage) = Box(Modifier.fillMaxWidth().height(23.dp), contentAlignment = Alignment.TopCenter) { Texte(r.nom, couleur = Clair, taille = 9.sp, lignes = 2) }

/** Curseur vertical : glisser n'importe où dans la colonne, double toucher pour la valeur de départ. */
@Composable
private fun Curseur(r: Reglage, m: Module, etat: Etat, modifier: Modifier) {
    val couleur = Color(m.couleur)
    Column(
        modifier
            .semantics { contentDescription = "${m.titre} ${r.nom.replace("\n", " ")}" }
            .pointerInput(r) {
                detectTapGestures(onDoubleTap = { etat[r] = r.depart; etat.touche = r }, onTap = { etat.touche = r })
            }
            .pointerInput(r) {
                var x = 0f
                detectVerticalDragGestures(onDragStart = { x = etat[r]; etat.touche = r }) { ev, dy ->
                    ev.consume()
                    x = (x - dy / (size.height - 45.dp.toPx())).coerceIn(0f, 1f)
                    // Accord grossier par demi-tons, sauf en basse fréquence ; cran au centre de FINE
                    etat[r] = when {
                        r.genre == Genre.FREQ && !etat.enLf(r) -> Reglage.demiTon(x)
                        r.genre == Genre.FINE && x in .49f.. .51f -> .5f
                        else -> x
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val x = etat[r]
            val h = 18.dp.toPx()
            val haut = h / 2 + 3.dp.toPx()
            val course = size.height - 2 * haut
            val c = size.width / 2
            val y = haut + course * (1 - x)
            for (g in 0..10) {
                val l = (if (g % 5 == 0) 15 else 11).dp.toPx()
                val gy = haut + course * g / 10
                drawLine(Trait, Offset(c - l, gy), Offset(c + l, gy), 1.dp.toPx())
            }
            val f = 5.dp.toPx()
            drawRoundRect(Color(0xFF0B0C0E), Offset(c - f / 2, haut - f), Size(f, course + 2 * f), CornerRadius(f / 2))
            // Partie allumée : depuis le bas, ou depuis le centre pour FINE
            val origine = if (r.genre == Genre.FINE) haut + course / 2 else haut + course
            drawLine(couleur, Offset(c, origine), Offset(c, y), 2.5.dp.toPx())
            val l = 13.dp.toPx()
            drawRoundRect(Color(0x66000000), Offset(c - l, y - h / 2 + 2.dp.toPx()), Size(2 * l, h), CornerRadius(3.dp.toPx()))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF6B727B), Color(0xFF2E3238)), y - h / 2, y + h / 2), Offset(c - l, y - h / 2), Size(2 * l, h), CornerRadius(3.dp.toPx()))
            drawLine(if (x > 0f) couleur else Clair, Offset(c - l, y), Offset(c + l, y), 2.dp.toPx())
        }
        Nom(r)
    }
}

/** Levier à deux positions : toucher pour basculer. */
@Composable
private fun Levier(r: Reglage, m: Module, etat: Etat, modifier: Modifier) {
    Column(
        modifier.clickable { etat[r] = if (etat[r] > .5f) 0f else 1f; etat.touche = r }.semantics { contentDescription = "${m.titre} ${r.nom}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val enHaut = etat[r] > .5f
        Column(Modifier.weight(1f), verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Texte(r.haut, couleur = if (enHaut) Color(m.couleur) else Gris, taille = 9.sp, gras = enHaut)
            Canvas(Modifier.width(24.dp).height(46.dp).padding(vertical = 3.dp)) {
                val l = 14.dp.toPx()
                drawRoundRect(Color(0xFF0B0C0E), Offset((size.width - l) / 2, 0f), Size(l, size.height), CornerRadius(l / 2))
                val y = if (enHaut) l / 2 else size.height - l / 2
                drawCircle(Color(m.couleur), l / 2 - 1.dp.toPx(), Offset(size.width / 2, y))
            }
            Texte(r.bas, couleur = if (enHaut) Gris else Color(m.couleur), taille = 9.sp, gras = !enHaut)
        }
        Nom(r)
    }
}
