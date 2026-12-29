// Clavier monophonique, commun à l'app et au plugin MPC : la dernière touche enfoncée gagne.
// Un seul fil l'utilise ; il publie un état que le fil audio relit (aucune file, donc aucun relâchement perdu).
#pragma once
#include <atomic>
#include <cstdint>

namespace a26 {
class Clavier {
public:
    void enfoncer(int note) {
        if (maintenu && !physique) n = 0;  // HOLD : une nouvelle touche remplace la note gardée
        retirer(note);
        if (n == 16) retirer(pile[0]);
        pile[n++] = (uint8_t)note;
        ++physique;
        ++coups;
        publier();
    }
    void lacher(int note) {
        if (physique > 0) --physique;
        if (maintenu && !physique) return;
        retirer(note);
        publier();
    }
    void maintenir(bool oui) {
        maintenu = oui;
        if (!oui && !physique) n = 0;
        publier();
    }
    void tout() {
        n = physique = 0;
        publier();
    }
    /** Note sur 8 bits, porte sur 1 bit, puis nombre de frappes. */
    uint32_t etat() const { return publie.load(std::memory_order_acquire); }

private:
    void retirer(int note) {
        int k = 0;
        for (int i = 0; i < n; ++i)
            if (pile[i] != note) pile[k++] = pile[i];
        n = k;
    }
    void publier() {
        if (n) derniere = pile[n - 1];
        publie.store((uint32_t)derniere | (n ? 256u : 0u) | (coups << 9), std::memory_order_release);
    }
    uint8_t pile[16] = {};
    int n = 0, physique = 0, derniere = 60;
    uint32_t coups = 0;
    bool maintenu = false;
    std::atomic<uint32_t> publie{60};
};
}  // namespace a26
