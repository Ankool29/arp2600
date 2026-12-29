#include <chrono>
#include <cstdio>
#include <memory>
#include <random>
#include <vector>
#include "moteur.h"
#include <string>
#if __has_include("presets.inc")
#define PRESETS
struct PresetUsine { const char* nom; std::vector<std::pair<int, float>> v; std::vector<std::pair<int, int>> c; };
namespace a26 {
#include "presets.inc"
}
#endif
using namespace a26;
static int rates = 0;
#define VERIF(c, ...) do { const bool ok_ = (c); std::printf(ok_ ? "ok   " : "RATE "); std::printf(__VA_ARGS__); std::puts(""); if (!ok_) ++rates; } while (0)
constexpr float FS = 48000.f;
using V = std::vector<float>;
static void rendreRien(Moteur& m) { float x[4800]; m.rendreMono(x, 4800, FS); }
static std::unique_ptr<Moteur> neuf() { std::unique_ptr<Moteur> m(new Moteur); m->param(ANALOG, 0); rendreRien(*m); return m; }
static V rendre(Moteur& m, float s) { V x((size_t)(s * FS)); m.rendreMono(x.data(), (int)x.size(), FS); return x; }
static float eff(const V& x) { double s = 0; for (float a : x) s += a * a; return (float)std::sqrt(s / x.size()); }
/** Amplitude d'une fréquence (Goertzel, fenêtre de Hann). */
static double raie(const V& x, double f) {
    double re = 0, im = 0; const size_t n = x.size();
    for (size_t i = 0; i < n; ++i) { const double w = .5 - .5 * std::cos(6.283185307 * i / n), a = 6.283185307 * f * i / FS; re += x[i] * w * std::cos(a); im += x[i] * w * std::sin(a); }
    return 4 * std::sqrt(re * re + im * im) / n;
}
static double hauteur(const V& x) { // passages par zéro montants, interpolés
    double a = -1, b = -1; int k = 0;
    for (size_t i = 1; i < x.size(); ++i) if (x[i - 1] < 0 && x[i] >= 0) { const double t = i - 1 + x[i - 1] / (x[i - 1] - x[i]); if (a < 0) a = t; else { b = t; ++k; } }
    return k ? k * FS / (b - a) : 0;
}
static double db(double x) { return 20 * std::log10(x + 1e-12); }
static float fr(double hz) { return (float)(std::log2(hz / 10) / 10); }
static void seul(Moteur& m, int entree) { // une seule source, VCA ouvert
    for (int i : {F_RING, F_V1, F_V2, F_V3, F_NOISE, F_ADSR, F_RES, A_AR}) m.param(i, 0);
    m.param(A_INIT, 1); m.param(entree, .5f); m.param(F_FREQ, 1);
}

int main() {
    { auto m = neuf(); V x = rendre(*m, 1); VERIF(eff(x) < 1e-5f, "silence sans touche : %.1e", eff(x));
      m->clavier.enfoncer(60); x = rendre(*m, 1); VERIF(eff(x) > .03f, "son de depart : niveau %.3f", eff(x));
      float c = 0; for (float a : x) c = std::max(c, std::fabs(a)); VERIF(c < .95f, "crete %.2f", c);
      m->clavier.lacher(60); rendre(*m, 1.5f); x = rendre(*m, .5f); VERIF(eff(x) < 1e-4f, "relache : %.1e", eff(x)); }
    for (int note : {36, 60, 84}) { auto m = neuf(); seul(*m, F_V3); m->param(V3_FREQ, fr(261.6256)); m->clavier.enfoncer(note); rendre(*m, .5f);
      const double f = hauteur(rendre(*m, 1)), v = 261.6256 * std::pow(2, (note - 60) / 12.); VERIF(std::fabs(1200 * std::log2(f / v)) < 2, "1 V/octave, note %d : %.2f Hz (ecart %.2f ct)", note, f, 1200 * std::log2(f / v)); }
    { auto m = neuf(); seul(*m, F_V3); m->param(V3_FREQ, fr(3137)); rendre(*m, .5f); V x = rendre(*m, 1); double pire = 0, f0 = hauteur(x);
      for (double f = 100; f < 15000; f += 7) { const double r = std::fmod(f, f0); if (std::min(r, f0 - r) > 60) pire = std::max(pire, raie(x, f)); }
      VERIF(db(pire / raie(x, f0)) < -70, "repliement d'une dent de scie a 3 kHz : %.0f dB", db(pire / raie(x, f0))); }
    { auto m = neuf(); seul(*m, F_V3); m->param(V3_FREQ, 1); m->param(V3_LF, 1); m->param(V3_FINE, .5f); rendre(*m, .5f); const double f = hauteur(rendre(*m, 4)); VERIF(std::fabs(f - 30) < 1, "mode LF, haut de course : %.1f Hz", f); }
    { // pente du filtre : bruit remplacé par la sinusoïde du VCO 2 envoyée par câble
      auto m = neuf(); seul(*m, F_V1); m->cable(E_F_V1, S_V2_SINE); m->param(V2_FINE, .5f); m->param(F_V1, .3f); m->param(V2_FREQ, fr(2000)); rendre(*m, .5f); const double a = raie(rendre(*m, .5f), 2000);
      m->param(F_FREQ, fr(1000)); rendre(*m, .5f); const double b = raie(rendre(*m, .5f), 2000); m->param(F_FREQ, fr(500)); rendre(*m, .5f); const double c = raie(rendre(*m, .5f), 2000);
      VERIF(std::fabs(db(b / a) + 28) < 2, "une octave au-dessus de la coupure : %.1f dB", db(b / a)); VERIF(std::fabs(db(c / b) + 21.2) < 3, "octave suivante : %.1f dB (24 dB/oct a la limite)", db(c / b)); }
    for (double hz : {100., 1000., 5000.}) { auto m = neuf(); seul(*m, F_V1); m->param(F_V1, 0); m->param(F_RES, 1); m->param(F_FREQ, fr(hz)); rendre(*m, 1); const double f = hauteur(rendre(*m, 1));
      float c = 0; for (int i = 0; i < 4000; ++i) { float y; m->rendreMono(&y, 1, FS); c = std::max(c, std::fabs(m->prise(S_VCF))); }
      VERIF(std::fabs(1200 * std::log2(f / hz)) < 25 && c > 5 && c < 7.5f, "auto-oscillation demandee a %.0f Hz : %.1f Hz, %.1f V", hz, f, c); }
    { auto m = neuf(); m->param(F_RES, .8f); seul(*m, F_V1); m->param(F_V1, 0); m->param(F_RES, .8f); m->param(F_FREQ, .6f); rendre(*m, 1); VERIF(eff(rendre(*m, .5f)) < 1e-3f, "pas d'auto-oscillation a 80 %%"); }
    { auto m = neuf(); m->param(ADSR_A, .7f); m->param(ADSR_S, .4f); rendre(*m, .2f); m->clavier.enfoncer(60); const double voulu = .002 * std::pow(1500, .7); double t = 0; float y;
      while (m->prise(S_ADSR) < 9.99f && t < 5) { m->rendreMono(&y, 1, FS); t += 1 / FS; } VERIF(std::fabs(t / voulu - 1) < .05, "attaque %.3f s pour %.3f s", t, voulu); rendre(*m, 3); VERIF(std::fabs(m->prise(S_ADSR) - 4) < .1f, "sustain %.2f V", m->prise(S_ADSR)); }
    { auto m = neuf(); rendre(*m, .1f); m->clavier.enfoncer(60); m->clavier.lacher(60); VERIF(eff(rendre(*m, .1f)) > .003f, "frappe plus courte qu'un bloc : entendue"); }
    { auto m = neuf(); auto& c = m->clavier; auto e = [&] { return (int)(c.etat() & 511); }; c.enfoncer(60); c.enfoncer(64); bool ok = e() == (64 | 256); c.lacher(64); ok &= e() == (60 | 256); c.lacher(60); ok &= !(e() & 256);
      c.maintenir(true); c.enfoncer(50); c.lacher(50); ok &= e() == (50 | 256); c.enfoncer(55); c.lacher(55); ok &= e() == (55 | 256); c.maintenir(false); ok &= !(e() & 256); VERIF(ok, "clavier : derniere touche, retour, HOLD"); }
    { auto m = neuf(); m->param(GATE_SH, 1); m->param(SH_RATE, .8f); rendre(*m, .5f); int k = 0; bool av = false; float y, v = 0; int chg = 0;
      for (int i = 0; i < 96000; ++i) { m->rendreMono(&y, 1, FS); const bool h = m->prise(S_CLOCK) > 5; k += h && !av; av = h; chg += m->prise(S_SH) != v; v = m->prise(S_SH); } const double hz = .2 * std::pow(120, .8); VERIF(std::fabs(k / 2. - hz) < .8 && std::abs(chg - k) < 2, "horloge %.1f Hz, S/H change %d fois", k / 2., chg); }
    { auto m = neuf(); seul(*m, F_RING); m->param(V1_FREQ, fr(1000)); m->param(V2_FREQ, fr(300)); m->param(V2_FINE, .5f); m->cable(E_R_V1, S_V2_SINE); rendre(*m, .5f); V x = rendre(*m, .5f); VERIF(db(raie(x, 300) / raie(x, 600)) < -40, "ring modulator : porteuse rejetee a %.0f dB", db(raie(x, 300) / raie(x, 600))); }
    { auto m = neuf(); m->param(GATE_SH, 1); m->param(V2_LF, 1); m->param(V2_FREQ, .6f); m->cable(E_GATE, S_V2_PULSE); m->cable(E_CLOCK, S_V2_PULSE); m->param(ADSR_A, 0); m->param(ADSR_R, 0); m->param(ADSR_S, 1); rendre(*m, .5f);
      int coups = 0, chg = 0; bool av = false; float y, v = m->prise(S_SH); for (int i = 0; i < 96000; ++i) { m->rendreMono(&y, 1, FS); const bool h = m->prise(S_ADSR) > 5; coups += h && !av; av = h; chg += m->prise(S_SH) != v; v = m->prise(S_SH); }
      const double hz = .03 * std::pow(1000, .6); VERIF(std::fabs(coups / 2. - hz) < .8 && std::abs(coups - chg) < 2, "VCO 2 lent cable sur GATE et CLOCK : %.1f enveloppes/s, S/H change %d fois", coups / 2., chg); }
    { auto m = neuf(); seul(*m, F_V3); m->param(V3_LF, 1); m->param(V3_FREQ, 1); m->clavier.enfoncer(84); rendre(*m, .5f); const double a = hauteur(rendre(*m, 2)); m->cable(E_V3_KBD, S_KBD); rendre(*m, .2f); const double b = hauteur(rendre(*m, 2));
      m->cable(E_V3_KBD, -1); rendre(*m, .2f); const double c = hauteur(rendre(*m, 2)); VERIF(std::fabs(b / a - 4) < .1 && std::fabs(c / a - 1) < .05, "LF : clavier coupe (%.0f Hz), rendu par un cable (%.0f Hz), recoupe (%.0f Hz)", a, b, c); }
    for (float x : {.5f, .7f, 1.f}) { auto m = neuf(); seul(*m, F_V3); m->param(V3_ADSR, x); m->param(ADSR_S, .3f); m->clavier.enfoncer(60); rendre(*m, 3); const double o = std::log2(hauteur(rendre(*m, 1)) / 65.41), v = 3 * std::pow(x, 4); VERIF(std::fabs(o - v) < .03, "ADSR vers VCO a %.0f %% : +%.2f octave en tenue, +%.1f a l'attaque", x * 100, o, 10 * std::pow(x, 4)); }
    { auto m = neuf(); m->param(VP2, .3f); m->cable(E_VP1, S_ADSR); m->param(ADSR_S, .4f); m->cable(E_VP5, S_INV1); m->param(VP6, .1f); m->clavier.enfoncer(60); rendre(*m, 3); const float a = m->prise(S_INV1), b = m->prise(S_INV2); VERIF(std::fabs(a + 1) < .02f && std::fabs(b) < .02f, "inverseurs : -(4 - 3) = %.2f V, -(-1 + 1) = %.2f V", a, b); }
    { auto m = neuf(); m->param(VP4, 1); m->clavier.enfoncer(72); rendre(*m, .5f); VERIF(std::fabs(m->prise(S_INV1) + 1) < .01f, "clavier inverse : %.2f V", m->prise(S_INV1)); }
    { auto m = neuf(); m->cable(E_LAG, S_GATE); m->param(LAG_T, .7f); rendre(*m, .5f); m->clavier.enfoncer(60); double t = 0; float y; while (m->prise(S_LAG) < 9.8f && t < 5) { m->rendreMono(&y, 1, FS); t += 1 / FS; } const double v = .001 * std::pow(2000, .7); VERIF(std::fabs(t / v - 1) < .05, "lag : %.3f s pour %.3f s", t, v); }
    { auto m = neuf(); m->cable(E_SWA, S_PLUS10); m->cable(E_SWB, S_MOINS10); m->cable(E_SWC, S_PLUS10); rendre(*m, .1f); int chg = 0, faux = 0; float y, v = m->prise(S_SWC), h = m->prise(S_CLOCK), coups = 0;
      for (int i = 0; i < 96000; ++i) { m->rendreMono(&y, 1, FS); const float n = m->prise(S_SWC); chg += n != v; v = n; coups += m->prise(S_CLOCK) > h; h = m->prise(S_CLOCK); faux += (n > 0) != (m->prise(S_SWA) > 5) || (n < 0) != (m->prise(S_SWB) > 5); }
      VERIF(chg > 4 && std::abs(chg - coups) < 2 && !faux, "commutateur : %d bascules pour %.0f coups d'horloge", chg, coups); }
    { auto m = neuf(); int trig = 0; float y; bool gate = true; rendre(*m, .1f); m->clavier.enfoncer(60); for (int i = 0; i < 4800; ++i) { m->rendreMono(&y, 1, FS); trig += m->prise(S_TRIG) > 5; gate &= i < 32 || m->prise(S_GATE) > 5; } VERIF(gate && std::abs(trig - 240) < 3, "prises GATE et TRIG (%d echantillons)", trig); }
    { // micro : gain, suiveur, et déclenchement des enveloppes à la voix
      auto m = neuf(); m->param(MICRO, 1); m->param(PRE_G, .5f); m->param(GATE_SH, 1); m->cable(E_GATE, S_ENVF); V mic(48000), st(96000); for (size_t i = 0; i < mic.size(); ++i) mic[i] = .05f * std::sin(6.2832f * 300 * i / FS);
      m->rendre(st.data(), 48000, FS, mic.data()); const float s = m->prise(S_ENVF), a = m->prise(S_AR); m->rendre(st.data(), 48000, FS, nullptr); VERIF(std::fabs(s - 5) < .5f && a > 9 && m->prise(S_ENVF) < .01f && m->prise(S_AR) < .1f, "micro a 1 V : suiveur %.2f V, enveloppe declenchee %.1f V, puis %.2f V", s, a, m->prise(S_ENVF));
      m->param(MICRO, 0); m->rendre(st.data(), 48000, FS, mic.data()); m->rendre(st.data(), 48000, FS, mic.data()); VERIF(std::fabs(m->prise(S_PREAMP)) < 1e-4f, "micro coupe : %.1e V", m->prise(S_PREAMP)); }
    { auto m = neuf(); m->param(PAN, 0); m->clavier.enfoncer(60); V st(96000); m->rendre(st.data(), 48000, FS); V g, d; for (size_t i = 48000; i < 96000; i += 2) { g.push_back(st[i]); d.push_back(st[i + 1]); } VERIF(eff(g) > .02f && eff(d) < 1e-4f, "PAN a gauche : %.3f / %.1e", eff(g), eff(d)); }
    { auto m = neuf(); m->param(REV_R, 1); m->param(AR_R, 0); m->clavier.enfoncer(60); V st(96000); m->rendre(st.data(), 9600, FS); m->clavier.lacher(60); auto e = [&](float s) { V x((size_t)(2 * s * FS)); m->rendre(x.data(), (int)(s * FS), FS); double g = 0, d = 0; for (size_t i = 0; i < x.size(); i += 2) { g += x[i] * x[i]; d += x[i + 1] * x[i + 1]; } return std::pair<double, double>(std::sqrt(g * 2 / x.size()), std::sqrt(d * 2 / x.size())); };
      e(.15f); auto a = e(.2f); e(.8f); auto b = e(.2f); e(6); auto c = e(.2f); VERIF(a.second > .01 && a.first < .02 * a.second && db(b.second / a.second) < -15 && db(b.second / a.second) > -45 && c.second < 1e-3, "reverbe a droite : %.3f, %.0f dB une seconde apres (duree d'environ %.1f s)", a.second, db(b.second / a.second), -60 / db(b.second / a.second)); }
    { auto m = neuf(); seul(*m, F_V1); m->cable(E_F_V1, S_V2_SINE); m->param(V2_FREQ, fr(5000)); m->param(V2_FINE, .5f); m->param(V2_ADSR, 0); m->param(F_V1, .3f); m->param(F_FINE, 1); m->param(F_RES, 0); m->cable(E_V2_KBD, S_RIEN); rendre(*m, .5f); m->cable(E_F_V1, S_NOISE);
      auto aigu = [&](float t) { m->param(F_TYPE, t); rendre(*m, .5f); V x = rendre(*m, 2); V h; for (size_t i = 1; i < x.size(); ++i) h.push_back(x[i] - x[i - 1]); return eff(h); }; m->clavier.enfoncer(96); const float a = aigu(0), b = aigu(1); VERIF(b < a * .8f, "4072 plus sombre, filtre ouvert : %.0f dB d'aigus", db(b / a)); }
    for (double hz : {100., 1000., 5000.}) { auto m = neuf(); seul(*m, F_V1); m->param(F_V1, 0); m->param(F_TYPE, 1); m->param(F_RES, 1); m->param(F_FREQ, fr(hz)); rendre(*m, 1); const double f = hauteur(rendre(*m, 1)); float c = 0; for (int i = 0; i < 4000; ++i) { float y; m->rendreMono(&y, 1, FS); c = std::max(c, std::fabs(m->prise(S_VCF))); }
      VERIF(std::fabs(1200 * std::log2(f / hz)) < 60 && c > 3, "4072, auto-oscillation a %.0f Hz : %.1f Hz, %.1f V", hz, f, c); }
    { auto m = neuf(); m->param(ANALOG, 1); seul(*m, F_V3); m->param(V3_FREQ, fr(1000)); m->clavier.enfoncer(60); rendre(*m, 1); double bas = 1e9, haut = 0; for (int i = 0; i < 30; ++i) { const double f = hauteur(rendre(*m, .5f)); bas = std::min(bas, f); haut = std::max(haut, f); } const double ct = 1200 * std::log2(haut / bas); VERIF(ct > 2 && ct < 40, "ANALOG a fond : derive de %.0f cents en 15 s", ct);
      auto k = neuf(); k->param(ANALOG, 1); rendre(*k, 1); const float a = eff(rendre(*k, 1)); k->param(ANALOG, .3f); rendre(*k, 1); const float b = eff(rendre(*k, 1)); VERIF(db(a) > -90 && db(a) < -50 && db(b) < -78, "fond sonore : %.0f dB a fond, %.0f dB au depart", db(a), db(b)); }
    { auto m = neuf(); seul(*m, F_V3); m->param(V3_FREQ, fr(1000)); m->clavier.enfoncer(60); rendre(*m, .3f); m->molette(2); rendre(*m, .3f); const double f = hauteur(rendre(*m, .5f)); VERIF(std::fabs(1200 * std::log2(f / 1000) - 200) < 2, "molette de hauteur : %.1f Hz", f); }
    { auto m = neuf(); m->clavier.enfoncer(60); V st(9600), l(9600); m->enregistrer(true); m->rendre(st.data(), 4800, FS); int n = m->lireEnregistrement(l.data(), 9600); bool ok = n == 9600 && l == st && !m->aDeborde(); V gros(2 * 48000 * 2); m->rendre(gros.data(), 96000, FS); VERIF(ok && m->aDeborde(), "enregistrement : %d valeurs relues, debordement signale", n); }
#ifdef PRESETS
    for (const PresetUsine& u : presetsUsine) { auto m = neuf(); m->param(ANALOG, .3f); for (auto& v : u.v) m->param(v.first, v.second); for (auto& c : u.c) m->cable(c.first, c.second); rendre(*m, .3f); m->clavier.enfoncer(60); V st(4 * 96000); m->rendre(st.data(), 4 * 48000, FS); float c = 0; for (float a : st) c = std::max(c, std::fabs(a)); const float e = eff(st); m->clavier.lacher(60); rendre(*m, 4); const float f = eff(rendre(*m, 1)); const bool seul_ = std::string(u.nom).find("seul") != std::string::npos;
      VERIF(c > .12f && e > .002f && e < .45f && c < .99f && (f > .003f) == seul_, "preset %-22s niveau %.3f, crete %.2f, apres relachement %.4f", u.nom, e, c, f); }
#endif
    { std::mt19937 h(1); auto m = neuf(); bool ok = true; float c = 0; for (int t = 0; t < 1500 && ok; ++t) { for (int i = 0; i < 12; ++i) m->param(h() % NB, (h() % 5) * .25f); m->cable(h() % NB_ENTREES, (int)(h() % (NB_SORTIES + 1)) - 1); h() % 2 ? m->clavier.enfoncer(h() % 128) : m->clavier.lacher(h() % 128); for (float a : rendre(*m, .02f)) { ok &= std::isfinite(a); c = std::max(c, std::fabs(a)); } }
      VERIF(ok && c <= 1.05f, "1500 reglages et cables au hasard : stable, crete %.2f", c); }
    { auto m = neuf(); m->clavier.enfoncer(60); auto t = std::chrono::steady_clock::now(); rendre(*m, 20); const double s = std::chrono::duration<double>(std::chrono::steady_clock::now() - t).count(); VERIF(s < 4, "charge : %.1f %% d'un coeur de cette machine", s / 20 * 100); }
    std::printf(rates ? "%d test(s) en echec\n" : "tout est bon\n", rates);
    return rates != 0;
}
