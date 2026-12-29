package com.ankool29.synthe2600.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ankool29.synthe2600.Etat
import com.ankool29.synthe2600.Presets
import com.ankool29.synthe2600.VueRec
import com.ankool29.synthe2600.modele.Entree
import com.ankool29.synthe2600.modele.Module
import com.ankool29.synthe2600.modele.ONGLETS
import com.ankool29.synthe2600.modele.Reglage
import com.ankool29.synthe2600.modele.Sortie
import kotlinx.coroutines.launch

val Fond = Color(0xFF17191C)
val Panneau = Color(0xFF24272C)
val Trait = Color(0xFF4A5058)
val Clair = Color(0xFFE8E4DA)
val Gris = Color(0xFFA9AEB5)
val Ambre = Color(0xFFF2A541)

@Composable
fun Texte(t: String, modifier: Modifier = Modifier, couleur: Color = Clair, taille: TextUnit = 11.sp, gras: Boolean = false, lignes: Int = 1, centre: Boolean = true) =
    BasicText(t, modifier, TextStyle(color = couleur, fontSize = taille, lineHeight = taille * 1.1f, fontWeight = if (gras) FontWeight.Bold else FontWeight.Medium,
        textAlign = if (centre) TextAlign.Center else TextAlign.Start), maxLines = lignes)

@Composable
fun Bouton(texte: String, description: String, modifier: Modifier = Modifier, actif: Boolean = false, action: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(6.dp)).background(if (actif) Ambre else Panneau).border(1.dp, if (actif) Ambre else Trait, RoundedCornerShape(6.dp))
            .clickable(onClick = action).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Texte(texte, couleur = if (actif) Fond else Clair, gras = true) }
}

/** Écran entier : barre des modules, façade qui défile de gauche à droite, clavier. */
@Composable
fun Instrument(
    etat: Etat, note: (Int, Boolean) -> Unit, maintenir: (Boolean) -> Unit,
    presets: Presets = remember { Presets(null, etat, null) }, rec: VueRec = remember { VueRec() },
) {
    var fenetre by remember { mutableStateOf(Fenetre.AUCUNE) }
    val defile = rememberScrollState()
    val portee = rememberCoroutineScope()
    val places = remember { IntArray(Module.entries.size) }
    var largeur by remember { mutableIntStateOf(0) }
    var octave by remember { mutableIntStateOf(48) }
    var hold by remember { mutableStateOf(false) }

    var cables by remember { mutableStateOf(false) }
    val prises = remember { PlacesPrises() }
    fun garder(oui: Boolean) { hold = oui; maintenir(oui) }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(Fond).displayCutoutPadding().padding(horizontal = 6.dp)) {
        if (cables) {
            BackHandler { cables = false }
            BarreCables(etat, hold, retour = { cables = false }) {
                val oui = !hold
                garder(oui)
                // Pas de clavier dans cette vue : HOLD joue lui-même une note
                if (oui) { note(octave, true); note(octave, false) }
            }
            VueCables(etat, ouvrir = { m -> cables = false; portee.launch { defile.scrollTo(places[m.ordinal]) } }, Modifier.fillMaxWidth().weight(1f).padding(bottom = 4.dp))
            return@Column
        }
        Row(Modifier.fillMaxWidth().height(36.dp).padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            Bouton("CÂBLES", "Voir toutes les prises", Modifier.width(56.dp).fillMaxHeight()) { cables = true }
            for ((nom, groupe) in ONGLETS) {
                val m = groupe[0]
                // En couleur : le module est visible à l'écran
                val visible by remember(m) { derivedStateOf { groupe.any { val g = places[it.ordinal]; largeur > 0 && g + 40 > defile.value && g + 120 < defile.value + largeur } } }
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(if (visible) Color(m.couleur).copy(alpha = .28f) else Panneau)
                        .clickable { portee.launch { defile.animateScrollTo(places[m.ordinal]) } }.semantics { contentDescription = "Aller à ${m.titre}" },
                    contentAlignment = Alignment.Center,
                ) { Texte(nom, couleur = if (visible) Color(m.couleur) else Gris, taille = 9.sp, gras = true) }
            }
            val branchee = (etat.choisie as? Entree)?.takeIf { it in etat.cables }
            if (branchee != null) Bouton("DÉBRANCHER", "Débrancher", Modifier.width(112.dp).fillMaxHeight(), actif = true) { etat.debrancher(branchee) }
            else Affichage(etat, presets, Modifier.width(112.dp).fillMaxHeight())
            Bouton("SONS", "Choisir ou garder un son", Modifier.width(42.dp).fillMaxHeight()) { fenetre = Fenetre.LISTE }
            BoutonRec(rec, Modifier.width(42.dp).fillMaxHeight())
        }
        Box(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned { largeur = it.size.width }.horizontalScroll(defile)) {
            Row(
                Modifier.fillMaxHeight().onGloballyPositioned { prises.planche = it }.drawWithContent {
                    drawContent()
                    for ((e, s) in etat.cables) {
                        val a = prises.centre(s) ?: continue
                        val b = prises.centre(e) ?: continue
                        dessinerCable(a, b, couleurCable(e), 9.5.dp.toPx(), 12.dp.toPx(), .6f)
                    }
                },
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for (m in Module.entries) Panneau(m, etat, prises, Modifier.onGloballyPositioned { places[m.ordinal] = it.positionInParent().x.toInt() })
            }
        }
        Row(Modifier.fillMaxWidth().height(112.dp).padding(top = 5.dp, bottom = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.width(92.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Bouton("OCT −", "Octave plus bas", Modifier.weight(1f).fillMaxHeight()) { octave = (octave - 12).coerceAtLeast(12) }
                    Bouton("OCT +", "Octave plus haut", Modifier.weight(1f).fillMaxHeight()) { octave = (octave + 12).coerceAtMost(84) }
                }
                Bouton("HOLD", "Garder la note", Modifier.fillMaxWidth().weight(1f), actif = hold) { garder(!hold) }
            }
            Clavier(octave, note, Modifier.weight(1f).fillMaxHeight())
        }
    }
    when {
        fenetre == Fenetre.LISTE -> PanneauPresets(presets, charger = { presets.charger(it); if (it === Presets.usine[0]) garder(false) }, sauver = { fenetre = Fenetre.ENREGISTRER }) { fenetre = Fenetre.AUCUNE }
        fenetre == Fenetre.ENREGISTRER -> PanneauEnregistrer(presets) { fenetre = Fenetre.AUCUNE }
        rec.message != null -> PanneauRec(rec)
    }
    }
}

/** Barre de la vue d'ensemble : ce qu'il faut faire, niveau de l'entrée touchée, débrancher. */
@Composable
private fun BarreCables(etat: Etat, hold: Boolean, retour: () -> Unit, garder: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(40.dp).padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Bouton("‹ FAÇADE", "Revenir à la façade", Modifier.width(84.dp).fillMaxHeight(), action = retour)
        val choisie = etat.choisie
        val e = etat.entree
        val message = when {
            choisie is Sortie -> "Sortie ${choisie.court} : touche l'entrée à relier"
            choisie is Entree && choisie in etat.cables -> "${choisie.but} reçoit ${etat.source(choisie).court}"
            choisie is Entree -> "Entrée ${choisie.but} : touche la sortie à relier"
            e != null && e in etat.cables -> "${etat.source(e).court}  →  ${e.but}"
            else -> "Touche une sortie, puis une entrée"
        }
        Texte(message, Modifier.weight(1f), if (choisie != null) Ambre else Clair, 12.sp, gras = true, centre = false)
        val niveau = e?.niveau
        if (niveau != null) Niveau(etat, niveau, couleurCable(e), Modifier.width(230.dp).fillMaxHeight())
        if (choisie is Entree && choisie in etat.cables) Bouton("DÉBRANCHER", "Débrancher", Modifier.width(100.dp).fillMaxHeight(), actif = true) { etat.debrancher(choisie) }
        Bouton("HOLD", "Garder la note", Modifier.width(60.dp).fillMaxHeight(), actif = hold, action = garder)
    }
}

/** Le curseur de l'entrée, couché dans la barre : à zéro, le câble ne fait rien. */
@Composable
private fun Niveau(etat: Etat, r: Reglage, couleur: Color, modifier: Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF0E1012)).semantics { contentDescription = "Niveau de l'entrée" }.pointerInput(r) {
            awaitEachGesture {
                val d = awaitFirstDown()
                fun regler(x: Float) { etat[r] = (x - 12.dp.toPx()) / (size.width - 24.dp.toPx()); etat.touche = r }
                regler(d.position.x)
                drag(d.id) { regler(it.position.x); it.consume() }
            }
        }.drawBehind { drawRect(couleur.copy(alpha = .4f), size = Size(12.dp.toPx() * (if (etat[r] > 0f) 1 else 0) + (size.width - 12.dp.toPx()) * etat[r], size.height)) },
        contentAlignment = Alignment.Center,
    ) { Texte(if (etat[r] < .005f) "NIVEAU 0 % : glisse pour monter" else "NIVEAU ${r.texte(etat[r])}", gras = true) }
}

/** Rond rouge : enregistrer. Pendant l'enregistrement : le temps, et toucher arrête. */
@Composable
private fun BoutonRec(rec: VueRec, modifier: Modifier) = Box(
    modifier.clip(RoundedCornerShape(6.dp)).background(if (rec.enCours) Color(0xFFB5452F) else Panneau).border(1.dp, Trait, RoundedCornerShape(6.dp))
        .clickable { rec.basculer() }.semantics { contentDescription = "Enregistrer le son" },
    contentAlignment = Alignment.Center,
) {
    if (rec.enCours) Texte("■ ${rec.secondes / 60}:${(rec.secondes % 60).toString().padStart(2, '0')}", taille = 10.sp, gras = true)
    else Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFE5533C)))
        Texte("REC", taille = 9.sp, gras = true)
    }
}

/** Nom du son, ou nom et valeur du dernier réglage touché. */
@Composable
private fun Affichage(etat: Etat, presets: Presets, modifier: Modifier) {
    val r = etat.touche
    val p = etat.choisie
    Column(modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFF0E1012)).padding(horizontal = 6.dp), verticalArrangement = Arrangement.Center) {
        if (p != null) {
            Texte(if (p is Entree) p.but else "Sortie ${(p as Sortie).court}", Modifier.fillMaxWidth(), Ambre, 9.sp)
            Texte(if (p is Entree) "→ touche une sortie" else "→ touche une entrée", Modifier.fillMaxWidth(), taille = 10.sp, gras = true)
        } else if (r == null) Texte(presets.nom + if (presets.modifie) " *" else "", Modifier.fillMaxWidth(), taille = 10.sp, gras = true)
        else {
            val m = Module.entries.first { r in it.reglages }
            val nom = Entree.parReglage[r]?.takeIf { it.niveau == r }?.let { it.etiquette(etat.source(it)) } ?: r.nom
            Texte("${m.court} · ${nom.replace("-\n", "").replace("\n", " ")}", Modifier.fillMaxWidth(), Color(m.couleur), 9.sp)
            Texte(r.texte(etat[r], etat.enLf(r)), Modifier.fillMaxWidth(), taille = 13.sp, gras = true)
        }
    }
}

fun Etat.enLf(r: Reglage) = when (r) {
    Reglage.V1_FREQ -> this[Reglage.V1_LF]
    Reglage.V2_FREQ -> this[Reglage.V2_LF]
    Reglage.V3_FREQ -> this[Reglage.V3_LF]
    else -> 0f
} > .5f
