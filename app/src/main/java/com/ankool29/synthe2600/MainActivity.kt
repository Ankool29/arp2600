package com.ankool29.synthe2600

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ankool29.synthe2600.modele.Midi
import com.ankool29.synthe2600.modele.Reglage
import com.ankool29.synthe2600.ui.Instrument

class MainActivity : ComponentActivity() {
    private lateinit var etat: Etat
    private lateinit var rec: Enregistreur
    private lateinit var midi: ClaviersMidi
    private var hold = false
    private var pedale = false
    private val demande = registerForActivityResult(ActivityResultContracts.RequestPermission()) { oui ->
        if (oui) allumerMicro() else refuser("Sans l'autorisation, le micro reste coupé.")
    }

    private fun allumerMicro() { if (!Moteur.micro(true)) refuser("Le micro n'a pas pu s'ouvrir : une autre app l'utilise peut-être.") }

    private fun refuser(raison: String) {
        etat[Reglage.MICRO] = 0f
        Toast.makeText(this, raison, Toast.LENGTH_LONG).show()
    }

    private fun changerMicro(oui: Boolean) {
        if (!oui) Moteur.micro(false)
        else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) allumerMicro()
        else demande.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // Plein écran : les barres du système reviennent en glissant depuis un bord
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        etat = Etat(getSharedPreferences("reglages", MODE_PRIVATE), Moteur::param, Moteur::cable)
        etat.surMicro = ::changerMicro
        etat.toutEnvoyer()
        Moteur.micro(false)
        Moteur.maintenir(false)
        val presets = Presets(filesDir, etat, getSharedPreferences("reglages", MODE_PRIVATE))
        rec = Enregistreur(applicationContext)
        rec.recuperer()
        midi = ClaviersMidi(this, { Midi(Moteur::note, Moteur::molette) { bas -> runOnUiThread { pedale = bas; Moteur.maintenir(hold || pedale) } } }) {
            Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
        }
        setContent { Instrument(etat, Moteur::note, { hold = it; Moteur.maintenir(hold || pedale) }, presets, rec.vue) }
    }

    override fun onStart() {
        super.onStart()
        Moteur.demarrer()
        midi.ouvrir()
    }

    /** Les doigts sont transmis sans attendre l'image suivante. */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            window.decorView.requestUnbufferedDispatch(ev)
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onStop() {
        etat.enregistrer()
        rec.arreter()
        midi.fermer()
        Moteur.toutLacher()
        Moteur.arreter()
        super.onStop()
    }
}
