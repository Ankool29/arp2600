// Moteur du 2600 : trois VCO, VCF en échelle 24 dB, VCA, enveloppes, ring modulator, bruit, sample & hold.
// Tout est calculé en volts, échantillon par échantillon, à 4 fois la fréquence de sortie : les modulations
// audio (FM, PWM, filtre) sont donc possibles partout. Chaque entrée lit une prise de sortie choisie dans [source] :
// sans câble, c'est la liaison d'usine. Fil audio : aucun verrou, aucune allocation.
#pragma once
#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstring>

#include "clavier.h"
#include "params.h"
#include "ressort.h"

namespace a26 {
#ifndef A26_SUR
#define A26_SUR 4
#endif
constexpr int SUR = A26_SUR, BLOC = 16, PRISES = 12 * SUR;

enum Param {
#define P(nom, def) nom,
    PARAMS(P)
#undef P
    NB
};
inline const float* defauts() {
    static const float d[NB] = {
#define P(nom, def) def,
        PARAMS(P)
#undef P
    };
    return d;
}

// Prises de sortie et d'entrée. Les câbles enregistrés en dépendront : ajouter seulement à la fin.
enum Sortie { S_RIEN, S_KBD, S_V1_SAW, S_V1_SQR, S_V2_TRI, S_V2_SAW, S_V2_PULSE, S_V2_SINE, S_V3_SAW, S_V3_PULSE, S_VCF, S_ADSR, S_AR, S_VCA, S_RING, S_NOISE, S_SH, S_CLOCK, S_GATE, S_TRIG,
    S_MOINS10, S_PLUS10, S_INV1, S_INV2, S_LAG, S_SWC, S_SWA, S_SWB, S_PREAMP, S_ENVF, S_MIX, S_REVERB, NB_SORTIES };
enum Entree {
    E_V1_KBD, E_V1_SH, E_V1_ADSR, E_V1_FM,
    E_V2_KBD, E_V2_SH, E_V2_ADSR, E_V2_FM, E_V2_PWM,
    E_V3_KBD, E_V3_NOISE, E_V3_ADSR, E_V3_FM,
    E_F_RING, E_F_V1, E_F_V2, E_F_V3, E_F_NOISE, E_F_KBD, E_F_ADSR, E_F_LFO,
    E_A_VCF, E_A_RING, E_A_AR, E_A_ADSR, E_M_VCF, E_M_VCA, E_R_V1, E_R_V2, E_SH, E_GATE, E_CLOCK,
    E_VP1, E_VP2, E_VP3, E_VP4, E_VP5, E_VP6, E_LAG, E_SWA, E_SWB, E_SWC, E_ENVF, E_PAN, E_REVERB, NB_ENTREES
};
/** Liaisons internes, d'après le manuel. */
inline const uint8_t* usine() {
    static const uint8_t u[NB_ENTREES] = {
        S_KBD, S_SH, S_ADSR, S_V2_SINE,
        S_KBD, S_SH, S_ADSR, S_V1_SQR, S_NOISE,
        S_KBD, S_NOISE, S_ADSR, S_V2_SINE,
        S_RING, S_V1_SQR, S_V2_PULSE, S_V3_SAW, S_NOISE, S_KBD, S_ADSR, S_V2_SINE,
        S_VCF, S_RING, S_AR, S_ADSR, S_VCF, S_VCA, S_V1_SAW, S_V2_SINE, S_NOISE, S_CLOCK, S_RIEN,
        S_RIEN, S_MOINS10, S_RIEN, S_KBD, S_RIEN, S_PLUS10, S_ENVF, S_RIEN, S_RIEN, S_RIEN,
        S_PREAMP, S_MIX, S_MIX};
    return u;
}

inline float exp2r(float x) {
    x = std::min(30.f, std::max(-30.f, x));
    const int e = (int)(x + 64.f) - 64;  // partie entière, vers le bas
    const float f = x - (float)e;
    const float m = 1.f + f * (.6931472f + f * (.2402265f + f * (.0555033f + f * (.0096180f + f * .0013400f))));
    int32_t b;
    std::memcpy(&b, &m, 4);
    b += e * (1 << 23);
    float r;
    std::memcpy(&r, &b, 4);
    return r;
}
inline float tanhr(float x) {
    x = std::min(3.f, std::max(-3.f, x));
    const float q = x * x;
    return x * (27.f + q) / (27.f + 9.f * q);
}

/** VCO à cœur en dent de scie ; les autres formes en sont tirées, comme sur la machine. */
struct Vco {
    float ph = 0.f, saw = 0.f, pulse = 0.f, tri = 0.f;
    static float coin(float p, float dt, float inv) {
        if (p < dt) { const float t = p * inv; return t + t - t * t - 1.f; }
        if (p > 1.f - dt) { const float t = (p - 1.f) * inv; return t * t + t + t + 1.f; }
        return 0.f;
    }
    void pas(float dt, float largeur) {
        ph += dt;
        if (ph >= 1.f) ph -= 1.f;
        const float inv = 1.f / dt, c = coin(ph, dt, inv);
        saw = 5.f * (2.f * ph - c);  // 0 à +10 V
        float q = ph - largeur;
        if (q < 0.f) q += 1.f;
        pulse = 5.f + 5.f * ((ph < largeur ? 1.f : -1.f) + c - coin(q, dt, inv));
        tri = 5.f - 20.f * std::fabs(ph - .5f);  // ±5 V
        tri = -tri;
    }
};

/** Enveloppe à segments exponentiels. L'attaque vise 17,5 V et s'arrête à 10 V (mesure publiée par KTH, 2023). */
struct Enveloppe {
    float v = 0.f, a = 1.f, d = 1.f, r = 1.f, tenue = 10.f;
    bool monte = false, porte = false;
    void declencher() { monte = true; }
    void pas() {
        if (!porte) { monte = false; v -= v * r; if (v < 1e-5f) v = 0.f; return; }
        if (monte) { v += (17.5f - v) * a; if (v >= 10.f) { v = 10.f; monte = false; } }
        else v += (tenue - v) * d;
    }
};

class Moteur {
public:
    Clavier clavier;

    Moteur() {
        for (int i = 0; i < NB; ++i) { cible[i].store(defauts()[i]); p[i] = defauts()[i]; }
        for (int i = 0; i < NB_ENTREES; ++i) source[i].store(usine()[i]);
        // Filtre de décimation : sinus cardinal fenêtré (Blackman), coupure à 0,45 fois la fréquence de sortie
        float somme = 0.f;
        for (int i = 0; i < PRISES; ++i) {
            const double x = i - (PRISES - 1) / 2., w = (i + .5) / PRISES, pi = 3.14159265358979;
            const double s = std::sin(2 * pi * .45 / SUR * x) / (pi * x);
            fir[i] = (float)(s * (.42 - .5 * std::cos(2 * pi * w) + .08 * std::cos(4 * pi * w)));
            somme += fir[i];
        }
        for (float& f : fir) f /= somme;
        o[S_MOINS10] = -10.f;
        o[S_PLUS10] = 10.f;
    }

    // --- Appelés depuis l'interface ---
    void param(int i, float x) { if (i >= 0 && i < NB) cible[i].store(std::min(1.f, std::max(0.f, x)), std::memory_order_relaxed); }
    /** Branche la sortie [s] dans l'entrée [e] ; s < 0 : câble retiré, la liaison d'usine revient. */
    void cable(int e, int s) { if (e >= 0 && e < NB_ENTREES && s < NB_SORTIES) source[e].store((uint8_t)(s < 0 ? usine()[e] : s | CABLE), std::memory_order_relaxed); }

    /** Molette de hauteur du clavier MIDI, en demi-tons. */
    void molette(float demiTons) { pliage.store(demiTons / 12.f, std::memory_order_relaxed); }

    /** Enregistrement : le fil audio remplit une file stéréo, l'interface la vide régulièrement. */
    void enregistrer(bool oui) {
        if (oui) lu.store(ecrit.load());
        debordement.store(false);
        enregistre.store(oui);
    }
    bool aDeborde() const { return debordement.load(); }
    int lireEnregistrement(float* t, int n) {
        const uint32_t l = lu.load(std::memory_order_relaxed), e = ecrit.load(std::memory_order_acquire);
        const int k = (int)std::min<uint32_t>(e - l, (uint32_t)n) & ~1;
        for (int i = 0; i < k; ++i) t[i] = file[(l + i) & (FILE_REC - 1)];
        lu.store(l + k, std::memory_order_release);
        return k;
    }

    // --- Fil audio ---
    void rendreMono(float* g, int n, float freq) {
        if (freq != fs) preparer(freq);
        while (n > 0) {
            const int k = std::min(n, BLOC);
            float d[BLOC];
            bloc(g, d, k, nullptr);  // côté gauche
            g += k;
            n -= k;
        }
    }
    /** [mic] : entrée micro, ±1, ou nul. */
    void rendre(float* stereo, int n, float freq, const float* mic = nullptr) {
        if (freq != fs) preparer(freq);
        float t[BLOC], d[BLOC];
        const float* debut = stereo;
        const uint32_t total = 2u * (uint32_t)n;
        while (n > 0) {
            const int k = std::min(n, BLOC);
            bloc(t, d, k, mic);
            if (mic) mic += k;
            for (int i = 0; i < k; ++i) { stereo[2 * i] = t[i]; stereo[2 * i + 1] = d[i]; }
            stereo += 2 * k;
            n -= k;
        }
        if (enregistre.load()) {
            const uint32_t e = ecrit.load(std::memory_order_relaxed);
            if (e - lu.load(std::memory_order_acquire) + total > FILE_REC) debordement.store(true);
            else {
                for (uint32_t i = 0; i < total; ++i) file[(e + i) & (FILE_REC - 1)] = debut[i];
                ecrit.store(e + total, std::memory_order_release);
            }
        }
    }
    /** Deux canaux séparés, sans enregistrement : pour le plugin MPC. */
    void rendreSepare(float* g, float* d, int n, float freq) {
        if (freq != fs) preparer(freq);
        while (n > 0) {
            const int k = std::min(n, BLOC);
            bloc(g, d, k, nullptr);
            g += k;
            d += k;
            n -= k;
        }
    }
    /** Dernière tension d'une prise, pour les tests. */
    float prise(int s) const { return o[s]; }

private:
    static float carre(float x) { return x * x; }
    float coef(float tau) const { return 1.f - std::exp(-1.f / (tau * fs)); }

    void preparer(float freq) {
        fs = freq;
        invSur = 1.f / (fs * SUR);
        hpDc = 1.f - std::exp(-6.2832f * 3.f * invSur);
        hpMic = 1.f - std::exp(-6.2832f * 30.f / fs);
        kSuivi = 1.f - std::exp(-6.2832f * 18.f / fs);
        hpRev = 1.f - std::exp(-6.2832f * 90.f / fs);
        ressorts.preparer(fs);
    }

    void reglages() {
        for (int i = 0; i < NB; ++i) p[i] += (cible[i].load(std::memory_order_relaxed) - p[i]) * .06f;
        for (int i = 0; i < NB_ENTREES; ++i) { brut[i] = source[i].load(std::memory_order_relaxed); src[i] = brut[i] & (CABLE - 1); }
        bool rev = cible[REV_L].load(std::memory_order_relaxed) > 0.f || cible[REV_R].load(std::memory_order_relaxed) > 0.f || p[REV_L] > .001f || p[REV_R] > .001f;
        for (int i = 0; i < NB_ENTREES; ++i) rev |= src[i] == S_REVERB;
        if (revUtile && !rev) { ressorts.vider(); o[S_REVERB] = lpRev1 = lpRev2 = 0.f; }
        revUtile = rev;
        static const int F[3] = {V1_FREQ, V2_FREQ, V3_FREQ}, L[3] = {V1_LF, V2_LF, V3_LF}, K[3] = {E_V1_KBD, E_V2_KBD, E_V3_KBD};
        for (int i = 0; i < 3; ++i) {
            const bool lf = cible[L[i]].load(std::memory_order_relaxed) > .5f;
            // Audio : 10 Hz à 10 kHz. LF : 0,03 à 30 Hz, et le clavier ne commande plus la hauteur, sauf si un câble l'y relie.
            base[i] = (lf ? -5.05889f + 9.96578f * p[F[i]] : 3.321928f + 10.f * p[F[i]]) + (p[F[i] + 1] - .5f) * .5f;
            if (lf && brut[K[i]] == S_KBD) src[K[i]] = S_RIEN;
        }
        // ANALOG : chaque circuit dérive lentement, et suit le clavier avec sa petite erreur
        const float an = p[ANALOG];
        pas += BLOC;
        if (pas > (int)(1.1f * fs)) {
            pas = 0;
            for (float& v : vise) { graine2 = graine2 * 1664525u + 1013904223u; v = (float)(int32_t)graine2 * (1.f / 2147483648.f); }
        }
        const float lent = (float)BLOC / (1.6f * fs);
        for (int i = 0; i < 4; ++i) derive[i] += (vise[i] - derive[i]) * lent;
        static const float ERREUR[3] = {.0022f, -.0016f, .0009f};
        for (int i = 0; i < 3; ++i) base[i] += an * (derive[i] * .014f + kbd * ERREUR[i]);
        fuite = an * an * .0005f;      // les oscillateurs passent un peu à travers le VCA fermé
        souffle = an * an * .006f;
        for (int i = 0; i < NB; ++i) q[i] = carre(p[i]);  // course des atténuateurs, plus fine en bas
        // ADSR vers la hauteur : 10 octaves à fond, comme la machine, mais moins d'une octave à mi-course (sinon la note siffle)
        for (int e : {V1_ADSR, V2_ADSR, V3_ADSR}) q[e] *= q[e];
        for (int e : {V1_SH, V1_ADSR, V1_FM, V2_SH, V2_ADSR, V2_FM, V3_NOISE, V3_ADSR, V3_FM, F_RING, F_V1, F_V2, F_V3, F_NOISE, F_ADSR, F_LFO, A_VCF, A_RING, M_VCF, M_VCA, R_V1, R_V2, N_LEVEL, SH_LEVEL})
            if (p[e] < .002f && cible[e].load(std::memory_order_relaxed) == 0.f) q[e] = 0.f;
        baseF = 3.321928f + 10.f * p[F_FREQ] + (p[F_FINE] - .5f) * .5f + an * derive[3] * .05f;
        tardif = cible[F_TYPE].load(std::memory_order_relaxed) > .5f;
        // 4072 : la résonance reste discrète jusqu'en haut de course, où elle part d'un coup
        resonance = 4.6f * (tardif ? std::pow(p[F_RES], 1.7f) : p[F_RES]);
        limiteF = tardif ? 12000.f : 35000.f;
        gMic = p[MICRO] * 2.f * std::pow(100.f, p[PRE_G]);
        panG = std::min(1.f, 2.f - 2.f * p[PAN]);
        panD = std::min(1.f, 2.f * p[PAN]);
        const float ln = .8473f;  // durée d'attaque affichée = temps pour atteindre 10 V
        adsr.a = coef(.002f * std::pow(1500.f, p[ADSR_A]) / ln);
        adsr.d = coef(.005f * std::pow(2000.f, p[ADSR_D]) / 5.f);
        adsr.r = coef(.005f * std::pow(2000.f, p[ADSR_R]) / 5.f);
        adsr.tenue = 10.f * p[ADSR_S];
        ar.a = coef(.002f * std::pow(1500.f, p[AR_A]) / ln);
        ar.r = coef(.005f * std::pow(2000.f, p[AR_R]) / 5.f);
        ringDc = cible[R_DC].load(std::memory_order_relaxed) > .5f;
        gateSh = cible[GATE_SH].load(std::memory_order_relaxed) > .5f;
        dtClock = .2f * std::pow(120.f, p[SH_RATE]) / fs;
        const float fc = std::min(.49f, 30.f * std::pow(700.f, p[N_COLOR]) / fs);
        kBruit = p[N_COLOR] > .99f ? 1.f : 1.f - std::exp(-6.2832f * fc);
        gBruit = 2.f * std::sqrt((2.f - kBruit) / kBruit) * q[N_LEVEL];  // même énergie quelle que soit la couleur
        glisse = p[PORTA] < .01f ? 1.f : coef(.01f * std::pow(150.f, p[PORTA]) / 4.f);
        kLag = 1.f - std::exp(-4.f * invSur / (.001f * std::pow(2000.f, p[LAG_T])));  // 1 ms à 2 s
        volume = q[VOLUME];

        const uint32_t e = clavier.etat();
        const uint32_t coups = e >> 9;
        noteV = ((float)(e & 255) - 60.f) / 12.f;
        plie = pliage.load(std::memory_order_relaxed);
        porteKbd = (e & 256) != 0;
        frappe = coups != coupsVus;
        coupsVus = coups;
        if (frappe && !porteKbd) bref = (int)(.004f * fs);  // frappe plus courte qu'un bloc : elle doit s'entendre
        if (frappe && porteKbd && !jouait) kbd = p[PORTA] < .01f ? noteV : kbd;
        jouait = porteKbd;
    }

    void bloc(float* g, float* d, int n, const float* mic) {
        reglages();
        float *e = tampon + PRISES, *f = tamponD + PRISES;
        for (int i = 0; i < n; ++i) {
            commande();
            const float avant = micro, m = mic ? mic[i] : 0.f;
            dcMic += (m - dcMic) * hpMic;
            micro = m - dcMic;
            for (int s = 0; s < SUR; ++s) {
                o[S_PREAMP] = 10.f * tanhr((avant + (micro - avant) * (float)(s + 1) * (1.f / SUR)) * gMic * .1f);
                echantillon(*e++, *f++);
            }
        }
        for (int i = 0; i < n; ++i) {
            const float *x = tampon + (i + 1) * SUR, *z = tamponD + (i + 1) * SUR;
            float y = 0.f, w = 0.f;
            for (int k = 0; k < PRISES; ++k) y += x[k] * fir[k];
            for (int k = 0; k < PRISES; ++k) w += z[k] * fir[k];
            g[i] = std::min(1.f, std::max(-1.f, y));
            d[i] = std::min(1.f, std::max(-1.f, w));
        }
        std::memmove(tampon, tampon + n * SUR, sizeof(float) * PRISES);
        std::memmove(tamponD, tamponD + n * SUR, sizeof(float) * PRISES);
    }

    /** Clavier, horloge, bruit et enveloppes : une fois par échantillon de sortie. */
    void commande() {
        // Réverbe : bande étroite, calculée à la fréquence de sortie sur la moyenne des échantillons fins
        // et seulement si on l'entend : c'est près de la moitié du calcul
        const float r = versRev * (1.f / SUR);
        versRev = 0.f;
        if (revUtile) {
        dcRev += (r - dcRev) * hpRev;
        const float x0 = 8.f * tanhr((r - dcRev) * .125f);
        const float brutR = ressorts.pas(x0);
        lpRev1 += (brutR - lpRev1) * .45f;
        lpRev2 += (lpRev1 - lpRev2) * .45f;
        o[S_REVERB] = borne(lpRev2 * .7f);
        }
        // Suiveur : redressé puis lissé ; 1 V de crête donne environ 5 V
        suivi1 += (std::fabs(in(E_ENVF)) * p[ENV_L] * 7.85f - suivi1) * kSuivi;
        suivi2 += (suivi1 - suivi2) * kSuivi;
        o[S_ENVF] = std::min(10.f, suivi2);
        kbd += (noteV - kbd) * glisse;
        kbdBend += (plie - kbdBend) * .01f;
        o[S_KBD] = kbd + kbdBend;
        graine = graine * 1664525u + 1013904223u;
        const float blanc = (float)(int32_t)graine * (1.f / 2147483648.f);
        rose += (blanc - rose) * kBruit;
        bruitVca = blanc * souffle;
        o[S_NOISE] = std::min(10.f, std::max(-10.f, rose * gBruit * 1.7f));
        phClock += dtClock;
        const bool tour = phClock >= 1.f;
        if (tour) phClock -= 1.f;
        const float ext = in(E_CLOCK);
        const bool haut = ext > (extHaut ? .5f : 1.5f), front = haut && !extHaut;
        extHaut = haut;
        if (src[E_CLOCK] == S_RIEN ? tour : front) {
            const float x = in(E_SH);
            versB = !versB;  // le commutateur change de côté à chaque coup d'horloge
            o[S_SH] = std::min(10.f, std::max(-10.f, x * q[SH_LEVEL] * 1.5f));
        }
        o[S_CLOCK] = phClock < .5f ? 10.f : 0.f;
        if (bref > 0) --bref;
        const bool touche = porteKbd || bref > 0;
        if (frappe) trig = (int)(.005f * fs);
        o[S_GATE] = touche ? 10.f : 0.f;
        o[S_TRIG] = trig > 0 ? 10.f : 0.f;
        if (trig > 0) --trig;
        const bool porte = gateSh ? in(E_GATE) > (portePrec ? .5f : 1.5f) : touche;
        adsr.porte = ar.porte = porte;
        const bool coup = !gateSh && frappe;
        frappe = false;
        if (coup || (porte && !portePrec)) { adsr.declencher(); if (!portePrec) ar.declencher(); }
        portePrec = porte;
        adsr.pas();
        ar.pas();
        if (ar.porte && !ar.monte) ar.v = 10.f;
        o[S_ADSR] = adsr.v;
        o[S_AR] = ar.v;
    }

    float in(int e) const { return o[src[e]]; }
    float dt(float octaves) const { return std::min(.2f, std::max(1e-8f, exp2r(octaves) * invSur)); }

    void echantillon(float& gauche, float& droite) {
        // Tensions : chaque inverseur sort la somme de ses entrées, retournée
        o[S_INV1] = borne(-(in(E_VP1) * p[VP1] + in(E_VP2) * p[VP2] + in(E_VP3) * p[VP3] + in(E_VP4) * p[VP4]));
        o[S_INV2] = borne(-(in(E_VP5) * p[VP5] + in(E_VP6) * p[VP6]));
        o[S_LAG] += (in(E_LAG) - o[S_LAG]) * kLag;
        o[S_SWC] = in(versB ? E_SWB : E_SWA);
        o[S_SWA] = versB ? 0.f : in(E_SWC);
        o[S_SWB] = versB ? in(E_SWC) : 0.f;
        v2.pas(dt(base[1] + in(E_V2_KBD) + in(E_V2_SH) * q[V2_SH] + in(E_V2_ADSR) * q[V2_ADSR] + in(E_V2_FM) * q[V2_FM]),
               std::min(.95f, std::max(.05f, .1f + .8f * p[V2_PW] + in(E_V2_PWM) * q[V2_PWM] * .1f)));
        o[S_V2_TRI] = v2.tri;
        o[S_V2_SAW] = v2.saw;
        o[S_V2_PULSE] = v2.pulse;
        const float t = v2.tri * .2f, t2 = t * t;  // triangle adouci en sinus
        o[S_V2_SINE] = 5.f * t * (1.570796f - t2 * (.645964f - t2 * (.0796926f - t2 * .0046818f)));
        v1.pas(dt(base[0] + in(E_V1_KBD) + in(E_V1_SH) * q[V1_SH] + in(E_V1_ADSR) * q[V1_ADSR] + in(E_V1_FM) * q[V1_FM]), .5f);
        o[S_V1_SAW] = v1.saw;
        o[S_V1_SQR] = v1.pulse;
        v3.pas(dt(base[2] + in(E_V3_KBD) + in(E_V3_NOISE) * q[V3_NOISE] + in(E_V3_ADSR) * q[V3_ADSR] + in(E_V3_FM) * q[V3_FM]), .1f + .8f * p[V3_PW]);
        o[S_V3_SAW] = v3.saw;
        o[S_V3_PULSE] = v3.pulse;

        float a = in(E_R_V1), b = in(E_R_V2);
        dcA += (a - dcA) * hpDc;
        dcB += (b - dcB) * hpDc;
        if (!ringDc) { a -= dcA; b -= dcB; }
        o[S_RING] = borne(a * q[R_V1] * b * q[R_V2] * .2f);

        o[S_VCF] = filtre(in(E_F_RING) * q[F_RING] + in(E_F_V1) * q[F_V1] + in(E_F_V2) * q[F_V2] + in(E_F_V3) * q[F_V3] + in(E_F_NOISE) * q[F_NOISE],
                          baseF + in(E_F_KBD) + in(E_F_ADSR) * q[F_ADSR] + in(E_F_LFO) * q[F_LFO]);

        // VCA : AR en commande linéaire, ADSR en exponentiel (10 dB par volt)
        const float ex = in(E_A_ADSR) * p[A_ADSR];
        const float gain = std::min(1.5f, std::max(0.f, p[A_INIT] + in(E_A_AR) * p[A_AR] * .1f) + (ex > .01f ? exp2r((std::min(ex, 10.f) - 10.f) * 1.660964f) : 0.f));
        o[S_VCA] = 12.f * tanhr((in(E_A_VCF) * q[A_VCF] - in(E_A_RING) * q[A_RING]) * (gain + fuite) * (1.f / 12.f)) + bruitVca;

        const float m = in(E_M_VCF) * q[M_VCF] + in(E_M_VCA) * q[M_VCA];
        o[S_MIX] = m;
        versRev += in(E_REVERB);
        const float pan = in(E_PAN), rev = o[S_REVERB];
        dcM += (pan - dcM) * hpDc;
        gauche = tanhr(((pan - dcM) * panG + rev * q[REV_L]) * volume * .5f);
        droite = tanhr(((pan - dcM) * panD + rev * q[REV_R]) * volume * .5f);
    }
    static float borne(float x) { return std::min(12.f, std::max(-12.f, x)); }

    /**
     * Échelle à quatre pôles de type 4012, résolue sans retard dans la boucle. La saturation est à l'entrée de l'échelle ;
     * Type 4072 : coupure limitée à 12 kHz et saturation à chaque étage.
     * [LIM] et [GAIN] donnent l'auto-oscillation d'environ ±6 V mesurée par KTH à résonance maximale.
     */
    float filtre(float x, float octaves) {
        constexpr float LIM = 24.f, GAIN = 1.4f;
        dcF += (x - dcF) * hpDc;
        x = (x - dcF) * .8f + 1e-5f;
        const float w = 3.14159265f * std::min(exp2r(octaves), std::min(limiteF, .3f / invSur)) * invSur, w2 = w * w;
        const float g = w * (1.f + w2 * (.3333333f + w2 * (.1333333f + w2 * .0539683f)));  // tangente
        const float G = g / (1.f + g), H = 1.f / (1.f + g);
        const float S = H * (((s[0] * G + s[1]) * G + s[2]) * G + s[3]);
        const float G4 = G * G * G * G;
        float u = LIM * tanhr((x - resonance * S) / ((1.f + resonance * G4) * LIM));
        for (float& z : s) {
            const float e = u - z;
            const float v = (tardif ? 26.f * tanhr(e * (1.f / 26.f)) : e) * G;  // 4072 : chaque étage sature
            u = v + z;
            z = u + v;
        }
        return GAIN * u;
    }

    std::atomic<float> cible[NB];
    std::atomic<uint8_t> source[NB_ENTREES];
    float p[NB], q[NB] = {}, o[NB_SORTIES] = {}, base[3] = {}, s[4] = {};
    static constexpr int CABLE = 128;  // marque un câble posé par l'utilisateur
    uint8_t src[NB_ENTREES] = {}, brut[NB_ENTREES] = {};
    float fir[PRISES], tampon[PRISES + BLOC * SUR + 4] = {}, tamponD[PRISES + BLOC * SUR + 4] = {};
    Ressorts ressorts;
    bool revUtile = false;
    float micro = 0.f, dcMic = 0.f, hpMic = 0.f, gMic = 0.f, kSuivi = 0.f, suivi1 = 0.f, suivi2 = 0.f;
    float versRev = 0.f, dcRev = 0.f, hpRev = 0.f, lpRev1 = 0.f, lpRev2 = 0.f, panG = 1.f, panD = 1.f, limiteF = 35000.f;
    bool tardif = false;
    float derive[4] = {}, vise[4] = {}, fuite = 0.f, souffle = 0.f, bruitVca = 0.f, plie = 0.f, kbdBend = 0.f;
    uint32_t graine2 = 1971;
    int pas = 1 << 30;
    std::atomic<float> pliage{0.f};
    static constexpr uint32_t FILE_REC = 1 << 17;  // plus d'une seconde en stéréo
    float file[FILE_REC] = {};
    std::atomic<uint32_t> ecrit{0}, lu{0};
    std::atomic<bool> enregistre{false}, debordement{false};
    Vco v1, v2, v3;
    Enveloppe adsr, ar;
    float fs = 0.f, invSur = 0.f, hpDc = 0.f, dcF = 0.f, dcM = 0.f, dcA = 0.f, dcB = 0.f;
    float baseF = 0.f, resonance = 0.f, kbd = 0.f, noteV = 0.f, glisse = 1.f, volume = 0.f;
    float phClock = 0.f, dtClock = 0.f, rose = 0.f, kBruit = 1.f, gBruit = 0.f;
    uint32_t graine = 2600, coupsVus = 0;
    int bref = 0, trig = 0;
    float kLag = 1.f;
    bool extHaut = false, versB = false;
    bool ringDc = false, gateSh = false, porteKbd = false, portePrec = false, frappe = false, jouait = false;
};
}  // namespace a26
