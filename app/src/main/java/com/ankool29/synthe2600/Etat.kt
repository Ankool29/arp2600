package com.ankool29.synthe2600

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ankool29.synthe2600.modele.Reglage

/** Réglages affichés à l'écran, envoyés au moteur et gardés d'une fois sur l'autre (par nom). */
class Etat(private val memoire: SharedPreferences?, private val envoyer: (Int, Float) -> Unit) {
    private val valeurs = Reglage.entries.map { r ->
        mutableFloatStateOf(memoire?.getFloat(r.name, Float.NaN)?.takeIf { it in 0f..1f } ?: r.depart)
    }

    /** Dernier réglage touché, affiché dans la barre. */
    var touche by mutableStateOf<Reglage?>(null)

    operator fun get(r: Reglage) = valeurs[r.ordinal].floatValue

    operator fun set(r: Reglage, x: Float) {
        valeurs[r.ordinal].floatValue = x.coerceIn(0f, 1f)
        envoyer(r.ordinal, this[r])
    }

    fun toutEnvoyer() = Reglage.entries.forEach { envoyer(it.ordinal, this[it]) }

    /** Son de départ. Le volume ne bouge pas. */
    fun initialiser() {
        for (r in Reglage.entries) if (r != Reglage.VOLUME) this[r] = r.depart
        touche = null
    }

    fun enregistrer() {
        memoire?.edit()?.apply { for (r in Reglage.entries) putFloat(r.name, this@Etat[r]) }?.apply()
    }
}
