// Réverbe à ressort : deux ressorts de longueurs différentes, d'après le modèle de Välimäki, Parker et Abel (2010).
// Dans chacun, une longue chaîne de passe-tout « étirés » retarde les aigus plus que les graves : c'est le « piou » du ressort.
// Les deux ressorts sont calculés ensemble, par vecteurs de deux.
#pragma once
#include <algorithm>
#include <cmath>
#include <cstring>

namespace a26 {
class Ressorts {
public:
    void preparer(float fs) {
        n[0] = std::min(TAILLE, (int)(.0331f * fs));
        n[1] = std::min(TAILLE, (int)(.0412f * fs));
        k = std::min(ETIRE, (int)(fs / (2.f * 4600.f) + .5f));  // les ressorts d'époque ne transmettent presque rien au-dessus de 4 à 5 kHz
        amorti = 1.f - std::exp(-6.2832f * 3600.f / fs);
        vider();
    }
    void vider() {
        std::memset(z, 0, sizeof z);
        std::memset(ligne, 0, sizeof ligne);
        i = j[0] = j[1] = 0;
        bas = V{0.f, 0.f};
    }
    float pas(float entree) {
        const V sortie = {ligne[0][j[0]], ligne[1][j[1]]};
        bas += (sortie - bas) * V{amorti, amorti};
        V x = V{entree, entree} - V{.90f, .88f} * bas;  // l'onde revient retournée à chaque bout
        const V a = {.62f, .62f};
        V* ici = z[i];
        for (int m = 0; m < CHAINE; ++m) {
            const V r = ici[m], w = x - a * r;
            ici[m] = w;
            x = a * w + r;
        }
        if (++i >= k) i = 0;
        for (int c = 0; c < 2; ++c) {
            ligne[c][j[c]] = x[c] + 1e-9f;
            if (++j[c] >= n[c]) j[c] = 0;
        }
        return sortie[0] + sortie[1];
    }

private:
    typedef float V __attribute__((vector_size(8)));
    static constexpr int CHAINE = 60, ETIRE = 12, TAILLE = 8192;
    V z[ETIRE][CHAINE] = {};
    float ligne[2][TAILLE] = {};
    int n[2] = {1, 1}, k = 1, i = 0, j[2] = {0, 0};
    V bas = {0.f, 0.f};
    float amorti = 1.f;
};
}  // namespace a26
