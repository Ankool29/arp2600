#!/bin/sh
# Compile et lance les tests du moteur sur une machine ordinaire (sans Android).
set -e
mkdir -p /tmp/genere
python3 tests-moteur/presets.py /tmp/genere/presets.inc
g++ -std=c++17 -O2 -Wall -I app/src/main/cpp -I /tmp/genere -o /tmp/test_moteur tests-moteur/test_moteur.cpp
/tmp/test_moteur
