package com.pedrogm.tdtflow.player

import androidx.media3.common.PlaybackException

/**
 * Decide si un fallo de reproducción merece un reintento automático antes de avisar al usuario.
 *
 * Solo cubre fallos pasajeros: el decodificador que se cae al arrancar (habitual en TV box
 * modestas) y quedarse por detrás de la ventana del directo. Entre reintentos deben pasar
 * [minIntervalMs], para no entrar en bucle con un canal que no funciona.
 */
internal class PlaybackRecovery(
    private val clock: () -> Long,
    private val minIntervalMs: Long = 30_000L
) {
    private var lastRetryMs: Long? = null

    /** Se llama al empezar un canal: cada canal tiene derecho a su propio reintento. */
    fun reset() {
        lastRetryMs = null
    }

    fun shouldRetry(errorCode: Int): Boolean {
        if (errorCode !in RECOVERABLE) return false
        val now = clock()
        if (lastRetryMs?.let { now - it < minIntervalMs } == true) return false
        lastRetryMs = now
        return true
    }

    private companion object {
        val RECOVERABLE = setOf(
            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED
        )
    }
}
