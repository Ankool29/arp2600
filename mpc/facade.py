#!/usr/bin/env python3
"""Écrans du plugin MPC : cinq pages de curseurs et trois pages de câbles, aux couleurs de l'app Android.
Outils de dessin et briques repris de Lyra9, dont les écrans ont été essayés sur une MPC One+.

Usage : facade.py <projet dans le SDK>, après une première construction. On y reprend les fenêtres de réglage
en grand (double tape) fabriquées par le SDK ; tout le reste est dessiné ici et écrit dans skins/.
"""
import glob, json, math, os, shutil, sys
from PIL import Image, ImageDraw, ImageFont

W, H, S = 1280, 628, 3  # écran, et suréchantillonnage des dessins
FOND, PANNEAU, TRAIT = (23, 25, 28), (36, 39, 44), (92, 98, 107)
CLAIR, GRIS, CORAIL, BLEU = (237, 234, 228), (196, 192, 201), (232, 131, 107), (143, 184, 222)
COULEURS = dict(corail=CORAIL, bleu=(127, 168, 240), clair=CLAIR, ambre=(242, 165, 65), cyan=(111, 195, 201), vert=(156, 203, 122), violet=(183, 154, 217))
NOMS = json.load(open(os.path.join(sys.argv[1], "noms.json")))

projet = sys.argv[1]
SDK = os.path.abspath(os.path.join(projet, "../.."))
skins = os.path.join(projet, "skins")
genere = [d for d in glob.glob(os.path.join(projet, "build/* - VST - */Plugin Skins"))][0]
params = json.load(open(os.path.join(projet, "build/params.json")))
params = params["params"] if isinstance(params, dict) else params
INDEX = {p["name"]: i for i, p in enumerate(params)}
shutil.rmtree(skins, ignore_errors=True)
os.makedirs(skins)


def police(taille, gras=False):
    f = [x for x in glob.glob(os.path.join(SDK, "tools/fonts/*.ttf")) if "Titillium" in x]
    choix = [x for x in f if ("SemiBold" if gras else "Regular") in x] or f
    return ImageFont.truetype(choix[0], int(taille * S))


def texte(d, x, y, t, taille, couleur, gras=False, ancre="mm"):
    d.text((x * S, y * S), t, font=police(taille, gras), fill=couleur, anchor=ancre)


def degrade_disque(d, cx, cy, r, haut, bas):
    n = int(r)
    for y in range(-n, n):
        w = math.sqrt(max(0, n * n - y * y))
        q = (y + n) / (2 * n)
        d.line([(cx - w, cy + y), (cx + w, cy + y)], fill=tuple(int(a + (b - a) * q) for a, b in zip(haut, bas)))


# --- Images ---------------------------------------------------------------------------------------------------------
def bande_curseur(nom_couleur, w, t):
    """Curseur vertical, à la taille exacte : la vraie MPC ne met pas les bandes à l'échelle (vu sur une One+), elle les coupe."""
    nom, couleur = "curseur_%s_%d_%d.png" % (nom_couleur, w, t), COULEURS[nom_couleur]
    n = min(101, 9200 // t)  # hauteur de bande vérifiée sur la machine
    if os.path.exists(os.path.join(skins, nom)):
        return nom, n
    bande = Image.new("RGBA", (w, t * n))
    cap = 30
    haut, course = cap / 2 + 3, t - cap - 6
    for i in range(n):
        v = i / (n - 1)
        im = Image.new("RGBA", (w * S, t * S))
        d = ImageDraw.Draw(im)
        c, y = w / 2, haut + course * (1 - v)
        for g in range(11):
            l = 24 if g % 5 == 0 else 16
            d.line([((c - l) * S, (haut + course * g / 10) * S), ((c + l) * S, (haut + course * g / 10) * S)], fill=TRAIT, width=int(1.5 * S))
        d.rounded_rectangle([(c - 4) * S, (haut - 6) * S, (c + 4) * S, (haut + course + 6) * S], 4 * S, fill=(11, 12, 14))
        d.line([(c * S, y * S), (c * S, (haut + course) * S)], fill=couleur, width=4 * S)
        for k in range(cap * S):
            q = k / (cap * S)
            d.line([((c - 24) * S, (y - cap / 2) * S + k), ((c + 24) * S, (y - cap / 2) * S + k)], fill=tuple(int(a + (b - a) * q) for a, b in zip((112, 119, 128), (46, 50, 56))))
        d.line([((c - 24) * S, y * S), ((c + 24) * S, y * S)], fill=couleur if v > 0 else CLAIR, width=int(3 * S))
        bande.paste(im.resize((w, t), Image.LANCZOS), (0, i * t))
    bande.save(os.path.join(skins, nom), optimize=True)
    return nom, n


def bande_levier(nom, positions, couleur, w, h, haut_en_premier, repos):
    """Une image par valeur du paramètre. [positions] est écrit de haut en bas ; [repos] : position sans couleur."""
    n = len(positions)
    bande = Image.new("RGBA", (w, h * n))
    larg = max(police(25, True).getlength(t) for t in positions) / S
    corps, ecart = 36, 8
    x = (w - corps - ecart - larg) / 2 + corps / 2
    for valeur in range(n):
        k = valeur if haut_en_premier else n - 1 - valeur
        im = Image.new("RGBA", (w * S, h * S))
        d = ImageDraw.Draw(im)
        degrade_disque(d, x * S, h / 2 * S, corps / 2 * S, (201, 198, 206), (106, 103, 113))
        r = corps * .3
        d.ellipse([(x - r) * S, (h / 2 - r) * S, (x + r) * S, (h / 2 + r) * S], fill=(23, 22, 26))
        portee = min(h / 2 - 16, 26 * (n - 1) + 14)
        y = h / 2 + (2 * k / (n - 1) - 1) * portee
        d.line([(x * S, h / 2 * S), (x * S, y * S)], fill=(155, 152, 163), width=11 * S)
        degrade_disque(d, x * S, y * S, 12 * S, (255, 255, 255), (166, 163, 173))
        for i, t in enumerate(positions):
            ty = h / 2 + (2 * i / (n - 1) - 1) * portee
            actif = i == k
            texte(d, x + corps / 2 + ecart, ty, t, 25, (CLAIR if i == repos else couleur) if actif else (150, 146, 156), actif, "lm")
        bande.paste(im.resize((w, h), Image.LANCZOS), (0, valeur * h))
    bande.save(os.path.join(skins, nom), optimize=True)


# --- Briques du format d'écran de la MPC (docs/ui-reference.md du SDK) --------------------------------------------------
def rect(*r):
    return " ".join("%g" % v for v in r)


def entree(nom, type_, data, r, poignee=None, focus="No", visible="Always"):
    return {"version": 2, "componentData": {"version": 1, "name": nom, "type": type_, "data": data},
            "handle remapping": {"version": 1, "map": [{"key": "Data", "value": poignee}] if poignee else []},
            "bounds": {"version": 1, "acceptsHWFocus": focus, "showWhenDataModelInvalid": "Hide" if poignee else "Show",
                       "whenVisible": visible, "boundsType": "Absolute", "bounds": rect(*r)}}


def composant(actions, enfants, fond="00000000"):
    c = {"version": 1, "colour": fond, "image": ""}
    return {"version": 2, "actions": [{"version": 1, "onAction": a, "handler": h, "handleName": "Data", "additionalData": x} for a, h, x in actions],
            "backgroundData": {"version": 1, "focussed": c, "unfocussed": dict(c)}, "ignoreMousePresses": False,
            "disableCoarseDataWheel": False, "componentsData": enfants}


def valeur(taille=26.0):
    return {"version": 1, "textStyle": {"version": 1, "font": {"version": 1, "name": "Titillium Web", "style": "SemiBold", "height": taille},
                                        "colour": "ffedeae4", "justification": "horizontallyCentred verticallyCentred", "case": "Original"},
            "type": "Value", "handleName": "Data"}


def cadre_focus(w, h):
    return entree("focus", "Focus", {"version": 1, "backgroundColour": "14ffffff", "outlineColour": "ffedeae4", "backgroundInset": 1.0, "outlineThickness": 1.0},
                  (0, 0, w, h), visible="WhenFocussed")


Q = ("Mouse Down", "Q-Link", "")
definitions, ecrans = {}, []
ETIQ = 58  # hauteur du nom, sur deux lignes, au-dessus d'une commande


def nouvel_ecran(nom, qlinks, touche, sous=0):
    """Ouvre un écran : les commandes posées ensuite y vont. [qlinks] : colonnes de quatre commandes, None = vide."""
    global df, sur_page, zones
    fond = Image.new("RGB", (W * S, H * S))
    df, sur_page, zones = ImageDraw.Draw(fond), [], {}
    for y in range(H * S):
        q = y / (H * S)
        df.line([(0, y), (W * S, y)], fill=tuple(int(a + (b - a) * q) for a, b in zip(PANNEAU, FOND)))
    ecrans.append(dict(touche=touche, sous=sous, nom=nom, qlinks=qlinks, fond=fond, entrees=sur_page, zones=zones))


def poser(param, type_, r):
    sur_page.append(entree(param, type_, {"version": 1, "handleName": "Data"}, r, "Parameter %d" % INDEX[param], focus="Yes"))
    zones[param] = r


def titre_commande(x, y, w, titre):
    lignes = titre.split("\n")
    for k, l in enumerate(lignes):
        texte(df, x + w / 2, y + ETIQ / 2 + (k - (len(lignes) - 1) / 2) * 25, l, 24, CLAIR)


def curseur(param, titre, x, y, w, t, couleur):
    """La valeur reste affichée sous le curseur."""
    h, l = ETIQ + t + 34, 64
    type_ = "cur_%s_%d_%d" % (couleur, w, t)
    if type_ not in definitions:
        image, n = bande_curseur(couleur, l, t)
        definitions[type_] = composant([Q, ("Double Click", "Show Overlay", "knob overlay"), ("Enter Pressed", "Show Overlay", "knob overlay")], [
            cadre_focus(w, h),
            entree("curseur", "Knob", {"version": 3, "knobType": "FilmStrip", "filmStrip": image, "numFrames": n,
                                       "invert": False, "dragOrientation": "Vertical", "handleName": "Data"}, ((w - l) // 2, ETIQ, l, t)),
            entree("valeur", "Label", valeur(), (0, ETIQ + t, w, 34))])
    titre_commande(x, y, w, titre)
    poser(param, type_, (x, y, w, h))


def levier(param, titre, positions, x, y, w, t, couleur, haut_en_premier=True, repos=-1):
    x, y, w = int(x), int(y), int(w)
    n = len(positions)
    cle = "%s_%s_%d_%d" % ("".join(c for c in "".join(positions).lower() if c.isalnum()), couleur, w, t)
    type_, img = "lev_" + cle, "levier_%s.png" % cle
    h = ETIQ + t
    if type_ not in definitions:
        bande_levier(img, positions, COULEURS[couleur], w, t, haut_en_premier, repos)
        dessin = entree("levier", "Image", {"version": 2, "imageType": "FilmStrip", "colour": "0", "image": img, "numFrames": n, "handleName": "Data"}, (0, ETIQ, w, t))
        touches = []
        for i in range(n if n > 2 else 0):  # deux positions : toute la commande bascule, voir l'action ci-dessous
            touches.append(entree("position %d" % i, "Button", {"version": 2, "onImage": "hit_area.png", "offImage": "hit_area.png", "buttonId": i,
                                                                "numButtonsInGroup": n, "handleName": "Data", "gestureBehaviour": "Instant"},
                                  (0, ETIQ + i * t / n, w, t / n)))
        actions = [Q] + ([("Mouse Down", "Toggle Switch", "")] if n == 2 else []) + [("Enter Pressed", "Show Overlay", "knob overlay")]
        definitions[type_] = composant(actions, [cadre_focus(w, h), dessin] + touches)
    titre_commande(x, y, w, titre)
    poser(param, type_, (x, y, w, h))


def section(x, y, w, h, couleur, titre=None):
    df.rounded_rectangle([x * S, y * S, (x + w) * S, (y + h) * S], 10 * S, outline=couleur, width=int(1.6 * S))
    if titre:
        texte(df, x + w / 2, y + 24, titre, 24, CLAIR, True)


# --- Écrans ---------------------------------------------------------------------------------------------------------------
shutil.copy(os.path.join(genere, "hit_area.png"), skins)
R, E = NOMS["reglages"], NOMS["entrees"]
C, HAUT = 157, 158  # largeur d'une commande, hauteur d'un curseur


def rangee(y, blocs):
    """Blocs côte à côte : (titre, couleur, réglages). Rend les noms des paramètres."""
    x, noms = 8, []
    for titre, couleur, ids in blocs:
        w = C * len(ids)
        section(x + 3, y, w - 6, 304, tuple(int(v * .6) for v in COULEURS[couleur]))
        texte(df, x + w / 2, y + 22, titre, 24, COULEURS[couleur], True)
        for k, i in enumerate(ids):
            r, xx = R[i], x + k * C
            nom = r["nom"].replace("-\\n", "").replace("\\n", "\n").replace("−", "-")
            if r["genre"] == "LEVIER":
                levier(r["param"], nom, [r["haut"], r["bas"]], xx, y + 40, C, HAUT + 34, couleur)
            else:
                curseur(r["param"], nom, xx, y + 40, C, HAUT, couleur)
            noms.append(r["param"])
        x += w
    return noms


def page(nom, touche, haut, bas):
    """Deux rangées de huit commandes au plus : quatre colonnes de Q-Links, de gauche à droite puis de haut en bas."""
    nouvel_ecran(nom, [], touche)
    colonnes = []
    for y, blocs in ((4, haut), (318, bas)):
        noms = rangee(y, blocs)
        colonnes += [(noms + [None] * 8)[k:k + 4] for k in (0, 4)]
    ecrans[-1]["qlinks"][:] = [c for c in colonnes if any(c)]


page("VCO 1-2", 0, [("VCO 1", "ambre", ["V1_FREQ", "V1_FINE", "V1_LF", "V1_SH", "V1_ADSR", "V1_FM"])],
     [("VCO 2", "ambre", ["V2_FREQ", "V2_FINE", "V2_LF", "V2_PW", "V2_SH", "V2_ADSR", "V2_FM", "V2_PWM"])])
page("VCO 3", 1, [("VCO 3", "ambre", ["V3_FREQ", "V3_FINE", "V3_LF", "V3_PW", "V3_NOISE", "V3_ADSR", "V3_FM"])],
     [("RING MODULATOR", "violet", ["R_V1", "R_V2", "R_DC"]), ("NOISE", "violet", ["N_COLOR", "N_LEVEL"]), ("SAMPLE & HOLD", "violet", ["SH_LEVEL", "SH_RATE"])])
page("VCF ENV", 2, [("VCF", "cyan", ["F_FREQ", "F_FINE", "F_RES", "F_TYPE"]), ("ADSR", "vert", ["ADSR_A", "ADSR_D", "ADSR_S", "ADSR_R"])],
     [("ENTRÉES DU VCF", "cyan", ["F_RING", "F_V1", "F_V2", "F_V3", "F_NOISE", "F_ADSR", "F_LFO"])])
page("VCA MIX", 3, [("AR", "vert", ["AR_A", "AR_R", "GATE_SH"]), ("VCA", "corail", ["A_INIT", "A_VCF", "A_RING", "A_AR", "A_ADSR"])],
     [("MIXER", "clair", ["M_VCF", "M_VCA", "PAN", "VOLUME", "ANALOG"]), ("REVERB", "clair", ["REV_L", "REV_R"]), ("CLAVIER", "clair", ["PORTA"])])
page("TENSION", 4, [("INVERTER 1", "bleu", ["VP1", "VP2", "VP3", "VP4"]), ("INVERTER 2", "bleu", ["VP5", "VP6"]), ("LAG", "bleu", ["LAG_T"]), ("FOLLOWER", "violet", ["ENV_L"])], [])
for k, t in enumerate(["Ces modules ne s'entendent qu'une fois câblés : écran CABLES.", "Inverters : la somme des entrées, retournée.   Lag : adoucit une tension.",
                       "Follower : suit le volume du son branché sur son entrée (IN)."]):
    texte(df, 640, 400 + 42 * k, t, 26, GRIS)

# Câbles : seize cases par page, quatre colonnes de Q-Links. Glisser fait défiler les sources, deux touches ouvrent le grand bouton.
# Pas de MenuOverlay : sur une vraie One+, sa liste s'ouvrait vide.
# Sous la source, le niveau de l'entrée : à zéro, le câble ne s'entend pas.
TEINTE = dict(VCO1="ambre", VCO2="ambre", VCO3="ambre", VCF="cyan", VCA="corail", RING="violet", SH="violet", AR="vert", MIXER="clair", REVERB="clair", PREAMP="violet")
GRILLES = [["V1_KBD", "V1_SH", "V1_ADSR", "V1_FM", "V2_KBD", "V2_SH", "V2_ADSR", "V2_FM", "V2_PWM", "R_V1", "R_V2", None, "V3_KBD", "V3_NOISE", "V3_ADSR", "V3_FM"],
           ["F_RING", "F_V1", "F_V2", "F_V3", "F_NOISE", "F_KBD", "F_ADSR", "F_LFO", "A_VCF", "A_RING", "A_AR", "A_ADSR", "GATE", "SH", "CLOCK", "LAG"],
           ["M_VCF", "M_VCA", "PAN", "REVERB", "VP1", "VP2", "VP3", "VP4", "VP5", "VP6", "ENVF", None, "SWA", "SWB", "SWC", "DEBRANCHER TOUT"]]
assert sorted(e for g in GRILLES for e in g if e in E) == sorted(E)
lc, hc = 308, 146
DOSE = {e: v["sous"] for e, v in E.items() if not v["nom"]}  # curseur qui dose l'entrée
gros = valeur(32.0)
HS, HN = 92, 48  # hauteurs de la partie source et de la barre de niveau
LN = lc - 16
Image.new("RGBA", (lc, HS * 2)).save(os.path.join(skins, "glisser.png"))
n_niv = 101
bande = Image.new("RGBA", (LN, HN * n_niv))
for i in range(n_niv):
    im = Image.new("RGBA", (LN * S, HN * S))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, LN * S - 1, HN * S - 1], 8 * S, fill=(44, 48, 54))
    if i:
        d.rounded_rectangle([0, 0, max(16 * S, LN * S * i / (n_niv - 1)) - 1, HN * S - 1], 8 * S, fill=(58, 104, 118))
    bande.paste(im.resize((LN, HN), Image.LANCZOS), (0, i * HN))
bande.save(os.path.join(skins, "niveau.png"), optimize=True)


def glissiere(image, n, sens, r):
    return entree("glisser", "Knob", {"version": 3, "knobType": "FilmStrip", "filmStrip": image, "numFrames": n,
                                      "invert": False, "dragOrientation": sens, "handleName": "Data"}, r)


definitions["cable"] = composant([Q, ("Double Click", "Show Overlay", "knob overlay"), ("Enter Pressed", "Show Overlay", "knob overlay")],
                                 [cadre_focus(lc, HS), entree("source", "Label", gros, (0, 44, lc, 50)), glissiere("glisser.png", 2, "Vertical", (0, 0, lc, HS))])
definitions["niveau"] = composant([("Double Click", "Show Overlay", "knob overlay"), ("Enter Pressed", "Show Overlay", "knob overlay")],
                                  [glissiere("niveau.png", n_niv, "Horizontal", (0, 0, LN, HN)), entree("valeur", "Label", valeur(24.0), (0, 0, LN, HN)), cadre_focus(LN, HN)])
definitions["debrancher"] = composant([("Mouse Down", "Toggle Switch", "")], [cadre_focus(lc, hc)])
for n, g in enumerate(GRILLES):
    noms = [E[e]["param"] if e in E else e for e in g]
    nouvel_ecran("CABLES %d" % (n + 1), [noms[k:k + 4] for k in range(0, 16, 4)], 5, n)
    for k, e in enumerate(g):
        x, y = 8 + (k // 4) * 319, 8 + (k % 4) * 155
        if e is None:
            for j, t in enumerate(["Glisser : changer la source", "Deux touches : en grand", "Barre : niveau de l'entrée", "(à 0 %, on n'entend rien)"]):
                texte(df, x + lc / 2, y + 22 + 34 * j, t, 23, GRIS)
            continue
        r_ = [x * S, y * S, (x + lc) * S, (y + hc) * S]
        if e not in E:
            df.rounded_rectangle(r_, 12 * S, fill=(181, 69, 47))
            texte(df, x + lc / 2, y + hc / 2, "TOUT DÉBRANCHER", 27, CLAIR, True)
            poser(e, "debrancher", (x, y, lc, hc))
            continue
        coul = COULEURS[TEINTE.get(E[e]["module"], "bleu")]
        df.rounded_rectangle(r_, 12 * S, fill=(18, 20, 23), outline=tuple(int(v * .6) for v in coul), width=int(1.6 * S))
        texte(df, x + lc / 2, y + 24, E[e]["titre"], 26, coul, True)
        poser(E[e]["param"], "cable", (x, y, lc, HS))
        if e in DOSE:
            poser(R[DOSE[e]]["param"], "niveau", (x + 8, y + HS + 2, LN, HN))
        else:
            texte(df, x + lc / 2, y + HS + 24, "toujours à fond", 21, GRIS)


def englober(zones, noms):
    r = [zones[n] for n in noms if n]
    x, y = min(a[0] for a in r), min(a[1] for a in r)
    return rect(x, y, max(a[0] + a[2] for a in r) - x, max(a[1] + a[3] for a in r) - y)


class Paires(list):
    """Objet JSON gardé tel quel : les fenêtres du SDK ont une clé « version » en double, voulue par la MPC."""


def ecrire(o):
    if isinstance(o, Paires):
        return "{" + ",".join(json.dumps(k) + ":" + ecrire(v) for k, v in o) + "}"
    if isinstance(o, dict):
        return "{" + ",".join(json.dumps(k) + ":" + ecrire(v) for k, v in o.items()) + "}"
    if isinstance(o, list):
        return "[" + ",".join(map(ecrire, o)) + "]"
    return json.dumps(o, ensure_ascii=False)


brut = dict(json.load(open(os.path.join(genere, "TUI.json"), encoding="utf8"), object_pairs_hook=Paires))
page = dict(brut["pageData"])
fenetres = [d for d in dict(page["componentDefinitions"])["localComponentDefinitions"] if "overlay" in dict(d)["key"] and dict(d)["key"] != "menu overlay"]
assert any(dict(d)["key"] == "knob overlay" for d in fenetres)
tabs = []
for i, e in enumerate(ecrans):
    image = "ecran%d.png" % (i + 1)
    e["fond"].resize((W, H), Image.LANCZOS).save(os.path.join(skins, image), optimize=True)
    image_fond = entree("fond", "Image", {"version": 2, "imageType": "Regular", "colour": "ff17191c", "image": image}, (0, 0, W, H))
    tabs.append({"version": 1, "tabName": e["nom"], "fnKeyIndex": e["touche"], "fnKeySubIndex": e["sous"],
                 "componentDefinition": composant([], [image_fond] + e["entrees"], "ff17191c"),
                 "qlinkBoundsData": [englober(e["zones"], c) for c in e["qlinks"]]})
sortie = ecrire({"pageData": {"version": 1,
                              "componentDefinitions": {"version": 2, "importFiles": [],
                                                       "localComponentDefinitions": fenetres + [{"key": k, "value": v} for k, v in definitions.items()]},
                              "replacementStrings": page["replacementStrings"], "info": page["info"], "tabs": tabs}})
open(os.path.join(skins, "TUI.json"), "w", encoding="utf8").write(sortie)
for f in os.listdir(genere):  # images dont se servent les fenêtres reprises
    if f.endswith(".png") and '"%s"' % f in sortie:
        shutil.copy(os.path.join(genere, f), skins)

ql = lambda cols: {"Q-Link %d" % (13 + c - 4 * r): INDEX[cols[c][r]] if c < len(cols) and cols[c][r] else -1 for c in range(4) for r in range(4)}
ordre = lambda m: {k: m[k] for k in ("Q-Link %d" % i for i in range(1, 17))}
json.dump({"version": 4, "info": {"version": 1, "type": "CompleteDescription"},
           "Screen Mode Q-Links": {"version": 4, "map": [{"Tab": e["touche"] + 1, "SubTab": e["sous"] + 1, "Bank Direction": "Column", "Q-Links": ordre(ql(e["qlinks"]))}
                                                         for i, e in enumerate(ecrans)]},
           "Program Mode Q-Links": ordre(ql([[R[k]["param"] for k in c] for c in (("F_FREQ", "F_RES", "F_ADSR", "F_LFO"), ("ADSR_A", "ADSR_D", "ADSR_S", "ADSR_R"),
                                                                                 ("V1_FREQ", "V2_FREQ", "V2_FINE", "V3_FREQ"), ("AR_R", "REV_L", "REV_R", "VOLUME"))]))},
          open(os.path.join(skins, "Q-Links.json"), "w"), indent=1)
manque = set(INDEX) - {n for e in ecrans for n in e["zones"]}
assert not manque, "absents des écrans : %s" % manque
print("%d écrans, %d composants" % (len(ecrans), len(definitions)))
