// Synthe2600 pour MPC : synthé semi-modulaire monophonique, joué par les pads ou un clavier.
// Le moteur (moteur.h et la suite) est celui de l'app Android ; mpc/construire.sh le copie ici.
// Un câble est un paramètre : chaque entrée choisit sa source dans une liste.
#define A26_SUR 2  // MPC 32 bits : deux fois la fréquence de sortie au lieu de quatre
#include <atomic>
#include <memory>
#include <string>
#include <vector>

#include "../../../framework/mpc_plugin.h"
#include "moteur.h"

namespace a26 {
struct PresetUsine { const char* nom; std::vector<std::pair<int, float>> v; std::vector<std::pair<int, int>> c; };
#include "presets.inc"
}  // namespace a26

namespace {
#include "noms.inc"
constexpr int NB_SOURCES = (int)(sizeof infoSource / sizeof infoSource[0]);

/** Demi-ton le plus proche, comme dans l'app : FINE désaccorde. */
float demiTon(float x) { return std::min(1.f, std::max(0.f, (std::round(3.48682f + 120.f * x) - 3.48682f) / 120.f)); }

std::string sansAccents(const char* t) {
    std::string s;
    for (const unsigned char* c = (const unsigned char*)t; *c; ++c) {
        if (*c < 0x80) s += (char)*c;
        else if (*c == 0xC3 && c[1]) { ++c; s += *c >= 0xA8 && *c <= 0xAB ? 'e' : *c >= 0xA0 && *c <= 0xA5 ? 'a' : *c == 0xA7 ? 'c' : *c == 0xB4 ? 'o' : '?'; }
    }
    return s;
}

class Synthe2600 : public mpc::Plugin {
public:
    // Réglages dans l'ordre de params.h, puis entrées dans l'ordre de moteur.h, puis DEBRANCHER TOUT.
    // Ne jamais changer l'ordre, les identifiants ni le nombre de sources : les projets enregistrés en dépendent.
    int idx[a26::NB], idxEntree[a26::NB_ENTREES], pDebrancher;

    static mpc::PluginInfo description() {
        mpc::PluginInfo i;
        i.name = "Synthe2600";
        i.vendor = "Ankool29";
        i.uniqueId = MPC_FOURCC('A', 'k', '2', '6');
        i.version = 1000;
        i.isInstrument = true;
        i.numInputs = 0;
        i.numOutputs = 2;
        return i;
    }

    Synthe2600() : mpc::Plugin(description()) {
        using namespace mpc;
        const float* d = a26::defauts();
        for (int i = 0; i < a26::NB; ++i) {
            const auto& r = infoReglage[i];
            if (r.absent) idx[i] = -1;
            else if (r.genre == G_LEVIER) idx[i] = addParam(choiceParam(r.id, r.nom, {r.haut, r.bas}, d[i] > .5f ? 0 : 1));
            else idx[i] = addParam(floatParam(r.id, r.nom, 0.f, 1.f, d[i]));
        }
        for (int e = 0; e < a26::NB_ENTREES; ++e) {
            std::vector<std::string> choix{infoEntree[e].usine};
            for (const auto& s : infoSource) choix.push_back(s.nom);
            idxEntree[e] = addParam(choiceParam(infoEntree[e].id, infoEntree[e].nom, std::move(choix), 0));
        }
        pDebrancher = addParam(boolParam("debrancher", "DEBRANCHER TOUT", false));

        for (const a26::PresetUsine& u : a26::presetsUsine) {
            std::vector<float> v((size_t)numParams(), 0.f);
            for (int i = 0; i < a26::NB; ++i) if (idx[i] >= 0) v[(size_t)idx[i]] = versPlugin(i, d[i]);
            for (const auto& x : u.v) if (idx[x.first] >= 0) v[(size_t)idx[x.first]] = versPlugin(x.first, x.second);
            for (const auto& c : u.c)
                for (int s = 0; s < NB_SOURCES; ++s) if (infoSource[s].sortie == c.second) v[(size_t)idxEntree[c.first]] = (float)(s + 1);
            addProgram(sansAccents(u.nom).c_str(), v);
        }
    }

    void reset() override { moteur->clavier.maintenir(false); moteur->clavier.tout(); moteur->molette(0.f); aEnvoyer.store(true); }
    void parameterChanged(int, float) override { aEnvoyer.store(true, std::memory_order_release); }

    bool formatValue(int i, float x, std::string& s) override {
        int r = 0;
        while (r < a26::NB && idx[r] != i) ++r;
        if (r == a26::NB) return false;
        char t[32] = {};
        auto duree = [&](float v) { v < 1.f ? std::snprintf(t, sizeof t, "%.0f ms", (double)(v * 1000.f)) : std::snprintf(t, sizeof t, "%.1f s", (double)v); };
        auto hertz = [&](float f) { f < 10.f ? std::snprintf(t, sizeof t, "%.2f Hz", (double)f) : f < 1000.f ? std::snprintf(t, sizeof t, "%.0f Hz", (double)f) : std::snprintf(t, sizeof t, "%.2f kHz", (double)(f / 1000.f)); };
        switch (infoReglage[r].genre) {
            case G_FREQ:
                if (enLf(r)) hertz(.03f * std::pow(1000.f, x));
                else {
                    static const char* notes[12] = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
                    const int n = (int)std::lround(3.48682f + 120.f * x);
                    std::snprintf(t, sizeof t, "%s%d", notes[n % 12], n / 12 - 1);
                }
                break;
            case G_FREQ_FILTRE: hertz(10.f * std::pow(2.f, 10.f * x)); break;
            case G_FINE: std::snprintf(t, sizeof t, "%+d ct", (int)std::lround((x - .5f) * 600.f)); break;
            case G_LARGEUR: std::snprintf(t, sizeof t, "%.0f %%", (double)(10.f + 80.f * x)); break;
            case G_ATTAQUE: duree(.002f * std::pow(1500.f, x)); break;
            case G_DUREE: duree(.005f * std::pow(2000.f, x)); break;
            case G_LAG: duree(.001f * std::pow(2000.f, x)); break;
            case G_CADENCE: hertz(.2f * std::pow(120.f, x)); break;
            case G_GLISSE: if (x < .01f) std::snprintf(t, sizeof t, "off"); else duree(.01f * std::pow(150.f, x)); break;
            case G_OCTAVES: std::snprintf(t, sizeof t, "%.1f oct", (double)(10.f * x * x * x * x)); break;
            case G_PAN: { const int p = (int)std::lround((x - .5f) * 200.f); p ? std::snprintf(t, sizeof t, "%s %d", p < 0 ? "L" : "R", std::abs(p)) : std::snprintf(t, sizeof t, "centre"); break; }
            case G_POURCENT: std::snprintf(t, sizeof t, "%.0f %%", (double)(x * 100.f)); break;
            default: return false;
        }
        s = t;
        return true;
    }

    void process(mpc::ProcessContext& c) override {
        if (aEnvoyer.exchange(false, std::memory_order_acquire)) envoyer();
        const float fs = (float)c.sampleRate;
        float* g = c.outputs[0];
        float* d = c.numOutputs > 1 ? c.outputs[1] : nullptr;
        int fait = 0;
        for (int k = 0; k <= c.numMidiEvents; ++k) {
            const int ici = k < c.numMidiEvents ? std::min(std::max(c.midi[k].sampleOffset, fait), c.numFrames) : c.numFrames;
            while (fait < ici) {
                float muet[64];
                const int n = std::min(ici - fait, 64);
                moteur->rendreSepare(g + fait, d ? d + fait : muet, n, fs);
                fait += n;
            }
            if (k < c.numMidiEvents) evenement(c.midi[k]);
        }
    }

private:
    static float versPlugin(int r, float x) { return infoReglage[r].genre == G_LEVIER ? (x > .5f ? 0.f : 1.f) : x; }
    bool enLf(int freq) { const int l = freq == a26::V1_FREQ ? a26::V1_LF : freq == a26::V2_FREQ ? a26::V2_LF : a26::V3_LF; return get(idx[l]) < .5f; }

    void envoyer() {
        if (getBool(pDebrancher)) {
            for (int p : idxEntree) if (get(p) != 0.f) changer(p, 0.f);
            changer(pDebrancher, 0.f);
        }
        for (int i = 0; i < a26::NB; ++i) {
            if (idx[i] < 0) continue;
            float x = get(idx[i]);
            if (infoReglage[i].genre == G_LEVIER) x = x < .5f ? 1.f : 0.f;
            else if (infoReglage[i].genre == G_FREQ && !enLf(i)) x = demiTon(x);
            moteur->param(i, x);
        }
        for (int e = 0; e < a26::NB_ENTREES; ++e) {
            const int s = (int)std::lround(get(idxEntree[e]));
            moteur->cable(e, s <= 0 ? -1 : infoSource[std::min(s, NB_SOURCES) - 1].sortie);
        }
    }
    void changer(int i, float x) {
        set(i, x);
        notifyHostParameterChanged(i);
    }

    void evenement(const mpc::MidiEvent& e) {
        a26::Clavier& k = moteur->clavier;
        if (e.isNoteOn()) k.enfoncer(e.note());
        else if (e.isNoteOff()) k.lacher(e.note());
        else if (e.isPitchBend()) moteur->molette((float)e.pitchBend() / 8192.f * 2.f);
        else if (e.isAllNotesOff()) { k.maintenir(false); k.tout(); }
        else if (e.isController() && e.data[1] == 64) k.maintenir(e.data[2] >= 64);
    }

    std::unique_ptr<a26::Moteur> moteur{new a26::Moteur};
    std::atomic<bool> aEnvoyer{true};
};
}  // namespace

MPC_PLUGIN_ENTRY(Synthe2600)
