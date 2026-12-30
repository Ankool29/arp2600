# Plan du 2600

1. VCO 1 à 3, VCF 4012, VCA, ADSR, AR, clavier (l'utilisateur a demandé la suite le 29/12/2026, sans remarque).
   Bruit, ring modulator et sample & hold déjà présents, car des curseurs de l'étape 1 en dépendent.
2. Façade définitive : vue d'ensemble, accès par module, câbles (testée le 29/12/2026).
   Toucher une prise puis l'autre, ou glisser dans la vue CÂBLES. Une sortie peut alimenter plusieurs entrées. « 0 V » coupe une liaison d'usine.
3. Lag, inverseurs-mélangeurs, commutateur électronique (validée le 29/12/2026). Multiples inutiles : une sortie alimente plusieurs entrées.
   Ajouts : curseurs sur IN 1, 3 et 5 (à fond au départ, donc comme la machine), prises +10 V et −10 V.
4. Réverbe à ressort et stéréo (PAN), entrée micro (préampli, suiveur d'enveloppe), filtre 4072 (écrite, à tester)
5. Imperfections analogiques, presets, enregistrement WAV, MIDI (écrite, à tester)
   MIDI : notes, molette de hauteur (2 demi-tons), pédale. Pas d'horloge ni de molette de modulation.
6. Plugin MPC One+ (écrit, à tester sur la MPC). Cinq écrans de curseurs et trois de câbles (F6, plusieurs appuis).
   Leçons de Lyra9 suivies : plusieurs écrans aérés, bandes d'images à la taille exacte, jamais `"image": ""` dans un widget Image.
   30/12/2026 : « les câbles ne fonctionnent pas ». Le moteur les appliquait ; ajout du niveau dans chaque case.
   Cause donnée par l'utilisateur : la liste (`MenuOverlay` du SDK) s'ouvrait vide sur la One+, raison inconnue. Remplacée par le glissé dans la case et `knob overlay`. Ne plus utiliser `MenuOverlay`.
   Pas de micro. Charge réelle sur la One+ inconnue : si le son craque, baisser d'abord la réverbe à zéro, puis envisager un moteur plus léger.

## Faits retenus (manuel Korg 2600 M, manuel de service ARP, étude KTH 2023 sur un clone Behringer)
- VCO : 10 Hz à 10 kHz, ou 0,03 à 30 Hz en LF. 1 V/octave. Pulse 10 à 90 %.
- Liaisons d'usine : voir `usine()` dans `moteur.h`.
- VCF : 24 dB/octave, 10 Hz à 10 kHz au curseur, suit le clavier à 1 V/octave. Auto-oscillation mesurée à ±6,3 V.
- VCA : AR en linéaire, ADSR en exponentiel ; la deuxième entrée audio est inversée.
- Enveloppes exponentielles, 10 V, attaque visant environ 17,5 V. Ring : A × B / 5, couplage AUDIO ou DC.
- Horloge : 0,2 à 24 Hz.
- 4072 (1976 et après) : coupure limitée vers 12 kHz.

## Choix à valider à l'oreille ou non vérifiés
- Durées : attaque 2 ms à 3 s, chute et relâchement 5 ms à 10 s. VCA exponentiel à 10 dB par volt.
- En LF, le clavier ne commande plus la hauteur, sauf si un câble KBD CV est posé. Tensions : scie et pulse 0 à +10 V, triangle et sinus ±5 V.
- Curseurs ADSR des VCO : course à la puissance 4, demandée après un sifflement (29/12/2026). 10 octaves à fond.
- Commutateur : change de côté à chaque coup d'horloge (interne ou EXT CLK). Lag 1 ms à 2 s.
- Réverbe : deux ressorts simulés (Välimäki, Parker, Abel 2010), environ 2 à 3 s, coupée vers 4,6 kHz. Suiveur : 1 V de crête donne 5 V.
- 4072 : limite à 12 kHz (documentée) ; saturation par étage et résonance tardive : choix d'après des descriptions, sans mesure.
- ANALOG (30 % au départ) : dérive jusqu'à ±17 cents, erreur de suivi, souffle et fuite du VCA (effet au carré). Dosages choisis, sans mesure.
- Clavier : la dernière touche gagne et relance l'ADSR. FREQ avance par demi-tons (la vraie machine est continue).
