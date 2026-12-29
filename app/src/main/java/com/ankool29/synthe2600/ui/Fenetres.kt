package com.ankool29.synthe2600.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ankool29.synthe2600.Preset
import com.ankool29.synthe2600.Presets
import com.ankool29.synthe2600.VueRec

internal enum class Fenetre { AUCUNE, LISTE, ENREGISTRER }

private val Touche = Color(0xFF3A3841)
private val Rouge = Color(0xFFB5452F)

@Composable
private fun Ligne(t: String, couleur: Color = Clair, gras: Boolean = false, modifier: Modifier = Modifier, lignes: Int = 1) = Text(
    t, color = couleur, fontSize = 13.sp, lineHeight = 17.sp, maxLines = lignes, overflow = TextOverflow.Ellipsis, modifier = modifier,
    fontWeight = if (gras) FontWeight.SemiBold else FontWeight.Normal,
)

@Composable
private fun Action(
    description: String, texte: String?, action: () -> Unit, modifier: Modifier = Modifier, fond: Color = Touche, actif: Boolean = true,
    icone: (DrawScope.() -> Unit)? = null,
) = Row(
    modifier.height(30.dp).clip(RoundedCornerShape(8.dp)).background(fond.copy(alpha = if (actif) 1f else 0.4f))
        .semantics { contentDescription = description }.clickable(enabled = actif, onClick = action).padding(horizontal = 11.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
) {
    if (icone != null) Canvas(Modifier.size(15.dp)) { icone() }
    if (texte != null) Ligne(texte, if (actif) Clair else Gris)
}

/** Fond assombri : toucher à côté ferme. */
@Composable
private fun Voile(fermer: () -> Unit, contenu: @Composable () -> Unit) {
    BackHandler(onBack = fermer)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(remember { MutableInteractionSource() }, null, onClick = fermer).padding(14.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Panneau).clickable(remember { MutableInteractionSource() }, null) {}.padding(14.dp)) { contenu() }
    }
}

@Composable
internal fun PanneauPresets(presets: Presets, charger: (Preset) -> Unit, sauver: () -> Unit, fermer: () -> Unit) = Voile(fermer) {
    var aSupprimer by remember { mutableStateOf<Preset?>(null) }
    Column(Modifier.width(660.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ligne("Sons", gras = true, modifier = Modifier.weight(1f))
            presets.avant?.let { Action("Reprendre le son d'avant", "↶ Son d'avant", { charger(it); fermer() }); Spacer(Modifier.width(8.dp)) }
            Action("Revenir au son de départ", "INIT", { charger(Presets.usine[0]); fermer() })
            Spacer(Modifier.width(8.dp))
            Action("Garder ce son", "Garder ce son…", sauver, fond = Rouge)
            Spacer(Modifier.width(8.dp))
            Action("Fermer", "Fermer", fermer)
        }
        LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets.tous) { p ->
                val choisi = p.nom == presets.nom
                Row(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp)).background(if (choisi) Ambre else Touche)
                        .clickable { charger(p); fermer() }.padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (aSupprimer === p) {
                        Ligne("Supprimer ?", modifier = Modifier.weight(1f))
                        Action("Confirmer la suppression", "Oui", { presets.supprimer(p); aSupprimer = null }, fond = Rouge)
                        Spacer(Modifier.width(5.dp))
                        Action("Garder", "Non", { aSupprimer = null }, fond = Trait)
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Ligne(p.nom, if (choisi) Fond else Clair, choisi, Modifier.weight(1f))
                        if (p in presets.miens) Corbeille(p.nom, if (choisi) Fond else Clair) { aSupprimer = p }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Corbeille(nom: String, couleur: Color, action: () -> Unit) = Box(
    Modifier.fillMaxHeight().width(42.dp).semantics { contentDescription = "Supprimer $nom" }.clickable(onClick = action),
    contentAlignment = Alignment.Center,
) {
    Canvas(Modifier.size(16.dp)) {
        val u = size.width / 16f
        drawRoundRect(couleur, Offset(3.5f * u, 5 * u), Size(9 * u, 10 * u), CornerRadius(1.5f * u), style = Stroke(1.5f * u))
        drawLine(couleur, Offset(1.5f * u, 3.2f * u), Offset(14.5f * u, 3.2f * u), 1.5f * u, StrokeCap.Round)
        drawLine(couleur, Offset(6 * u, 1.2f * u), Offset(10 * u, 1.2f * u), 1.5f * u, StrokeCap.Round)
        for (x in listOf(6.5f, 9.5f)) drawLine(couleur, Offset(x * u, 7.5f * u), Offset(x * u, 12.5f * u), 1.2f * u)
    }
}

@Composable
internal fun PanneauEnregistrer(presets: Presets, fermer: () -> Unit) = Voile(fermer) {
    var nom by remember { mutableStateOf(presets.nomPropose()) }
    var echec by remember { mutableStateOf(false) }
    Column(Modifier.width(440.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Ligne("Nom du son", gras = true)
        BasicTextField(
            nom, { nom = it.take(24); echec = false }, singleLine = true, cursorBrush = SolidColor(Ambre),
            textStyle = TextStyle(color = Clair, fontSize = 16.sp),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Fond).padding(12.dp).semantics { contentDescription = "Nom du son" },
        )
        val usine = presets.estUsine(nom)
        when {
            usine -> Ligne("Ce nom est pris par un son d'usine : choisis-en un autre.", Ambre, lignes = 2)
            echec -> Ligne("Le son n'a pas pu être écrit sur le téléphone.", Ambre, lignes = 2)
            else -> Ligne("Garde les curseurs et les câbles, sauf VOLUME et le micro.", Gris)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Action("Annuler", "Annuler", fermer)
            val libelle = if (presets.existe(nom)) "Remplacer" else "Enregistrer"
            Action(libelle, libelle, { if (presets.enregistrer(nom)) fermer() else echec = true }, fond = Rouge, actif = nom.isNotBlank() && !usine)
        }
    }
}

@Composable
internal fun PanneauRec(rec: VueRec) = Voile({ rec.message = null }) {
    Column(Modifier.width(520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Ligne("Enregistrement", gras = true)
        Ligne(rec.message ?: "", lignes = 3)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Action("Fermer", "Fermer", { rec.message = null })
            if (rec.peutEnvoyer) Action("Envoyer le WAV", "Envoyer…", { rec.envoyer() }, fond = Rouge)
        }
    }
}
