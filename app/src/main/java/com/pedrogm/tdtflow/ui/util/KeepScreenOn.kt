package com.pedrogm.tdtflow.ui.util

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Mantiene la pantalla encendida mientras [isPlaying] sea true, para que el
 * móvil o la tele no se apaguen viendo un canal. Al parar o pausar se quita la
 * marca y el sistema vuelve a apagar la pantalla con normalidad.
 */
fun ComponentActivity.keepScreenOnWhile(isPlaying: Flow<Boolean>) {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            isPlaying.distinctUntilChanged().collect { playing ->
                if (playing) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }
}
