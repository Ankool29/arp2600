// Réglages 0..1, dans l'ordre envoyé au moteur, avec leur valeur de départ (son INIT).
// Mêmes noms et même ordre dans modele/Reglages.kt (vérifié par ReglagesTest). Ajouter seulement à la fin.
#define PARAMS(P) \
    P(VOLUME, .7f) \
    P(V1_FREQ, .3709f) P(V1_FINE, .5f) P(V1_SH, 0.f) P(V1_ADSR, 0.f) P(V1_FM, 0.f) P(V1_LF, 0.f) \
    P(V2_FREQ, .3709f) P(V2_FINE, .51f) P(V2_PW, .5f) P(V2_SH, 0.f) P(V2_ADSR, 0.f) P(V2_FM, 0.f) P(V2_PWM, 0.f) P(V2_LF, 0.f) \
    P(V3_FREQ, .2709f) P(V3_FINE, .5f) P(V3_PW, .5f) P(V3_NOISE, 0.f) P(V3_ADSR, 0.f) P(V3_FM, 0.f) P(V3_LF, 0.f) \
    P(F_FREQ, .45f) P(F_FINE, .5f) P(F_RES, .3f) P(F_RING, 0.f) P(F_V1, .6f) P(F_V2, .6f) P(F_V3, .7f) P(F_NOISE, 0.f) P(F_ADSR, .6f) P(F_LFO, 0.f) \
    P(ADSR_A, .12f) P(ADSR_D, .6f) P(ADSR_S, .3f) P(ADSR_R, .5f) P(AR_A, .05f) P(AR_R, .5f) P(GATE_SH, 0.f) \
    P(A_INIT, 0.f) P(A_VCF, .8f) P(A_RING, 0.f) P(A_AR, 1.f) P(A_ADSR, 0.f) \
    P(M_VCF, 0.f) P(M_VCA, .8f) \
    P(R_V1, .8f) P(R_V2, .8f) P(R_DC, 0.f) \
    P(N_COLOR, 1.f) P(N_LEVEL, .8f) \
    P(SH_LEVEL, .8f) P(SH_RATE, .6f) \
    P(PORTA, 0.f) \
    P(VP1, 1.f) P(VP2, 0.f) P(VP3, 1.f) P(VP4, 0.f) P(VP5, 1.f) P(VP6, 0.f) P(LAG_T, .7f) \
    P(MICRO, 0.f) P(PRE_G, .5f) P(ENV_L, 1.f) P(PAN, .5f) P(REV_L, 0.f) P(REV_R, 0.f) P(F_TYPE, 0.f) \
    P(ANALOG, .3f)
