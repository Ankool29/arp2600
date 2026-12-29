// Réverbe à ressort : deux ressorts de longueurs différentes, d'après le modèle de Välimäki, Parker et Abel (2010).
// Dans chacun, une longue chaîne de passe-tout « étirés » retarde les aigus plus que les graves : c'est le « piou » du ressort.
#pragma once
#include <cmath>
#include <cstring>

namespace a26 {
class Ressort {
public:
    void preparer(float fs, float retard, float gain) {
        n = (int)(retard * fs);
        if (n > TAILLE) n = TAILLE;
        g = gain;
        k = (int)(fs / (2.f * 4600.f) + .5f);  // les ressorts d'époque ne transmettent presque rien au-dessus de 4 à 5 kHz
        if (k > ETIRE) k = ETIRE;
        amorti = 1.f - std::exp(-6.2832f * 3600.f / fs);
        std::memset(z, 0, sizeof z);
        std::memset(ligne, 0, sizeof ligne);
        i = j = 0;
        bas = 0.f;
    }
    float pas(float x) {
        bas += (ligne[j] - bas) * amorti;
        const float sortie = ligne[j];
        x -= g * bas;  // l'onde revient retournée à chaque bout
        for (int m = 0; m < CHAINE; ++m) {
            const float r = z[m][i], w = x - A * r;
            z[m][i] = w;
            x = A * w + r;
        }
        if (++i >= k) i = 0;
        ligne[j] = x + 1e-9f;
        if (++j >= n) j = 0;
        return sortie;
    }

private:
    static constexpr int CHAINE = 60, ETIRE = 12, TAILLE = 8192;
    static constexpr float A = .62f;
    float z[CHAINE][ETIRE] = {}, ligne[TAILLE] = {};
    int n = 1, k = 1, i = 0, j = 0;
    float g = 0.f, bas = 0.f, amorti = 1.f;
};
}  // namespace a26
