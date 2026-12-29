package com.ankool29.synthe2600

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ankool29.synthe2600.modele.Entree
import com.ankool29.synthe2600.modele.Prise
import com.ankool29.synthe2600.modele.Reglage
import com.ankool29.synthe2600.modele.Son
import com.ankool29.synthe2600.modele.Sortie

/** Réglages et câbles affichés à l'écran, envoyés au moteur et gardés d'une fois sur l'autre (par nom). */
class Etat(private val memoire: SharedPreferences?, private val envoyer: (Int, Float) -> Unit, private val cabler: (Int, Int) -> Unit = { _, _ -> }) {
    private val valeurs = Reglage.entries.map { r ->
        mutableFloatStateOf(memoire?.getFloat(r.name, Float.NaN)?.takeIf { it in 0f..1f && r != Reglage.MICRO } ?: r.depart) // micro toujours coupé au départ
    }

    /** Câbles posés : entrée vers sortie. Une sortie peut servir plusieurs fois. */
    val cables = mutableStateMapOf<Entree, Sortie>().apply {
        for (e in Entree.entries) memoire?.getString("cable ${e.name}", null)?.let { nom -> Sortie.entries.find { it.name == nom } }?.let { put(e, it) }
    }

    /** Appelé quand le micro est allumé ou éteint. */
    var surMicro: (Boolean) -> Unit = {}

    /** Dernier réglage touché, affiché dans la barre. */
    var touche by mutableStateOf<Reglage?>(null)

    /** Prise choisie, en attente de l'autre bout du câble. */
    var choisie by mutableStateOf<Prise?>(null)

    /** Dernière entrée touchée ou branchée : son niveau se règle dans la vue des câbles. */
    var entree by mutableStateOf<Entree?>(null)

    operator fun get(r: Reglage) = valeurs[r.ordinal].floatValue

    operator fun set(r: Reglage, x: Float) {
        val avant = this[r]
        valeurs[r.ordinal].floatValue = x.coerceIn(0f, 1f)
        envoyer(r.ordinal, this[r])
        if (r == Reglage.MICRO && avant != this[r]) surMicro(this[r] > .5f)
    }

    /** Source réellement reliée à une entrée, câble ou liaison d'usine. */
    fun source(e: Entree) = cables[e] ?: e.usine

    fun brancher(e: Entree, s: Sortie) {
        cables[e] = s
        cabler(e.ordinal, s.ordinal)
        entree = e
        choisie = null
        e.niveau?.let { touche = it }
    }

    fun debrancher(e: Entree) {
        cables.remove(e)
        cabler(e.ordinal, -1)
        choisie = null
    }

    /** Toucher une prise, puis l'autre : le câble se pose. La même deux fois : on annule. */
    fun toucher(p: Prise) {
        val avant = choisie
        when {
            avant == p -> choisie = null
            avant is Sortie && p is Entree -> brancher(p, avant)
            avant is Entree && p is Sortie -> brancher(avant, p)
            else -> { choisie = p; if (p is Entree) entree = p }
        }
    }

    /** La prise peut recevoir l'autre bout du câble commencé. */
    fun compatible(p: Prise) = choisie.let { it != null && (it is Entree) != (p is Entree) }

    fun toutEnvoyer() {
        Reglage.entries.forEach { envoyer(it.ordinal, this[it]) }
        Entree.entries.forEach { cabler(it.ordinal, cables[it]?.ordinal ?: -1) }
    }

    /** Réglages et câbles d'un son. Volume et micro n'en font pas partie. */
    fun photo() = Son(FloatArray(Reglage.entries.size) { valeurs[it].floatValue }, cables.toMap())

    fun appliquer(son: Son) {
        for (r in Reglage.entries) if (r !in Son.HORS) this[r] = son.valeurs[r.ordinal]
        (cables.keys - son.cables.keys).forEach(::debrancher)
        for ((e, s) in son.cables) brancher(e, s)
        touche = null
        choisie = null
        entree = null
    }

    /** Son de départ, sans câble, micro coupé. Le volume ne bouge pas. */
    fun initialiser() {
        appliquer(Son.DEPART)
        this[Reglage.MICRO] = 0f
    }

    fun enregistrer() {
        memoire?.edit()?.apply {
            for (r in Reglage.entries) putFloat(r.name, this@Etat[r])
            for (e in Entree.entries) putString("cable ${e.name}", cables[e]?.name)
        }?.apply()
    }
}
