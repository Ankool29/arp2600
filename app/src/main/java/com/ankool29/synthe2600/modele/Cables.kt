package com.ankool29.synthe2600.modele

/** Une prise de la façade. */
sealed interface Prise { val module: Module }

/** Prises de sortie. [nom] : sous un curseur ; [court] : sur une ligne ; [ici] : dans son propre module. */
enum class Sortie(override val module: Module, val nom: String, val court: String, val ici: String = court) : Prise {
    // Même ordre que l'enum Sortie de cpp/moteur.h
    RIEN(Module.CLAVIER, "0 V", "0 V"),
    KBD(Module.CLAVIER, "KBD\nCV", "KBD CV"),
    V1_SAW(Module.VCO1, "VCO 1\nSAW", "V1 SAW", "SAW"), V1_SQR(Module.VCO1, "VCO 1\nSQUARE", "V1 SQR", "SQUARE"),
    V2_TRI(Module.VCO2, "VCO 2\nTRI", "V2 TRI", "TRI"), V2_SAW(Module.VCO2, "VCO 2\nSAW", "V2 SAW", "SAW"),
    V2_PULSE(Module.VCO2, "VCO 2\nPULSE", "V2 PULSE", "PULSE"), V2_SINE(Module.VCO2, "VCO 2\nSINE", "V2 SINE", "SINE"),
    V3_SAW(Module.VCO3, "VCO 3\nSAW", "V3 SAW", "SAW"), V3_PULSE(Module.VCO3, "VCO 3\nPULSE", "V3 PULSE", "PULSE"),
    VCF(Module.VCF, "VCF", "VCF", "OUT"), ADSR(Module.ADSR, "ADSR", "ADSR", "OUT"), AR(Module.AR, "AR", "AR", "OUT"),
    VCA(Module.VCA, "VCA", "VCA", "OUT"), RING(Module.RING, "RING\nMOD", "RING", "OUT"), NOISE(Module.NOISE, "NOISE", "NOISE", "OUT"),
    SH(Module.SH, "S/H", "S/H", "OUT"), CLOCK(Module.SH, "CLOCK", "CLOCK"),
    GATE(Module.CLAVIER, "GATE", "GATE"), TRIG(Module.CLAVIER, "TRIG", "TRIG"),
    MOINS10(Module.INV1, "−10 V", "−10 V"), PLUS10(Module.INV2, "+10 V", "+10 V"),
    INV1(Module.INV1, "INV 1", "INV 1", "OUT"), INV2(Module.INV2, "INV 2", "INV 2", "OUT"), LAG(Module.LAG, "LAG", "LAG", "OUT"),
    SWC(Module.SWITCH, "SWITCH\nA / B", "SW A/B", "A / B"), SWA(Module.SWITCH, "SWITCH\nC → A", "SW C→A", "C → A"), SWB(Module.SWITCH, "SWITCH\nC → B", "SW C→B", "C → B"),
    PREAMP(Module.PREAMP, "PREAMP", "PREAMP", "PREAMP"), ENVF(Module.PREAMP, "ENV\nFOLL", "ENV FOLL"),
    MIX(Module.MIXER, "MIXER", "MIXER", "OUT"), REVERB(Module.REVERB, "REVERB", "REVERB", "OUT"),
}

/**
 * Prises d'entrée, chacune sous un curseur de la façade ([sous]), ou à part si le module n'en a pas. [nom] vide : ce curseur dose l'entrée.
 * Sinon l'entrée agit toujours à fond, et [nom] est écrit à côté de la prise.
 */
enum class Entree(override val module: Module, val usine: Sortie, val sous: Reglage?, val nom: String = "") : Prise {
    // Même ordre que l'enum Entree de cpp/moteur.h
    V1_KBD(Module.VCO1, Sortie.KBD, Reglage.V1_FREQ, "KBD"), V1_SH(Module.VCO1, Sortie.SH, Reglage.V1_SH), V1_ADSR(Module.VCO1, Sortie.ADSR, Reglage.V1_ADSR), V1_FM(Module.VCO1, Sortie.V2_SINE, Reglage.V1_FM),
    V2_KBD(Module.VCO2, Sortie.KBD, Reglage.V2_FREQ, "KBD"), V2_SH(Module.VCO2, Sortie.SH, Reglage.V2_SH), V2_ADSR(Module.VCO2, Sortie.ADSR, Reglage.V2_ADSR), V2_FM(Module.VCO2, Sortie.V1_SQR, Reglage.V2_FM), V2_PWM(Module.VCO2, Sortie.NOISE, Reglage.V2_PWM),
    V3_KBD(Module.VCO3, Sortie.KBD, Reglage.V3_FREQ, "KBD"), V3_NOISE(Module.VCO3, Sortie.NOISE, Reglage.V3_NOISE), V3_ADSR(Module.VCO3, Sortie.ADSR, Reglage.V3_ADSR), V3_FM(Module.VCO3, Sortie.V2_SINE, Reglage.V3_FM),
    F_RING(Module.VCF, Sortie.RING, Reglage.F_RING), F_V1(Module.VCF, Sortie.V1_SQR, Reglage.F_V1), F_V2(Module.VCF, Sortie.V2_PULSE, Reglage.F_V2), F_V3(Module.VCF, Sortie.V3_SAW, Reglage.F_V3), F_NOISE(Module.VCF, Sortie.NOISE, Reglage.F_NOISE),
    F_KBD(Module.VCF, Sortie.KBD, Reglage.F_FREQ, "KBD"), F_ADSR(Module.VCF, Sortie.ADSR, Reglage.F_ADSR), F_LFO(Module.VCF, Sortie.V2_SINE, Reglage.F_LFO),
    A_VCF(Module.VCA, Sortie.VCF, Reglage.A_VCF), A_RING(Module.VCA, Sortie.RING, Reglage.A_RING), A_AR(Module.VCA, Sortie.AR, Reglage.A_AR), A_ADSR(Module.VCA, Sortie.ADSR, Reglage.A_ADSR),
    M_VCF(Module.MIXER, Sortie.VCF, Reglage.M_VCF), M_VCA(Module.MIXER, Sortie.VCA, Reglage.M_VCA),
    R_V1(Module.RING, Sortie.V1_SAW, Reglage.R_V1), R_V2(Module.RING, Sortie.V2_SINE, Reglage.R_V2),
    SH(Module.SH, Sortie.NOISE, Reglage.SH_LEVEL),
    GATE(Module.AR, Sortie.CLOCK, Reglage.GATE_SH, "GATE"), CLOCK(Module.SH, Sortie.RIEN, Reglage.SH_RATE, "EXT CLK"),
    VP1(Module.INV1, Sortie.RIEN, Reglage.VP1), VP2(Module.INV1, Sortie.MOINS10, Reglage.VP2), VP3(Module.INV1, Sortie.RIEN, Reglage.VP3), VP4(Module.INV1, Sortie.KBD, Reglage.VP4),
    VP5(Module.INV2, Sortie.RIEN, Reglage.VP5), VP6(Module.INV2, Sortie.PLUS10, Reglage.VP6),
    LAG(Module.LAG, Sortie.ENVF, Reglage.LAG_T, "IN"),
    SWA(Module.SWITCH, Sortie.RIEN, null, "A"), SWB(Module.SWITCH, Sortie.RIEN, null, "B"), SWC(Module.SWITCH, Sortie.RIEN, null, "C"),
    ENVF(Module.PREAMP, Sortie.PREAMP, Reglage.ENV_L), PAN(Module.MIXER, Sortie.MIX, Reglage.PAN, "PAN IN"), REVERB(Module.REVERB, Sortie.MIX, null, "IN");

    /** Curseur qui dose l'entrée, s'il y en a un. */
    val niveau get() = sous.takeIf { nom.isEmpty() }

    /** Nom sur deux lignes, selon la source [s] réellement reliée. */
    fun etiquette(s: Sortie) = when {
        s == usine -> nom.ifEmpty { sous!!.nom }
        nom.isNotEmpty() -> "$nom\n${s.court}"
        this == V2_PWM -> "PWM\n${s.court}"
        else -> s.nom
    }

    /** Usage de l'entrée, pour les messages. */
    val but get() = "${module.court} · ${nom.ifEmpty { sous!!.nom.replace("\n", " ") }}"

    companion object {
        val parReglage = entries.filter { it.sous != null }.associateBy { it.sous!! }
    }
}

val Module.sorties get() = Sortie.entries.filter { it.module == this }
val Module.entrees get() = Entree.entries.filter { it.module == this }
