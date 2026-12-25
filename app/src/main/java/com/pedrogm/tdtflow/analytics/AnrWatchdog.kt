package com.pedrogm.tdtflow.analytics

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Bloqueo del hilo principal. Su traza es la del hilo bloqueado, no la del vigilante. */
class AnrException(timeoutMs: Long, blockedStack: Array<StackTraceElement>) :
    RuntimeException("Hilo principal bloqueado más de $timeoutMs ms") {

    init {
        stackTrace = blockedStack
    }

    // La traza se asigna en init: no hace falta capturar la de quien crea la excepción.
    override fun fillInStackTrace(): Throwable = this
}

/**
 * Detecta bloqueos del hilo principal encolando una tarea y esperando a que se ejecute.
 *
 * Solo hace falta antes de Android 11: desde esa versión, Crashlytics recoge los ANR del
 * propio sistema. Cada bloqueo se notifica una sola vez.
 */
class AnrWatchdog(
    private val mainThread: Thread,
    private val postToMain: (Runnable) -> Unit,
    private val onAnr: (AnrException) -> Unit,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
) : Thread("anr-watchdog") {

    init {
        isDaemon = true
    }

    override fun run() {
        try {
            while (!isInterrupted) {
                val answered = CountDownLatch(1)
                postToMain(Runnable { answered.countDown() })
                if (!answered.await(timeoutMs, TimeUnit.MILLISECONDS)) {
                    onAnr(AnrException(timeoutMs, mainThread.stackTrace))
                    answered.await()
                }
                sleep(timeoutMs)
            }
        } catch (_: InterruptedException) {
            // Fin de la vigilancia.
        }
    }

    private companion object {
        /** El mismo margen que da Android a una pulsación antes de declarar un ANR. */
        const val DEFAULT_TIMEOUT_MS = 5_000L
    }
}
