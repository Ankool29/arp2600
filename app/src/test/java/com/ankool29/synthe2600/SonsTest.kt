package com.ankool29.synthe2600

import com.ankool29.synthe2600.modele.Entree
import com.ankool29.synthe2600.modele.Midi
import com.ankool29.synthe2600.modele.Reglage
import com.ankool29.synthe2600.modele.Son
import com.ankool29.synthe2600.modele.Sortie
import com.ankool29.synthe2600.modele.Wav
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class SonsTest {
    @Test fun wavStereo() {
        for (fs in listOf(44100, 48000, 96000)) {
            val b = ByteBuffer.allocate(8 * 2 * fs).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until 2 * fs) { b.putFloat((.8 * sin(2 * PI * 1000 * i / fs)).toFloat()); b.putFloat((.4 * sin(2 * PI * 500 * i / fs)).toFloat()) }
            val f = File.createTempFile("rec", ".f32").apply { writeBytes(b.array()) }
            val s = ByteArrayOutputStream()
            Wav.convertir(f, fs, s)
            f.delete()
            val w = ByteBuffer.wrap(s.toByteArray()).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(44 + 6 * 88200, w.limit())
            assertEquals(2, w.getShort(22).toInt())
            assertEquals(6, w.getShort(32).toInt())
            fun lire(o: Int) = ((w.get(o).toInt() and 255) or ((w.get(o + 1).toInt() and 255) shl 8) or (w.get(o + 2).toInt() shl 16)) / 8388607.0
            var pire = 0.0
            for (i in 1000 until 87000) {
                pire = maxOf(pire, abs(lire(44 + 6 * i) - .8 * sin(2 * PI * 1000 * i / 44100)), abs(lire(47 + 6 * i) - .4 * sin(2 * PI * 500 * i / 44100)))
            }
            assertTrue("$fs Hz : écart $pire", pire < 1e-3)
        }
    }

    @Test fun presetsGardes() {
        val d = File("build/tmp-presets2").apply { deleteRecursively(); mkdirs() }
        val etat = Etat(null, { _, _ -> })
        val p = Presets(d, etat, null)
        etat[Reglage.VOLUME] = .2f
        etat[Reglage.F_RES] = .123f
        etat.brancher(Entree.F_LFO, Sortie.LAG)
        assertTrue(p.enregistrer("Mon son"))
        assertTrue(!p.enregistrer(Presets.usine[0].nom) && !p.enregistrer("  "))
        val q = Presets(d, Etat(null, { _, _ -> }), null)
        assertTrue(q.miens.single().son.pareil(etat.photo()))
        p.charger(Presets.usine[0])
        assertEquals(.2f, etat[Reglage.VOLUME])
        assertEquals(0, etat.cables.size)
        p.revenir()
        assertEquals(Sortie.LAG, etat.cables[Entree.F_LFO])
    }

    /** Chaque mot des presets d'usine doit être compris. */
    @Test fun presetsUsine() {
        val kt = File("src/main/java/com/ankool29/synthe2600/Presets.kt").readText()
        for (m in Regex("""usine\("([^"]+)", "([^"]*)"\)""").findAll(kt)) {
            val mots = m.groupValues[2].split(" ").filter { it.isNotEmpty() }
            for (mot in mots) assertTrue("${m.groupValues[1]} : $mot", Reglage.entries.any { mot.startsWith(it.name + "=") } || mot.split(":").let { it.size == 2 && Son.lire(mot).cables.size == 1 })
        }
        assertEquals(Presets.usine.size, Presets.usine.map { it.nom }.toSet().size)
        assertTrue(Presets.usine.all { it.nom.length <= 24 })
    }

    @Test fun midi() {
        val notes = mutableListOf<String>()
        val m = Midi({ n, oui -> notes += (if (oui) "+" else "-") + n }, { notes += "m%.1f".format(it).replace(',', '.') }, { notes += "p$it" })
        fun envoyer(vararg x: Int) = m.recevoir(ByteArray(x.size) { x[it].toByte() }, 0, x.size)
        envoyer(0x90, 60, 100, 64, 90) // statut répété sous-entendu
        envoyer(0x90, 0xF8, 60, 0xF8, 0) // horloge au milieu, vélocité nulle = relâcher
        envoyer(0xF0, 1, 2, 3, 0xF7, 0x85, 64, 0, 0xE0, 127, 127, 0xB0, 64, 127, 0xC0, 5, 0x93, 70, 1)
        m.toutLacher()
        assertEquals(listOf("+60", "+64", "-60", "-64", "m2.0", "ptrue", "+70", "-70", "m0.0", "pfalse"), notes)
    }
}
