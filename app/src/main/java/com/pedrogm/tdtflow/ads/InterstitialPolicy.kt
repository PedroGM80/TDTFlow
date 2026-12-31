package com.pedrogm.tdtflow.ads

/**
 * Cuándo puede salir el intersticial al cambiar de canal. Pura para poder probarla.
 *
 * Pensada para no espantar a nadie:
 * - Nunca en los primeros [GRACE_AFTER_INSTALL_MS] desde la instalación.
 * - Nunca en los primeros [GRACE_PER_SESSION_MS] de cada uso de la app.
 * - Como mucho uno cada [MIN_INTERVAL_MS] y [MAX_PER_DAY] al día.
 */
object InterstitialPolicy {
    const val GRACE_AFTER_INSTALL_MS = 3L * 24 * 60 * 60 * 1000
    const val GRACE_PER_SESSION_MS = 5L * 60 * 1000
    const val MIN_INTERVAL_MS = 10L * 60 * 1000
    const val MAX_PER_DAY = 4

    fun shouldShow(
        nowMs: Long,
        installedAtMs: Long,
        sessionStartedAtMs: Long,
        lastShownAtMs: Long,
        shownToday: Int,
    ): Boolean {
        if (nowMs - installedAtMs < GRACE_AFTER_INSTALL_MS) return false
        if (nowMs - sessionStartedAtMs < GRACE_PER_SESSION_MS) return false
        if (shownToday >= MAX_PER_DAY) return false
        return lastShownAtMs <= 0L || nowMs - lastShownAtMs >= MIN_INTERVAL_MS
    }
}
