package br.com.muralhadoreino

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.com.muralhadoreino.core.Store
import br.com.muralhadoreino.ui.Root

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        preferSixtyHz()
        val store = Store(this)
        if (BuildConfig.DEBUG) store.debugUnlock()
        setContent { Root(store) { finish() } }
    }

    /** Pede 60 Hz: telas de 90/120 Hz gastam o dobro de bateria e esquentam sem ganho no jogo. */
    private fun preferSixtyHz() {
        @Suppress("DEPRECATION") val disp = windowManager.defaultDisplay ?: return
        val cur = disp.mode
        val m60 = disp.supportedModes
            .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
            .minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
        window.attributes = window.attributes.apply {
            preferredRefreshRate = 60f
            if (m60 != null) preferredDisplayModeId = m60.modeId
        }
    }
}
