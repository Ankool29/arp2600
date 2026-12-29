package com.ankool29.synthe2600

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ankool29.synthe2600.modele.Son
import java.io.File

class Preset(val nom: String, val son: Son)

/** Presets d'usine et de l'utilisateur. Un fichier texte, une ligne par preset : nom, tabulation, son. */
class Presets(private val dossier: File?, private val etat: Etat, private val memoire: SharedPreferences?) {
    private val fichier = File(dossier, "presets.txt")
    val miens = mutableStateListOf<Preset>()
    var nom by mutableStateOf(memoire?.getString("preset", null) ?: usine[0].nom)
        private set

    /** Son en cours avant le dernier chargement, pour revenir en arrière. */
    var avant by mutableStateOf<Preset?>(null)
        private set

    init {
        try {
            if (dossier != null && fichier.exists()) miens += fichier.readLines().mapNotNull { l -> l.split("\t").takeIf { it.size == 2 }?.let { Preset(it[0], Son.lire(it[1])) } }
        } catch (e: Exception) {
            // Illisible : on le met de côté au lieu de l'écraser
            fichier.renameTo(File(dossier, "presets-illisible.txt"))
        }
    }

    val tous get() = usine + miens
    val modifie get() = tous.firstOrNull { it.nom == nom }?.let { !it.son.pareil(etat.photo()) } ?: true

    fun charger(p: Preset) {
        avant = Preset(nom, etat.photo())
        if (p === usine[0]) etat.initialiser() else etat.appliquer(p.son)
        choisirNom(p.nom)
    }

    fun revenir() { avant?.let(::charger) }

    fun nettoyer(n: String) = n.replace(Regex("[\\t\\r\\n]"), " ").trim().take(24)
    fun estUsine(n: String) = usine.any { it.nom == nettoyer(n) }
    fun existe(n: String) = miens.any { it.nom == nettoyer(n) }

    fun nomPropose(): String {
        if (miens.any { it.nom == nom }) return nom
        return generateSequence(1) { it + 1 }.map { "Mon son $it" }.first { !existe(it) }
    }

    /** Vrai si le preset est bien écrit sur le téléphone. */
    fun enregistrer(n: String): Boolean {
        val propre = nettoyer(n)
        if (propre.isEmpty() || estUsine(propre)) return false
        val p = Preset(propre, etat.photo())
        val i = miens.indexOfFirst { it.nom == propre }
        val anciens = miens.toList()
        if (i >= 0) miens[i] = p else miens += p
        if (!ecrire()) {
            miens.clear()
            miens += anciens
            return false
        }
        choisirNom(propre)
        return true
    }

    fun supprimer(p: Preset) {
        miens.remove(p)
        ecrire()
    }

    private fun choisirNom(n: String) {
        nom = n
        memoire?.edit()?.putString("preset", n)?.apply()
    }

    private fun ecrire(): Boolean = try {
        val tmp = File(fichier.path + ".tmp")
        tmp.outputStream().use { s ->
            s.write(miens.joinToString("\n") { it.nom + "\t" + it.son.texte() }.toByteArray())
            s.fd.sync()
        }
        tmp.renameTo(fichier)
    } catch (e: Exception) {
        false
    }

    companion object {
        private fun usine(nom: String, texte: String) = Preset(nom, Son.lire(texte))

        // Une ligne par preset : tests-moteur/presets.py les relit pour vérifier leur niveau
        val usine = listOf(
            usine("Départ (INIT)", ""),
            usine("Basse ronde", "V1_FREQ=.2709 V2_FREQ=.2709 V3_FREQ=.1709 F_FREQ=.38 F_RES=.35 F_ADSR=.5 ADSR_A=0 ADSR_D=.55 ADSR_S=.15 ADSR_R=.35 AR_R=.35"),
            usine("Solo rock", "V1_FREQ=.4709 V2_FREQ=.4709 V2_FINE=.53 V3_FREQ=.3709 F_FREQ=.52 F_RES=.45 F_ADSR=.45 ADSR_S=.6 PORTA=.35 REV_L=.4 REV_R=.4"),
            usine("Cuivres", "V2_FINE=.52 V3_FREQ=.3709 V3_FINE=.48 F_V1=.3 F_V2=.3 F_FREQ=.36 F_RES=.2 F_ADSR=.58 ADSR_A=.48 ADSR_D=.62 ADSR_S=.6 AR_A=.35 AR_R=.45 REV_L=.3 REV_R=.3"),
            usine("Nappe lente", "V2_FINE=.53 V3_FREQ=.3709 V3_FINE=.47 F_FREQ=.42 F_RES=.25 F_ADSR=.45 ADSR_A=.85 ADSR_D=.8 ADSR_S=.7 ADSR_R=.8 AR_A=.8 AR_R=.8 REV_L=.55 REV_R=.55 ANALOG=.6"),
            usine("Cloche de métal", "V1_FREQ=.4709 V2_FREQ=.5376 F_V1=0 F_V2=0 F_V3=0 R_V1=1 R_V2=1 F_RING=1 A_VCF=1 M_VCA=1 F_FREQ=.75 F_ADSR=0 F_RES=.1 A_AR=0 A_ADSR=1 ADSR_A=0 ADSR_D=.9 ADSR_S=0 ADSR_R=.9 REV_L=.45 REV_R=.45"),
            usine("Bois frappé", "V1_FREQ=.4709 F_V1=.9 F_V2=0 F_V3=0 F_NOISE=.6 A_VCF=1 M_VCA=1 F_FREQ=.47 F_RES=.7 F_ADSR=.4 A_AR=0 A_ADSR=1 ADSR_A=0 ADSR_D=.62 ADSR_S=0 ADSR_R=.62 REV_L=.3 REV_R=.3"),
            usine("Filtre qui chante", "F_V1=0 F_V2=0 F_V3=0 F_FREQ=.4709 F_RES=1 F_ADSR=0 PORTA=.5 AR_A=.3 A_VCF=.7 REV_L=.5 REV_R=.5"),
            usine("Laser", "V1_FREQ=.4709 V1_ADSR=.85 V2_ADSR=.83 V3_ADSR=.85 F_FREQ=.7 F_ADSR=.3 ADSR_A=0 ADSR_D=.6 ADSR_S=0 ADSR_R=.5 REV_L=.35 REV_R=.35"),
            usine("Wah en boucle", "V2_LF=1 V2_FREQ=.65 V2_FINE=.5 F_V2=0 F_LFO=.55 F_FREQ=.5 F_RES=.6 F_ADSR=.2 ADSR_S=.6"),
            usine("Deux timbres", "V3_FREQ=.3709 SWA:V1_SAW SWB:V3_PULSE V3_PW=.05 F_V1:SWC F_V1=.8 F_V2=0 F_V3=0 F_FREQ=.55 F_ADSR=.3 ADSR_S=.6 SH_RATE=.7"),
            usine("Robot bavard (seul)", "GATE_SH=1 V1_FREQ=.5709 V2_FREQ=.5709 V1_SH=.55 V2_SH=.6 F_V3=0 SH_RATE=.85 F_FREQ=.6 F_RES=.6 F_ADSR=.35 ADSR_A=0 ADSR_D=.4 ADSR_S=.2 AR_R=.3 REV_L=.3 REV_R=.3"),
            usine("Vent (seul)", "F_V1=0 F_V2=0 F_V3=0 F_NOISE=1 N_LEVEL=1 A_VCF=1 M_VCA=1 F_FREQ=.5 F_RES=.7 F_ADSR=0 LAG:SH F_LFO:LAG F_LFO=.5 LAG_T=.95 SH_RATE=.25 A_INIT=1 A_AR=0 REV_L=.4 REV_R=.4"),
            usine("Mer (seul)", "F_V1=0 F_V2=0 F_V3=0 F_NOISE=1 N_LEVEL=1 A_VCF=1 M_VCA=1 N_COLOR=.75 V2_LF=1 V2_FREQ=.2 F_FREQ=.62 F_RES=0 F_ADSR=0 F_LFO=.35 A_INIT=.55 A_AR:V2_SINE A_AR=.8 REV_L=.3 REV_R=.3"),
        )
    }
}
