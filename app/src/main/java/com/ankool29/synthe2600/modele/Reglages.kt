package com.ankool29.synthe2600.modele

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

enum class Genre { POURCENT, FREQ, FREQ_FILTRE, FINE, LARGEUR, ATTAQUE, DUREE, CADENCE, GLISSE, LEVIER, OCTAVES, LAG, PAN }

/** Un curseur ou un levier. [nom] : sous le curseur ; pour une modulation, c'est la source reliée d'usine. */
enum class Reglage(val depart: Float, val nom: String, val genre: Genre = Genre.POURCENT, val haut: String = "", val bas: String = "") {
    // Même ordre et mêmes valeurs que cpp/params.h
    VOLUME(.7f, "VOLUME"),
    V1_FREQ(.3709f, "FREQ", Genre.FREQ), V1_FINE(.5f, "FINE", Genre.FINE), V1_SH(0f, "S/H"), V1_ADSR(0f, "ADSR", Genre.OCTAVES), V1_FM(0f, "VCO 2\nSINE"), V1_LF(0f, "PLAGE", Genre.LEVIER, "LF", "AUDIO"),
    V2_FREQ(.3709f, "FREQ", Genre.FREQ), V2_FINE(.51f, "FINE", Genre.FINE), V2_PW(.5f, "PULSE\nWIDTH", Genre.LARGEUR), V2_SH(0f, "S/H"), V2_ADSR(0f, "ADSR", Genre.OCTAVES), V2_FM(0f, "VCO 1\nSQUARE"), V2_PWM(0f, "PWM\nNOISE"), V2_LF(0f, "PLAGE", Genre.LEVIER, "LF", "AUDIO"),
    V3_FREQ(.2709f, "FREQ", Genre.FREQ), V3_FINE(.5f, "FINE", Genre.FINE), V3_PW(.5f, "PULSE\nWIDTH", Genre.LARGEUR), V3_NOISE(0f, "NOISE"), V3_ADSR(0f, "ADSR", Genre.OCTAVES), V3_FM(0f, "VCO 2\nSINE"), V3_LF(0f, "PLAGE", Genre.LEVIER, "LF", "AUDIO"),
    F_FREQ(.45f, "FREQ", Genre.FREQ_FILTRE), F_FINE(.5f, "FINE", Genre.FINE), F_RES(.3f, "RESO-\nNANCE"), F_RING(0f, "RING\nMOD"), F_V1(.6f, "VCO 1\nSQUARE"), F_V2(.6f, "VCO 2\nPULSE"), F_V3(.7f, "VCO 3\nSAW"), F_NOISE(0f, "NOISE"), F_ADSR(.6f, "ADSR"), F_LFO(0f, "VCO 2\nSINE"),
    ADSR_A(.12f, "ATTACK", Genre.ATTAQUE), ADSR_D(.6f, "DECAY", Genre.DUREE), ADSR_S(.3f, "SUSTAIN"), ADSR_R(.5f, "RELEASE", Genre.DUREE), AR_A(.05f, "ATTACK", Genre.ATTAQUE), AR_R(.5f, "RELEASE", Genre.DUREE), GATE_SH(0f, "DÉPART", Genre.LEVIER, "S/H", "CLAVIER"),
    A_INIT(0f, "INITIAL\nGAIN"), A_VCF(.8f, "VCF"), A_RING(0f, "RING\nMOD"), A_AR(1f, "AR"), A_ADSR(0f, "ADSR"),
    M_VCF(0f, "VCF"), M_VCA(.8f, "VCA"),
    R_V1(.8f, "VCO 1\nSAW"), R_V2(.8f, "VCO 2\nSINE"), R_DC(0f, "ENTRÉES", Genre.LEVIER, "DC", "AUDIO"),
    N_COLOR(1f, "COLOR"), N_LEVEL(.8f, "LEVEL"),
    SH_LEVEL(.8f, "NOISE"), SH_RATE(.6f, "RATE", Genre.CADENCE),
    PORTA(0f, "GLISSE", Genre.GLISSE),
    VP1(1f, "IN 1"), VP2(0f, "−10 V"), VP3(1f, "IN 3"), VP4(0f, "KBD"), VP5(1f, "IN 5"), VP6(0f, "+10 V"), LAG_T(.7f, "TIME", Genre.LAG),
    MICRO(0f, "MICRO", Genre.LEVIER, "ON", "OFF"), PRE_G(.5f, "GAIN"), ENV_L(1f, "PREAMP"), PAN(.5f, "PAN", Genre.PAN), REV_L(0f, "LEFT"), REV_R(0f, "RIGHT"), F_TYPE(0f, "TYPE", Genre.LEVIER, "4072", "4012"),
    ANALOG(.3f, "ANALOG");

    /** Valeur lisible. [lf] : l'oscillateur est en basse fréquence. */
    fun texte(x: Float, lf: Boolean = false): String = when (genre) {
        Genre.POURCENT -> "${(x * 100).roundToInt()} %"
        Genre.OCTAVES -> "${(x * 100).roundToInt()} %" + if (x > 0f) " · %.1f oct".format(10 * x.pow(4)) else ""
        Genre.FREQ -> if (lf) hertz(.03f * 1000f.pow(x)) else (10f * 2f.pow(10 * x)).let { hertz(it) + " · " + note(it) }
        Genre.FREQ_FILTRE -> hertz(10f * 2f.pow(10 * x))
        Genre.FINE -> "%+d cents".format(((x - .5f) * 600).roundToInt())
        Genre.LARGEUR -> "${(10 + 80 * x).roundToInt()} %"
        Genre.ATTAQUE -> duree(.002f * 1500f.pow(x))
        Genre.DUREE -> duree(.005f * 2000f.pow(x))
        Genre.LAG -> duree(.001f * 2000f.pow(x))
        Genre.PAN -> ((x - .5f) * 200).roundToInt().let { if (it == 0) "centre" else if (it < 0) "gauche ${-it} %" else "droite $it %" }
        Genre.CADENCE -> hertz(.2f * 120f.pow(x))
        Genre.GLISSE -> if (x < .01f) "arrêt" else duree(.01f * 150f.pow(x))
        Genre.LEVIER -> if (x > .5f) haut else bas
    }

    companion object {
        val NOTES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        fun hertz(f: Float) = when {
            f < 10 -> "%.2f Hz".format(f)
            f < 1000 -> "%.0f Hz".format(f)
            else -> "%.2f kHz".format(f / 1000)
        }
        fun duree(s: Float) = if (s < 1) "${(s * 1000).roundToInt()} ms" else "%.1f s".format(s)
        fun note(f: Float): String {
            val m = (69 + 12 * log2(f / 440f)).roundToInt()
            return NOTES[m.mod(12)] + (m.floorDiv(12) - 1)
        }
        /** Demi-ton le plus proche : l'accord grossier tombe toujours juste, FINE désaccorde. */
        fun demiTon(x: Float): Float {
            val m = (69 + 12 * log2(10f * 2f.pow(10 * x) / 440f)).roundToInt()
            return (log2(440f * 2f.pow((m - 69) / 12f) / 10f) / 10f).coerceIn(0f, 1f)
        }
        fun proche(a: Float, b: Float) = abs(a - b) < 1e-4f
    }
}

/** Panneaux de la façade, de gauche à droite. [court] : nom dans la barre du haut. */
enum class Module(val titre: String, val court: String, val couleur: Long, val reglages: List<Reglage>) {
    RING("RING MODULATOR", "RING", 0xFFB79AD9, listOf(Reglage.R_V1, Reglage.R_V2, Reglage.R_DC)),
    VCO1("VCO 1", "VCO 1", 0xFFF2A541, listOf(Reglage.V1_FREQ, Reglage.V1_FINE, Reglage.V1_LF, Reglage.V1_SH, Reglage.V1_ADSR, Reglage.V1_FM)),
    VCO2("VCO 2", "VCO 2", 0xFFF2A541, listOf(Reglage.V2_FREQ, Reglage.V2_FINE, Reglage.V2_LF, Reglage.V2_PW, Reglage.V2_SH, Reglage.V2_ADSR, Reglage.V2_FM, Reglage.V2_PWM)),
    VCO3("VCO 3", "VCO 3", 0xFFF2A541, listOf(Reglage.V3_FREQ, Reglage.V3_FINE, Reglage.V3_LF, Reglage.V3_PW, Reglage.V3_NOISE, Reglage.V3_ADSR, Reglage.V3_FM)),
    VCF("VCF · FILTRE", "VCF", 0xFF6FC3C9, listOf(Reglage.F_FREQ, Reglage.F_FINE, Reglage.F_RES, Reglage.F_TYPE, Reglage.F_RING, Reglage.F_V1, Reglage.F_V2, Reglage.F_V3, Reglage.F_NOISE, Reglage.F_ADSR, Reglage.F_LFO)),
    ADSR("ADSR", "ADSR", 0xFF9CCB7A, listOf(Reglage.ADSR_A, Reglage.ADSR_D, Reglage.ADSR_S, Reglage.ADSR_R)),
    AR("AR", "AR", 0xFF9CCB7A, listOf(Reglage.AR_A, Reglage.AR_R, Reglage.GATE_SH)),
    VCA("VCA", "VCA", 0xFFE8836B, listOf(Reglage.A_INIT, Reglage.A_VCF, Reglage.A_RING, Reglage.A_AR, Reglage.A_ADSR)),
    MIXER("MIXER", "MIX", 0xFFE8E4DA, listOf(Reglage.M_VCF, Reglage.M_VCA, Reglage.PAN, Reglage.VOLUME, Reglage.ANALOG)),
    REVERB("REVERB", "REV", 0xFFE8E4DA, listOf(Reglage.REV_L, Reglage.REV_R)),
    NOISE("NOISE", "NOISE", 0xFFB79AD9, listOf(Reglage.N_COLOR, Reglage.N_LEVEL)),
    SH("SAMPLE & HOLD", "S/H", 0xFFB79AD9, listOf(Reglage.SH_LEVEL, Reglage.SH_RATE)),
    LAG("LAG", "LAG", 0xFF7FA8F0, listOf(Reglage.LAG_T)),
    INV1("INVERTER 1", "INV 1", 0xFF7FA8F0, listOf(Reglage.VP1, Reglage.VP2, Reglage.VP3, Reglage.VP4)),
    INV2("INVERTER 2", "INV 2", 0xFF7FA8F0, listOf(Reglage.VP5, Reglage.VP6)),
    SWITCH("ELECTRONIC SWITCH", "SW", 0xFF7FA8F0, emptyList()),
    PREAMP("PREAMP · ENV. FOLLOWER", "MICRO", 0xFFE79BC0, listOf(Reglage.MICRO, Reglage.PRE_G, Reglage.ENV_L)),
    CLAVIER("CLAVIER", "CLAV.", 0xFFE8E4DA, listOf(Reglage.PORTA)),
}

/** Barre du haut : un onglet par module, ou pour deux modules voisins. */
val ONGLETS: List<Pair<String, List<Module>>> = Module.entries.mapNotNull {
    when (it) {
        Module.ADSR -> "ENV" to listOf(Module.ADSR, Module.AR)
        Module.MIXER -> "MIX" to listOf(Module.MIXER, Module.REVERB)
        Module.INV1 -> "INV" to listOf(Module.INV1, Module.INV2)
        Module.AR, Module.REVERB, Module.INV2 -> null
        else -> it.court to listOf(it)
    }
}
