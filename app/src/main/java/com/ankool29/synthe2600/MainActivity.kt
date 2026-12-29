package com.ankool29.synthe2600

import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ankool29.synthe2600.ui.Instrument

class MainActivity : ComponentActivity() {
    private lateinit var etat: Etat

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
        etat.toutEnvoyer()
        Moteur.maintenir(false)
        setContent { Instrument(etat, Moteur::note, Moteur::maintenir) }
    }

    override fun onStart() {
        super.onStart()
        Moteur.demarrer()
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
        Moteur.toutLacher()
        Moteur.arreter()
        super.onStop()
    }
}
