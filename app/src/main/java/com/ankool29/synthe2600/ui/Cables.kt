package com.ankool29.synthe2600.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ankool29.synthe2600.Etat
import com.ankool29.synthe2600.modele.Entree
import com.ankool29.synthe2600.modele.Module
import com.ankool29.synthe2600.modele.Prise
import com.ankool29.synthe2600.modele.Sortie
import com.ankool29.synthe2600.modele.entrees
import com.ankool29.synthe2600.modele.sorties

private val PALETTE = listOf(0xFFFF6B5E, 0xFF5AB0FF, 0xFFFFD24A, 0xFF6EDC82, 0xFFFF8AD0, 0xFFFFFFFF, 0xFFFF9A3D).map { Color(it) }

/** Couleur du câble, fixée par l'entrée : deux entrées voisines n'ont jamais la même. */
fun couleurCable(e: Entree) = PALETTE[e.ordinal % PALETTE.size]

fun DrawScope.dessinerPrise(p: Prise, etat: Etat, centre: Offset, r: Float) {
    val cable = (p as? Entree)?.takeIf { it in etat.cables }
    val anneau = when {
        etat.choisie == p || etat.compatible(p) -> Ambre
        cable != null -> couleurCable(cable)
        p is Sortie -> Color(p.module.couleur)
        else -> Color(0xFF8A9099)
    }
    if (etat.choisie == p || etat.compatible(p)) drawCircle(Ambre.copy(alpha = if (etat.choisie == p) .5f else .22f), r * 1.45f, centre)
    drawCircle(anneau, r, centre)
    // Les sorties ont une collerette claire, les entrées sont grises et plus fines
    drawCircle(Color(0xFF1B1E22), r * (if (p is Sortie) .62f else .78f), centre)
    drawCircle(Color(0xFF050607), r * .45f, centre)
}

fun DrawScope.dessinerCable(a: Offset, b: Offset, couleur: Color, r: Float, creux: Float, opacite: Float) {
    val chemin = Path().apply {
        moveTo(a.x, a.y)
        quadraticTo((a.x + b.x) / 2, maxOf(a.y, b.y) + creux, b.x, b.y)
    }
    drawPath(chemin, Color.Black.copy(alpha = opacite * .5f), style = Stroke(r * .62f, cap = StrokeCap.Round))
    drawPath(chemin, couleur.copy(alpha = opacite), style = Stroke(r * .38f, cap = StrokeCap.Round))
    for (p in listOf(a, b)) {
        drawCircle(couleur, r * .6f, p)
        drawCircle(Color(0xFF17191C), r * .22f, p)
    }
}

/** Place de chaque module et de chaque prise dans la vue d'ensemble. */
class PlanPrises(largeur: Float, hauteur: Float, private val dp: Float) {
    val modules = LinkedHashMap<Module, Rect>()
    val prises = LinkedHashMap<Prise, Offset>()
    val pas: Float

    init {
        val rangs = listOf(
            listOf(Module.PREAMP, Module.LAG, Module.VCO1, Module.VCO2),
            listOf(Module.VCO3, Module.VCF, Module.ADSR, Module.AR),
            listOf(Module.RING, Module.VCA, Module.MIXER, Module.REVERB, Module.NOISE, Module.SH),
            listOf(Module.INV1, Module.INV2, Module.SWITCH, Module.CLAVIER),
        )
        val ecart = 5 * dp
        fun nb(m: Module) = m.entrees.size + m.sorties.size
        val h = (hauteur - ecart * (rangs.size - 1)) / rangs.size
        pas = rangs.minOf { rang -> (largeur - ecart * (rang.size - 1)) / rang.sumOf(::nb) }
        rangs.forEachIndexed { i, rang ->
            val p = (largeur - ecart * (rang.size - 1)) / rang.sumOf(::nb)
            var x = 0f
            val y = i * (h + ecart)
            for (m in rang) {
                val l = nb(m) * p
                modules[m] = Rect(x, y, x + l, y + h)
                (m.entrees + m.sorties).forEachIndexed { k, prise -> prises[prise] = Offset(x + (k + .5f) * p, y + TITRE * dp + (h - (TITRE + 24) * dp) * .45f) }
                x += l + ecart
            }
        }
    }

    fun priseSous(o: Offset): Prise? = prises.minByOrNull { (it.value - o).getDistanceSquared() }?.takeIf { (it.value - o).let { d -> kotlin.math.abs(d.x) < 24 * dp && kotlin.math.abs(d.y) < 32 * dp } }?.key

    fun titreSous(o: Offset): Module? = modules.entries.find { o in it.value && o.y < it.value.top + TITRE * dp }?.key

    companion object { const val TITRE = 19f }
}

/** Vue d'ensemble : toutes les prises sur un écran. Toucher deux prises, ou glisser de l'une à l'autre. */
@Composable
fun VueCables(etat: Etat, ouvrir: (Module) -> Unit, modifier: Modifier) {
    val mesure = rememberTextMeasurer(256)
    var tire by remember { mutableStateOf<Pair<Prise, Offset>?>(null) } // bout fixe du câble tiré, et doigt
    Canvas(
        modifier.semantics { contentDescription = "Toutes les prises" }.pointerInput(Unit) {
            awaitEachGesture {
                val bas = awaitFirstDown()
                val plan = PlanPrises(size.width.toFloat(), size.height.toFloat(), density)
                val depart = plan.priseSous(bas.position)
                val titre = plan.titreSous(bas.position)
                var ici = bas.position
                var glisse = false
                // Tirer sur une entrée déjà câblée débranche ce bout : l'autre reste dans sa sortie
                val prisEn = (depart as? Entree)?.takeIf { it in etat.cables }
                val fixe: Prise? = prisEn?.let { etat.cables[it] } ?: depart
                try {
                    while (true) {
                        val c = awaitPointerEvent().changes.find { it.id == bas.id } ?: return@awaitEachGesture
                        ici = c.position
                        if (!glisse && (ici - bas.position).getDistance() > viewConfiguration.touchSlop) glisse = true
                        c.consume()
                        if (!c.pressed) break
                        if (glisse && fixe != null) tire = fixe to ici
                    }
                    val arrivee = plan.priseSous(ici)
                    when {
                        !glisse && titre != null -> ouvrir(titre)
                        !glisse -> if (depart != null) etat.toucher(depart) else etat.choisie = null
                        fixe == null || arrivee == depart -> {}
                        fixe is Sortie && arrivee is Entree -> { if (prisEn != null) etat.debrancher(prisEn); etat.brancher(arrivee, fixe) }
                        fixe is Entree && arrivee is Sortie -> etat.brancher(fixe, arrivee)
                        prisEn != null && arrivee is Sortie -> etat.brancher(prisEn, arrivee)
                        prisEn != null -> etat.debrancher(prisEn)
                    }
                } finally { tire = null }
            }
        },
    ) {
        val plan = PlanPrises(size.width, size.height, density)
        val r = 12.dp.toPx()
        fun texte(t: String, x: Float, y: Float, couleur: Color, taille: Float, gras: Boolean = false) {
            val m = mesure.measure(t, TextStyle(color = couleur, fontSize = taille.sp, lineHeight = (taille * 1.1f).sp, fontWeight = if (gras) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center))
            drawText(m, topLeft = Offset(x - m.size.width / 2, y))
        }
        for ((m, b) in plan.modules) {
            drawRoundRect(Panneau, b.topLeft, b.size, CornerRadius(8.dp.toPx()))
            // Fond des sorties, pour les distinguer d'un coup d'œil
            if (m.sorties.isNotEmpty()) {
                val x = plan.prises.getValue(m.sorties[0]).x - (b.width / (m.entrees.size + m.sorties.size)) / 2
                drawRoundRect(Color(m.couleur).copy(alpha = .12f), Offset(x, b.top + PlanPrises.TITRE.dp.toPx()), Size(b.right - x, b.height - PlanPrises.TITRE.dp.toPx()), CornerRadius(8.dp.toPx()))
            }
            texte((if (b.width > (m.titre.length * 8 + 16).dp.toPx()) m.titre else m.court) + if (b.width > 60.dp.toPx()) "  ›" else "", b.center.x, b.top + 3.dp.toPx(), Color(m.couleur), 11f, true)
        }
        for ((p, o) in plan.prises) {
            dessinerPrise(p, etat, o, r)
            val nom = when (p) {
                is Entree -> p.etiquette(etat.source(p))
                is Sortie -> p.ici
            }
            texte(nom, o.x, o.y + r + 3.dp.toPx(), if (p is Entree && p in etat.cables) couleurCable(p) else Clair, 9f, p is Sortie)
        }
        val creux = 26.dp.toPx()
        val libre = (etat.choisie as? Entree)?.takeIf { it in etat.cables }
        for ((e, s) in etat.cables) dessinerCable(plan.prises.getValue(s), plan.prises.getValue(e), couleurCable(e), r, creux, if (libre == null || libre == e) .85f else .3f)
        tire?.let { (p, o) -> dessinerCable(plan.prises.getValue(p), o, Ambre, r, creux, .95f) }
    }
}
