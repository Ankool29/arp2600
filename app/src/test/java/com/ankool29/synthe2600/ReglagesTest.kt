package com.ankool29.synthe2600

import com.ankool29.synthe2600.modele.Module
import com.ankool29.synthe2600.modele.Reglage
import com.ankool29.synthe2600.ui.toucheSous
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ReglagesTest {
    /** L'app et le moteur doivent avoir les mêmes réglages, dans le même ordre, avec les mêmes départs. */
    @Test fun memesQueLeMoteur() {
        val cpp = Regex("""P\((\w+), ([\d.]+)f\)""").findAll(File("src/main/cpp/params.h").readText()).map { it.groupValues[1] to it.groupValues[2].toFloat() }.toList()
        assertEquals(cpp, Reglage.entries.map { it.name to it.depart })
    }

    @Test fun chaqueReglageAUnePlace() = assertEquals(Reglage.entries.toSet(), Module.entries.flatMap { it.reglages }.also { assertEquals(it.size, it.toSet().size) }.toSet())

    @Test fun affichage() {
        assertEquals("131 Hz · C3", Reglage.V1_FREQ.texte(Reglage.V1_FREQ.depart))
        assertEquals("+6 cents", Reglage.V2_FINE.texte(.51f))
        assertEquals("3.0 s", Reglage.ADSR_A.texte(1f).replace(',', '.'))
        assertEquals(.3709f, Reglage.demiTon(.373f), 1e-4f)
    }

    @Test fun touches() {
        assertEquals(0, toucheSous(5f, 90f, 1500f, 100f))
        assertEquals(1, toucheSous(100f, 10f, 1500f, 100f))
        assertEquals(4, toucheSous(290f, 10f, 1500f, 100f)) // pas de touche noire entre mi et fa
        assertEquals(12, toucheSous(750f, 90f, 1500f, 100f))
        assertEquals(24, toucheSous(1499f, 10f, 1500f, 100f))
    }
}
