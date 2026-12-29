package com.ankool29.synthe2600

/** Pont vers le moteur audio C++ (Oboe). */
object Moteur {
    init { System.loadLibrary("synthe2600") }

    external fun demarrer(): Boolean
    external fun arreter()
    external fun micro(oui: Boolean): Boolean
    external fun param(numero: Int, valeur: Float)
    external fun cable(entree: Int, sortie: Int)
    external fun note(note: Int, enfoncee: Boolean)
    external fun maintenir(oui: Boolean)
    external fun toutLacher()
}
