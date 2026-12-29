#!/usr/bin/env python3
"""Fabrique ce que le plugin partage avec l'app : noms des réglages et des prises (lus dans le code Kotlin) et écrans provisoires.

noms.inc : tables C++. build/../noms.json : mêmes noms, pour facade.py.
"""
import json, os, re, sys, unicodedata

ICI = os.path.dirname(os.path.abspath(__file__))
KT = os.path.join(ICI, "../app/src/main/java/com/ankool29/synthe2600/modele/")
HORS = ("MICRO", "PRE_G")  # pas d'entrée audio pour un instrument sur la MPC


def ascii_(t):
    t = t.replace("−", "-").replace("→", ">").replace("-\\n", "").replace("\\n", " ")
    return unicodedata.normalize("NFD", t).encode("ascii", "ignore").decode()


regl = open(KT + "Reglages.kt", encoding="utf8").read()
cab = open(KT + "Cables.kt", encoding="utf8").read()
debut = regl.index("enum class Reglage(")
reglages = [dict(id=m[0], depart=float(m[1]), nom=m[2], genre=m[3] or "POURCENT", haut=m[4], bas=m[5]) for m in
            re.findall(r'\b([A-Z][A-Z0-9_]*)\(([\d.]+)f, "([^"]*)"(?:, Genre\.(\w+))?(?:, "([^"]*)", "([^"]*)")?\)', regl[debut:regl.index("fun texte")])]
modules = {m[0]: dict(court=m[1], reglages=re.findall(r"Reglage\.(\w+)", m[2])) for m in
           re.findall(r'\b([A-Z][A-Z0-9]*)\("[^"]*", "([^"]*)", 0x\w+, (listOf\([^)]*\)|emptyList\(\))', regl[regl.index("enum class Module"):])}
place = {r: m["court"] for m in modules.values() for r in m["reglages"]}
i = cab.index("enum class Entree(")
sorties = [dict(id=m[0], court=m[2]) for m in re.findall(r'\b([A-Z][A-Z0-9_]*)\(Module\.\w+, "([^"]*)", "([^"]*)"', cab[:i])]
entrees = [dict(id=m[0], module=m[1], usine=m[2], sous=m[3], nom=m[4]) for m in
           re.findall(r'\b([A-Z][A-Z0-9_]*)\(Module\.(\w+), Sortie\.(\w+), (?:Reglage\.(\w+)|null)(?:, "([^"]*)")?\)', cab[i:])]
h = open(os.path.join(ICI, "../app/src/main/cpp/params.h"), encoding="utf8").read()
assert [r["id"] for r in reglages] == re.findall(r"P\((\w+), [\d.]+f\)", h) and set(place) == {r["id"] for r in reglages}
moteur = open(os.path.join(ICI, "../app/src/main/cpp/moteur.h"), encoding="utf8").read()
assert [s["id"] for s in sorties] == re.findall(r"\bS_(\w+)", moteur[moteur.index("enum Sortie {"):moteur.index("NB_SORTIES };")])
assert [e["id"] for e in entrees] == re.findall(r"\bE_(\w+)", moteur[moteur.index("enum Entree {"):moteur.index("NB_ENTREES\n")])

parId, court = {r["id"]: r for r in reglages}, {s["id"]: ascii_(s["court"]) for s in sorties}
for r in reglages:
    r["param"] = ascii_(place[r["id"]].rstrip(".") + " " + r["nom"])
    if r["id"] == "VOLUME":
        r["param"] = "VOLUME"
    if r["id"] == "ENV_L":  # sans micro, ce module n'est plus qu'un suiveur
        r["param"], r["nom"] = "FOLLOWER LEVEL", "LEVEL"
for e in entrees:
    e["titre"] = ascii_(modules[e["module"]]["court"].rstrip(".") + " : " + (e["nom"] or parId[e["sous"]]["nom"]))
    if e["id"] == "ENVF":
        e["titre"] = "FOLLOWER : IN"
    e["param"] = "IN " + e["titre"]
    e["usine"] = "rien" if e["usine"] in ("RIEN", "PREAMP") else court[e["usine"]]
sources = [s for s in sorties if s["id"] != "PREAMP"]
tous = [r["param"] for r in reglages if r["id"] not in HORS] + [e["param"] for e in entrees] + ["DEBRANCHER TOUT"]
assert len(set(tous)) == len(tous), [t for t in tous if tous.count(t) > 1]

d = sys.argv[1]
c = lambda t: json.dumps(t)
with open(os.path.join(d, "src/noms.inc"), "w", encoding="utf8") as f:
    f.write("// Fabriqué par preparer.py depuis le code de l'app\n")
    f.write("enum Genre { %s };\n" % ", ".join("G_" + g for g in sorted({r["genre"] for r in reglages})))
    f.write("static const struct { const char *nom, *id; Genre genre; const char *haut, *bas; bool absent; } infoReglage[a26::NB] = {\n%s};\n" % "".join(
        "    {%s, %s, G_%s, %s, %s, %s},\n" % (c(r["param"]), c(r["id"].lower()), r["genre"], c(ascii_(r["haut"])), c(ascii_(r["bas"])), "true" if r["id"] in HORS else "false") for r in reglages))
    f.write("static const struct { const char *nom, *id, *usine; } infoEntree[a26::NB_ENTREES] = {\n%s};\n" % "".join(
        "    {%s, %s, %s},\n" % (c(e["param"]), c("in_" + e["id"].lower()), c("(" + e["usine"] + ")")) for e in entrees))
    f.write("static const struct { int sortie; const char* nom; } infoSource[] = {\n%s};\n" % "".join("    {a26::S_%s, %s},\n" % (s["id"], c(court[s["id"]])) for s in sources))
json.dump(dict(reglages={r["id"]: r for r in reglages if r["id"] not in HORS}, entrees={e["id"]: e for e in entrees}), open(os.path.join(d, "noms.json"), "w"))
# Écrans provisoires : ils font fabriquer au SDK les fenêtres de réglage et les listes de choix
cmd = [dict(param=t, widget="knob", **(dict(overlay="menu") if t.startswith("IN ") else {})) if t.startswith("IN ") or r is None or r["genre"] != "LEVIER" else dict(param=t, widget="switch")
       for t, r in [(r["param"], r) for r in reglages if r["id"] not in HORS] + [(e["param"], None) for e in entrees]] + [dict(param="DEBRANCHER TOUT", widget="switch")]
json.dump(dict(pages=[dict(name="P%d" % (k // 16 + 1), controls=cmd[k:k + 16]) for k in range(0, len(cmd), 16)]), open(os.path.join(d, "ui.json"), "w"), indent=1)
