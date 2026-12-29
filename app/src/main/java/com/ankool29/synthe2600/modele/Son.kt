package com.ankool29.synthe2600.modele

/** Un son complet : réglages et câbles. En texte : « F_FREQ=.4 LAG:SH » (réglage=valeur, entrée:sortie), sans ce qui reste au départ. */
class Son(val valeurs: FloatArray, val cables: Map<Entree, Sortie>) {
    fun texte(): String {
        val v = Reglage.entries.filter { it !in HORS && !Reglage.proche(valeurs[it.ordinal], it.depart) }.map { "${it.name}=${valeurs[it.ordinal]}" }
        return (v + cables.map { (e, s) -> "${e.name}:${s.name}" }).joinToString(" ")
    }

    fun pareil(autre: Son) = cables == autre.cables && Reglage.entries.all { it in HORS || Reglage.proche(valeurs[it.ordinal], autre.valeurs[it.ordinal]) }

    companion object {
        val HORS = setOf(Reglage.VOLUME, Reglage.MICRO)
        val DEPART = Son(FloatArray(Reglage.entries.size) { Reglage.entries[it].depart }, emptyMap())

        /** Un nom inconnu est ignoré. */
        fun lire(texte: String): Son {
            val v = DEPART.valeurs.copyOf()
            val c = LinkedHashMap<Entree, Sortie>()
            for (mot in texte.split(" ")) {
                val i = mot.indexOfAny(charArrayOf('=', ':'))
                if (i < 1) continue
                val a = mot.substring(0, i)
                val b = mot.substring(i + 1)
                if (mot[i] == '=') Reglage.entries.find { it.name == a }?.let { r -> b.toFloatOrNull()?.takeIf { it in 0f..1f }?.let { v[r.ordinal] = it } }
                else Entree.entries.find { it.name == a }?.let { e -> Sortie.entries.find { it.name == b }?.let { c[e] = it } }
            }
            return Son(v, c)
        }
    }
}
