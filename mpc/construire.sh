#!/bin/sh
# Construit le plugin avec le SDK officiel d'Akai (MIT) et écrit 2600-mpc.zip à la racine.
# SDK : dossier donné par $SDK, sinon téléchargé dans mpc/.sdk à une version fixe.
set -e
cd "$(dirname "$0")/.."
REV=0e1866d2bb7d7527b4a1bde532aa754516bd0544
SDK=${SDK:-mpc/.sdk}
case "$SDK" in /*) ;; *) SDK="$PWD/$SDK" ;; esac
[ -d "$SDK" ] || { git clone -q https://github.com/inmusic-software/mpc-plugin-builder-sdk "$SDK"; git -C "$SDK" checkout -q $REV; }
P="$SDK/plugins/Synthe2600"
FACADE="$PWD/mpc/facade.py"
rm -rf "$P"; mkdir -p "$P"
cp -r mpc/plugin.json mpc/README.md mpc/src "$P/"
cp app/src/main/cpp/moteur.h app/src/main/cpp/clavier.h app/src/main/cpp/params.h app/src/main/cpp/ressort.h "$P/src/"
python3 tests-moteur/presets.py "$P/src/presets.inc"
python3 mpc/preparer.py "$P"
cd "$SDK"
[ -f plugins/Synthe2600/browser_images/soundsmode.png ] || python3 tools/make_tile.py plugins/Synthe2600
# Premier passage : paramètres et fenêtres de réglage du SDK. Puis la façade, et la construction complète.
python3 tools/build.py plugins/Synthe2600 --target native >/dev/null
[ -d "$(ls -d plugins/Synthe2600/build/*/Plugin\ Skins 2>/dev/null | head -1)" ] || python3 tools/build.py plugins/Synthe2600 >/dev/null
python3 "$FACADE" plugins/Synthe2600
rm -rf plugins/Synthe2600/assets  # images du premier passage
rm -f plugins/Synthe2600/build/preview/*
python3 tools/build.py plugins/Synthe2600
python3 tools/preview_ui.py plugins/Synthe2600
.sdk-tools/host_sim plugins/Synthe2600/build/native/synthe2600.so test --wav plugins/Synthe2600/build/test.wav
cd - >/dev/null
python3 - "$P/build" <<'PY'
import os, sys, zipfile
d = sys.argv[1]
nom = "Ankool29 - VST - Synthe2600"
with zipfile.ZipFile("2600-mpc.zip", "w", zipfile.ZIP_DEFLATED) as z:
    for r, _, fichiers in os.walk(os.path.join(d, nom)):
        for f in fichiers:
            c = os.path.join(r, f)
            z.write(c, os.path.join("VST2 Plugins", nom, os.path.relpath(c, os.path.join(d, nom))))
PY
