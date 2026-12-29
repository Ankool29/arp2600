package com.ankool29.synthe2600

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.ankool29.synthe2600.modele.Reglage
import com.ankool29.synthe2600.ui.Instrument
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
        val etat = Etat(null) { _, _ -> }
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
        ecran.onNodeWithContentDescription("Revenir au son de départ").performClick()
        assertEquals(Reglage.F_FREQ.depart, etat[Reglage.F_FREQ])
        assertEquals(0f, etat[Reglage.V1_LF])
        assertEquals(false, hold)
    }
}
