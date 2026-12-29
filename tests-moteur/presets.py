#!/usr/bin/env python3
"""Traduit les presets d'usine de Presets.kt en C++, pour les tests du moteur (et plus tard le plugin MPC)."""
import re, sys
kt = open("app/src/main/java/com/ankool29/synthe2600/Presets.kt", encoding="utf8").read()
lignes = []
for nom, texte in re.findall(r'usine\("([^"]+)", "([^"]*)"\)', kt):
    mots = texte.split()
    v = ["{%s, %sf}" % (m.split("=")[0], float(m.split("=")[1])) for m in mots if "=" in m]
    c = ["{E_%s, S_%s}" % tuple(m.split(":")) for m in mots if ":" in m]
    lignes.append('    {"%s", {%s}, {%s}},' % (nom, ", ".join(v), ", ".join(c)))
assert len(lignes) > 8
open(sys.argv[1], "w", encoding="utf8").write("static const std::vector<PresetUsine> presetsUsine = {\n" + "\n".join(lignes) + "\n};\n")
