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

    void fermer() {
        std::lock_guard<std::mutex> l(verrou);
        voulu = false;
        if (flux) {
            flux->stop();
            flux->close();
            reglage.reset();
            flux.reset();
        }
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* s, void* d, int32_t n) override {
        gMoteur.rendre(static_cast<float*>(d), n, (float)s->getSampleRate());
        if (reglage) reglage->tune();
        return oboe::DataCallbackResult::Continue;
    }

    // Casque branché ou débranché : on rouvre sur la nouvelle sortie, sauf si l'app est quittée.
    void onErrorAfterClose(oboe::AudioStream*, oboe::Result) override {
        std::lock_guard<std::mutex> l(verrou);
        reglage.reset();
        flux.reset();
        if (voulu) ouvrirFlux();
    }

private:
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
        if (s->requestStart() != oboe::Result::OK) {
            s->close();
            reglage.reset();
            return false;
        }
        flux = s;
        return true;
    }

    std::mutex verrou;
    bool voulu = false;
    std::shared_ptr<oboe::AudioStream> flux;
    std::unique_ptr<oboe::LatencyTuner> reglage;
};

Sortie gSortie;
}  // namespace

#define JNI(type, nom) JNIEXPORT type JNICALL Java_com_ankool29_synthe2600_Moteur_##nom
extern "C" {
JNI(jboolean, demarrer)(JNIEnv*, jobject) { return gSortie.ouvrir(); }
JNI(void, arreter)(JNIEnv*, jobject) { gSortie.fermer(); }
JNI(void, param)(JNIEnv*, jobject, jint i, jfloat x) { gMoteur.param(i, x); }
JNI(void, cable)(JNIEnv*, jobject, jint entree, jint sortie) { gMoteur.cable(entree, sortie); }
JNI(void, note)(JNIEnv*, jobject, jint n, jboolean enfoncee) { enfoncee ? gMoteur.clavier.enfoncer(n) : gMoteur.clavier.lacher(n); }
JNI(void, maintenir)(JNIEnv*, jobject, jboolean oui) { gMoteur.clavier.maintenir(oui); }
JNI(void, toutLacher)(JNIEnv*, jobject) { gMoteur.clavier.tout(); }
}
