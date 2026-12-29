package com.ankool29.synthe2600.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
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
import com.ankool29.synthe2600.modele.Module
import com.ankool29.synthe2600.modele.Reglage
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
fun Instrument(etat: Etat, note: (Int, Boolean) -> Unit, maintenir: (Boolean) -> Unit) {
    val defile = rememberScrollState()
    val portee = rememberCoroutineScope()
    val places = remember { IntArray(Module.entries.size) }
    var largeur by remember { mutableIntStateOf(0) }
    var octave by remember { mutableIntStateOf(48) }
    var hold by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Fond).displayCutoutPadding().padding(horizontal = 6.dp)) {
        Row(Modifier.fillMaxWidth().height(36.dp).padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            for (m in Module.entries) {
                // En couleur : le module est visible à l'écran
                val visible by remember(m) { derivedStateOf { val g = places[m.ordinal]; largeur > 0 && g + 40 > defile.value && g + 120 < defile.value + largeur } }
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(if (visible) Color(m.couleur).copy(alpha = .28f) else Panneau)
                        .clickable { portee.launch { defile.animateScrollTo(places[m.ordinal]) } }.semantics { contentDescription = "Aller à ${m.titre}" },
                    contentAlignment = Alignment.Center,
                ) { Texte(m.court, couleur = if (visible) Color(m.couleur) else Gris, taille = 10.sp, gras = true) }
            }
            Affichage(etat, Modifier.width(150.dp).fillMaxHeight())
            Bouton("INIT", "Revenir au son de départ", Modifier.width(44.dp).fillMaxHeight()) {
                etat.initialiser()
                hold = false
                maintenir(false)
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned { largeur = it.size.width }.horizontalScroll(defile), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (m in Module.entries) Panneau(m, etat, Modifier.onGloballyPositioned { places[m.ordinal] = it.positionInParent().x.toInt() })
        }
        Row(Modifier.fillMaxWidth().height(118.dp).padding(top = 5.dp, bottom = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.width(92.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Bouton("OCT −", "Octave plus bas", Modifier.weight(1f).fillMaxHeight()) { octave = (octave - 12).coerceAtLeast(12) }
                    Bouton("OCT +", "Octave plus haut", Modifier.weight(1f).fillMaxHeight()) { octave = (octave + 12).coerceAtMost(84) }
                }
                Bouton("HOLD", "Garder la note", Modifier.fillMaxWidth().weight(1f), actif = hold) {
                    hold = !hold
                    maintenir(hold)
                }
            }
            Clavier(octave, note, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** Nom et valeur du dernier réglage touché. */
@Composable
private fun Affichage(etat: Etat, modifier: Modifier) {
    val r = etat.touche
    Column(modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFF0E1012)).padding(horizontal = 6.dp), verticalArrangement = Arrangement.Center) {
        if (r == null) Texte("Touche un curseur", Modifier.fillMaxWidth(), Gris, 10.sp)
        else {
            val m = Module.entries.first { r in it.reglages }
            Texte("${m.court} · ${r.nom.replace("-\n", "").replace("\n", " ")}", Modifier.fillMaxWidth(), Color(m.couleur), 9.sp)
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
