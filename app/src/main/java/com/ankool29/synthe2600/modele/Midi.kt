package com.ankool29.synthe2600.modele

/** Décode un flux MIDI, tous canaux confondus. Un par appareil : il retient les notes à relâcher si l'appareil part. */
class Midi(private val note: (Int, Boolean) -> Unit, private val molette: (Float) -> Unit, private val pedale: (Boolean) -> Unit) {
    private val tenues = HashSet<Int>()
    private var statut = 0
    private var premier = -1
    private var pedaleBas = false

    fun recevoir(b: ByteArray, debut: Int, n: Int) {
        for (i in debut until debut + n) octet(b[i].toInt() and 255)
    }

    private fun octet(x: Int) {
        when {
            x >= 0xF8 -> return // horloge et autres messages temps réel : ils peuvent couper un message en deux
            x >= 0xF0 -> { statut = 0; premier = -1 } // SysEx : ses données sont ignorées
            x >= 0x80 -> { statut = x; premier = -1 }
            statut == 0 -> {}
            statut and 0xF0 == 0xC0 || statut and 0xF0 == 0xD0 -> {} // un seul octet, sans usage ici
            premier < 0 -> premier = x
            else -> { message(statut and 0xF0, premier, x); premier = -1 }
        }
    }

    private fun message(type: Int, a: Int, b: Int) {
        when (type) {
            0x90 -> if (b > 0) { if (tenues.add(a)) note(a, true) } else lacher(a)
            0x80 -> lacher(a)
            0xE0 -> molette(((b shl 7 or a) - 8192) / 8192f * 2f) // 2 demi-tons
            0xB0 -> when (a) {
                64 -> { pedaleBas = b >= 64; pedale(pedaleBas) }
                120, 123 -> toutLacher()
            }
        }
    }

    private fun lacher(n: Int) { if (tenues.remove(n)) note(n, false) }

    fun toutLacher() {
        tenues.toList().forEach(::lacher)
        molette(0f)
        if (pedaleBas) { pedaleBas = false; pedale(false) }
    }
}
