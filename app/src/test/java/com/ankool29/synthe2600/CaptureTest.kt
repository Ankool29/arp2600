package com.ankool29.synthe2600

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.ankool29.synthe2600.modele.Entree
import com.ankool29.synthe2600.modele.Prise
import com.ankool29.synthe2600.modele.Reglage
import com.ankool29.synthe2600.modele.Sortie
import com.ankool29.synthe2600.ui.Instrument
import com.ankool29.synthe2600.ui.PlanPrises
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Écran dessiné et touché sans téléphone, à la taille du S25 Ultra. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w832dp-h384dp-land-xxhdpi")
class CaptureTest {
    @get:Rule val ecran = createAndroidComposeRule<ComponentActivity>()

    private fun capturer(nom: String) {
        ecran.waitForIdle()
        val vue = ecran.activity.window.decorView
        val image = Bitmap.createBitmap(vue.width, vue.height, Bitmap.Config.ARGB_8888)
        ecran.runOnUiThread { vue.draw(Canvas(image)) }
        File("build/captures").mkdirs()
        File("build/captures/$nom.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun ecranEtGestes() {
        val etat = Etat(null, { _, _ -> })
        val notes = mutableListOf<Pair<Int, Boolean>>()
        var hold = false
        ecran.setContent { Instrument(etat, { n, oui -> notes += n to oui }, { hold = it }) }
        capturer("1-debut")

        ecran.onNodeWithContentDescription("VCO 1 FREQ").performTouchInput { down(center); repeat(6) { moveBy(Offset(0f, -30f)) }; up() }
        assertTrue(etat[Reglage.V1_FREQ] > Reglage.V1_FREQ.depart)
        assertEquals(Reglage.demiTon(etat[Reglage.V1_FREQ]), etat[Reglage.V1_FREQ], 1e-4f)
        ecran.onNodeWithContentDescription("VCO 1 FREQ").performTouchInput { doubleClick() }
        assertEquals(Reglage.V1_FREQ.depart, etat[Reglage.V1_FREQ])
        ecran.onNodeWithContentDescription("VCO 1 PLAGE").performClick()
        assertEquals(1f, etat[Reglage.V1_LF])

        ecran.onNodeWithContentDescription("Aller à VCF · FILTRE").performClick()
        ecran.onNodeWithContentDescription("VCF · FILTRE FREQ").performTouchInput { down(center); repeat(6) { moveBy(Offset(0f, -30f)) }; up() }
        assertTrue(etat[Reglage.F_FREQ] > Reglage.F_FREQ.depart)
        capturer("2-filtre")
        ecran.onNodeWithContentDescription("Aller à CLAVIER").performClick()

        // Deux doigts, un glissé, puis tout relâché
        ecran.onNodeWithContentDescription("Clavier").performTouchInput {
            down(0, Offset(5f, height * .9f)); down(1, Offset(width - 5f, height * .9f)); moveTo(0, Offset(width / 15f + 9f, height * .9f)); up(0); up(1)
        }
        assertEquals(listOf(48 to true, 72 to true, 50 to true, 48 to false, 50 to false, 72 to false), notes)
        ecran.onNodeWithContentDescription("Garder la note").performClick()
        assertTrue(hold)
        ecran.onNodeWithContentDescription("Clavier").performTouchInput { down(Offset(5f, height * .9f)) }
        capturer("3-fin")
        ecran.onNodeWithContentDescription("Clavier").performTouchInput { up() }
        ecran.onNodeWithContentDescription("Choisir ou garder un son").performClick()
        ecran.onNodeWithContentDescription("Revenir au son de départ").performClick()
        assertEquals(Reglage.F_FREQ.depart, etat[Reglage.F_FREQ])
        assertEquals(0f, etat[Reglage.V1_LF])
        assertEquals(false, hold)
    }

    @Test fun cables() {
        val etat = Etat(null, { _, _ -> })
        ecran.setContent { Instrument(etat, { _, _ -> }, {}) }
        // Dans la façade : une sortie, puis une entrée
        ecran.onNodeWithContentDescription("Sortie VCO 1 SAW").performClick()
        capturer("4-choisie")
        ecran.onNodeWithContentDescription("Entrée VCO 2 · S/H").performClick()
        assertEquals(Sortie.V1_SAW, etat.cables[Entree.V2_SH])
        ecran.onNodeWithContentDescription("Voir toutes les prises").performClick()

        val vue = ecran.onNodeWithContentDescription("Toutes les prises")
        fun glisser(a: Prise, b: Prise?) = vue.performTouchInput {
            val p = PlanPrises(width.toFloat(), height.toFloat(), density)
            val d = p.prises.getValue(a)
            val f = b?.let { p.prises.getValue(it) } ?: Offset(d.x, d.y + 43 * density)
            down(d); repeat(5) { moveTo(d + (f - d) * ((it + 1) / 5f)) }; up()
        }
        fun toucher(a: Prise) = vue.performTouchInput { click(PlanPrises(width.toFloat(), height.toFloat(), density).prises.getValue(a)) }
        glisser(Sortie.NOISE, Entree.F_V1)
        glisser(Entree.M_VCF, Sortie.RING)
        toucher(Sortie.RIEN); toucher(Entree.F_KBD)
        toucher(Sortie.V2_TRI); toucher(Entree.V3_FM)
        assertEquals(mapOf(Entree.V2_SH to Sortie.V1_SAW, Entree.F_V1 to Sortie.NOISE, Entree.M_VCF to Sortie.RING, Entree.F_KBD to Sortie.RIEN, Entree.V3_FM to Sortie.V2_TRI), etat.cables.toMap())
        capturer("5-cables")
        glisser(Entree.F_V1, Entree.F_V2) // déplacé
        glisser(Entree.M_VCF, null) // arraché
        assertEquals(Sortie.NOISE, etat.cables[Entree.F_V2])
        assertEquals(setOf(Entree.V2_SH, Entree.F_V2, Entree.F_KBD, Entree.V3_FM), etat.cables.keys.toSet())
        ecran.onNodeWithContentDescription("Niveau de l'entrée").performTouchInput { click(Offset(width * .75f, centerY)) }
        assertTrue(etat[Reglage.F_V2] in .7f.. .8f)
        toucher(Entree.V3_FM)
        capturer("6-debrancher")
        ecran.onNodeWithContentDescription("Débrancher").performClick()
        assertTrue(Entree.V3_FM !in etat.cables)
        ecran.onNodeWithContentDescription("Revenir à la façade").performClick()
        capturer("7-facade")
        etat.brancher(Entree.LAG, Sortie.SH); etat.brancher(Entree.SWA, Sortie.V1_SAW); etat.brancher(Entree.VP1, Sortie.ADSR); etat.brancher(Entree.F_ADSR, Sortie.INV1)
        ecran.onNodeWithContentDescription("Aller à ELECTRONIC SWITCH").performClick()
        capturer("8-tensions")
        ecran.onNodeWithContentDescription("Voir toutes les prises").performClick()
        capturer("9-cables")
        ecran.onNodeWithContentDescription("Revenir à la façade").performClick()
        val micro = mutableListOf<Boolean>()
        etat.surMicro = { micro += it }
        ecran.onNodeWithContentDescription("Aller à PREAMP · ENV. FOLLOWER").performClick()
        ecran.onNodeWithContentDescription("PREAMP · ENV. FOLLOWER MICRO").performClick()
        capturer("10-micro")
        ecran.onNodeWithContentDescription("Aller à MIXER").performClick()
        capturer("11-mixer")
        ecran.onNodeWithContentDescription("Choisir ou garder un son").performClick()
        ecran.onNodeWithContentDescription("Revenir au son de départ").performClick()
        assertEquals(listOf(true, false), micro)
        // Chaque prise a sa place, dans l'écran et sans chevauchement
        val p = PlanPrises(2460f, 1010f, 3f)
        assertEquals(Entree.entries.size + Sortie.entries.size, p.prises.size)
        assertTrue(p.pas / 3 > 39)
        for ((prise, o) in p.prises) assertEquals(prise, p.priseSous(o))
    }

    @Test fun sonsEtRec() {
        val etat = Etat(null, { _, _ -> })
        val presets = Presets(File("build/tmp-presets").apply { deleteRecursively(); mkdirs() }, etat, null)
        val rec = VueRec()
        var appuis = 0
        rec.basculer = { appuis++ }
        ecran.setContent { Instrument(etat, { _, _ -> }, {}, presets, rec) }
        etat[Reglage.F_FREQ] = .77f
        fun liste() = ecran.onNodeWithContentDescription("Choisir ou garder un son").performClick()
        liste()
        capturer("12-sons")
        ecran.onNodeWithText("Vent (seul)").performClick()
        assertEquals(Sortie.SH, etat.cables[Entree.LAG])
        assertTrue(!presets.modifie)
        liste()
        ecran.onNodeWithContentDescription("Reprendre le son d'avant").performClick()
        assertEquals(.77f, etat[Reglage.F_FREQ])
        assertEquals(0, etat.cables.size)
        liste()
        ecran.onNodeWithContentDescription("Garder ce son").performClick()
        capturer("13-garder")
        ecran.onNodeWithText("Enregistrer").performClick()
        assertEquals("Mon son 1", presets.miens.single().nom)
        ecran.onNodeWithContentDescription("Enregistrer le son").performClick()
        assertEquals(1, appuis)
        rec.enCours = true
        rec.secondes = 75
        capturer("14-rec")
        rec.enCours = false
        rec.peutEnvoyer = true
        rec.message = "Musique / 2600 / 2600 2026-12-29.wav"
        capturer("15-rec-fini")
    }
}
