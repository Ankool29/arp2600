# 2600

Synthé semi-modulaire Android inspiré de l'ARP 2600, pour l'usage personnel de l'utilisateur.
Il n'a que son téléphone (Samsung Galaxy S25 Ultra) : tout est construit par GitHub Actions.

## Technique
- Moteur C++ sans dépendance : `app/src/main/cpp/moteur.h` (son), `clavier.h` (note jouée), `params.h` (réglages 0..1, ordre et départs), `ressort.h` (réverbe). `jni.cpp` : sortie et micro Oboe.
  Micro : `Reglage.MICRO`, jamais mémorisé ; `MainActivity` demande l'autorisation. Allumer ou éteindre rouvre les deux flux.
  Tout en volts, échantillon par échantillon, suréchantillonné 4 fois. Les conversions des réglages sont dans le moteur, pour que l'app et le plugin MPC les partagent.
- Câblage : chaque entrée (`Entree`) lit une sortie (`Sortie`) ; `cable(entree, sortie)`, liaisons d'usine dans `usine()`. Mêmes prises, même ordre dans `modele/Cables.kt` (vérifié par test).
- Interface Kotlin + Compose, en paysage : `ui/Instrument.kt`, `ui/Panneaux.kt`, `ui/Clavier.kt`, `ui/Cables.kt` (vue d'ensemble des prises, dessin des câbles). `modele/Reglages.kt` : même ordre et mêmes départs que `params.h` (vérifié par test).
- Sons : `modele/Son.kt` (réglages + câbles en texte), `Presets.kt` (usine et utilisateur, `presets.txt`), `Enregistreur.kt` + `modele/Wav.kt` (WAV stéréo 24 bits dans Musique/2600), `ui/Fenetres.kt`.
- MIDI : `modele/Midi.kt` (décodage), `ClaviersMidi.kt` (appareils USB, connexion automatique).
- `tests-moteur/presets.py` traduit les presets d'usine en C++ pour vérifier leur niveau ; à réutiliser pour le plugin MPC.
- Plugin MPC dans `mpc/` (SDK officiel d'Akai, `mpc/construire.sh`, sortie `2600-mpc.zip`) :
  https://github.com/Ankool29/arp2600/releases/download/latest/2600-mpc.zip
  Il partage le moteur, les noms (`preparer.py` lit le Kotlin) et les presets. Un câble est un paramètre à choix.
  **Depuis sa publication : ne jamais changer son `uid`, ni l'ordre, les identifiants ou le nombre des réglages, entrées et sorties.** Un ajout à la fin décale déjà les paramètres suivants du plugin : prévoir alors une place après DEBRANCHER TOUT.
  Le moteur y tourne à 2 fois la fréquence (`A26_SUR=2`), environ le double de la charge de Lyra9.
- Tests : `tests-moteur/lancer.sh` (g++), `ReglagesTest`, `CaptureTest` (écrans dans l'artefact « rapports-tests »).
- APK : https://github.com/Ankool29/arp2600/releases/download/latest/2600.apk
- Ne jamais changer `app/debug.keystore`. Réglages, sorties et entrées : ajouter seulement à la fin.

## Règles
- Textes et commentaires en français ; noms des commandes comme sur l'instrument.
- Dessins originaux, sans logo ni nom de marque.
- Dire à l'utilisateur que rien n'est testé sur un vrai téléphone par Claude.
- Étapes et faits techniques : `PLAN.md`. Base commune avec le dépôt Lyra9 (sortie audio, construction, plugin MPC).
