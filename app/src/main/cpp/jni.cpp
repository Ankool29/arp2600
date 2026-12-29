// Sortie audio Oboe (faible latence) et pont JNI vers com.ankool29.synthe2600.Moteur
#include <jni.h>
#include <oboe/Oboe.h>

#include <memory>
#include <mutex>

#include "moteur.h"

namespace {
a26::Moteur gMoteur;

class Sortie : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool ouvrir() {
        std::lock_guard<std::mutex> l(verrou);
        voulu = true;
        return ouvrirFlux();
    }

    int frequence() {
        std::lock_guard<std::mutex> l(verrou);
        return flux ? flux->getSampleRate() : 0;
    }

    void fermer() {
        std::lock_guard<std::mutex> l(verrou);
        voulu = false;
        fermerFlux();
    }

    /** Allume ou éteint le micro : tout est rouvert, pour que le fil audio ne lise jamais un flux en cours de fermeture. */
    bool micro(bool oui) {
        std::lock_guard<std::mutex> l(verrou);
        microVoulu = oui;
        fermerFlux();
        if (voulu) ouvrirFlux();
        return !oui || !voulu || entree;
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* s, void* d, int32_t n) override {
        auto* sortie = static_cast<float*>(d);
        const float fs = (float)s->getSampleRate();
        if (!entree) gMoteur.rendre(sortie, n, fs);
        else {
            // Le micro a pris de l'avance : on saute le surplus, sinon le retard s'accumule
            const auto dispo = entree->getAvailableFrames();
            int trop = dispo ? dispo.value() - n - 2 * entree->getFramesPerBurst() : 0;
            while (trop > 0) {
                const auto lu = entree->read(mic, std::min(trop, TAMPON), 0);
                if (!lu || lu.value() <= 0) break;
                trop -= lu.value();
            }
            for (int fait = 0; fait < n;) {
                const int k = std::min(n - fait, TAMPON);
                const auto lu = entree->read(mic, k, 0);
                for (int i = lu ? std::max(0, lu.value()) : 0; i < k; ++i) mic[i] = 0.f;
                gMoteur.rendre(sortie + 2 * fait, k, fs, mic);
                fait += k;
            }
        }
        if (reglage) reglage->tune();
        return oboe::DataCallbackResult::Continue;
    }

    // Casque branché ou débranché : on rouvre sur la nouvelle sortie, sauf si l'app est quittée.
    void onErrorAfterClose(oboe::AudioStream*, oboe::Result) override {
        std::lock_guard<std::mutex> l(verrou);
        reglage.reset();
        flux.reset();
        fermerFlux();
        if (voulu) ouvrirFlux();
    }

private:
    void fermerFlux() {
        if (flux) {
            flux->stop();
            flux->close();
            reglage.reset();
            flux.reset();
        }
        if (entree) {
            entree->stop();
            entree->close();
            entree.reset();
        }
    }

    void ouvrirMicro(int frequence) {
        oboe::AudioStreamBuilder b;
        b.setDirection(oboe::Direction::Input)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setSharingMode(oboe::SharingMode::Exclusive)
            ->setInputPreset(oboe::InputPreset::VoicePerformance)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelCount(oboe::ChannelCount::Mono)
            ->setSampleRate(frequence)
            ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
            ->setFormatConversionAllowed(true)
            ->setChannelConversionAllowed(true);
        std::shared_ptr<oboe::AudioStream> e;
        if (b.openStream(e) != oboe::Result::OK) return;
        if (e->requestStart() != oboe::Result::OK) {
            e->close();
            return;
        }
        entree = e;
    }

    bool ouvrirFlux() {
        if (flux) return true;
        oboe::AudioStreamBuilder b;
        b.setDirection(oboe::Direction::Output)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setSharingMode(oboe::SharingMode::Exclusive)
            ->setUsage(oboe::Usage::Media)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelCount(oboe::ChannelCount::Stereo)
            ->setFormatConversionAllowed(true)
            ->setChannelConversionAllowed(true)
            ->setDataCallback(this)
            ->setErrorCallback(this);
        std::shared_ptr<oboe::AudioStream> s;
        if (b.openStream(s) != oboe::Result::OK) return false;
        s->setBufferSizeInFrames(2 * s->getFramesPerBurst());
        reglage = std::make_unique<oboe::LatencyTuner>(*s);
        if (microVoulu) ouvrirMicro(s->getSampleRate());
        if (s->requestStart() != oboe::Result::OK) {
            s->close();
            reglage.reset();
            return false;
        }
        flux = s;
        return true;
    }

    std::mutex verrou;
    static constexpr int TAMPON = 512;
    float mic[TAMPON];
    bool voulu = false, microVoulu = false;
    std::shared_ptr<oboe::AudioStream> flux, entree;
    std::unique_ptr<oboe::LatencyTuner> reglage;
};

Sortie gSortie;
}  // namespace

#define JNI(type, nom) JNIEXPORT type JNICALL Java_com_ankool29_synthe2600_Moteur_##nom
extern "C" {
JNI(jboolean, demarrer)(JNIEnv*, jobject) { return gSortie.ouvrir(); }
JNI(void, arreter)(JNIEnv*, jobject) { gSortie.fermer(); }
JNI(jboolean, micro)(JNIEnv*, jobject, jboolean oui) { return gSortie.micro(oui); }
JNI(void, param)(JNIEnv*, jobject, jint i, jfloat x) { gMoteur.param(i, x); }
JNI(void, cable)(JNIEnv*, jobject, jint entree, jint sortie) { gMoteur.cable(entree, sortie); }
// Écran et clavier MIDI jouent depuis deux fils : un verrou entre eux, jamais avec le fil audio.
std::mutex gClavier;
JNI(void, note)(JNIEnv*, jobject, jint n, jboolean enfoncee) { std::lock_guard<std::mutex> l(gClavier); enfoncee ? gMoteur.clavier.enfoncer(n) : gMoteur.clavier.lacher(n); }
JNI(void, maintenir)(JNIEnv*, jobject, jboolean oui) { std::lock_guard<std::mutex> l(gClavier); gMoteur.clavier.maintenir(oui); }
JNI(void, toutLacher)(JNIEnv*, jobject) { std::lock_guard<std::mutex> l(gClavier); gMoteur.clavier.tout(); }
JNI(void, molette)(JNIEnv*, jobject, jfloat demiTons) { gMoteur.molette(demiTons); }
JNI(jint, frequence)(JNIEnv*, jobject) { return gSortie.frequence(); }
JNI(void, enregistrer)(JNIEnv*, jobject, jboolean oui) { gMoteur.enregistrer(oui); }
JNI(jboolean, aDeborde)(JNIEnv*, jobject) { return gMoteur.aDeborde(); }
JNI(jint, lireEnregistrement)(JNIEnv* env, jobject, jfloatArray t) {
    float b[4096];
    const int n = gMoteur.lireEnregistrement(b, std::min<int>(4096, env->GetArrayLength(t)));
    env->SetFloatArrayRegion(t, 0, n, b);
    return n;
}
}
