package com.pedrogm.tdtflow.analytics

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class AnrWatchdogTest {

    private val main = Executors.newSingleThreadExecutor()
    private val mainThread: Thread = main.submit(Callable { Thread.currentThread() }).get()
    private val reports = LinkedBlockingQueue<AnrException>()
    private val watchdog = AnrWatchdog(mainThread, main::execute, reports::add, timeoutMs = 100)

    @After
    fun tearDown() {
        watchdog.interrupt()
        main.shutdownNow()
    }

    @Test
    fun `a responsive main thread is not reported`() {
        watchdog.start()

        assertNull(reports.poll(500, TimeUnit.MILLISECONDS))
    }

    @Test
    fun `a blocked main thread is reported once with its own stack`() {
        val release = CountDownLatch(1)
        main.execute { blockMainThread(release) }
        watchdog.start()

        val report = reports.poll(2, TimeUnit.SECONDS)
        assertNotNull(report)
        assertTrue(report!!.stackTrace.any { it.methodName == "blockMainThread" })
        assertNull(reports.poll(500, TimeUnit.MILLISECONDS))

        release.countDown()
    }

    @Test
    fun `a second block is reported again`() {
        watchdog.start()
        repeat(2) {
            val release = CountDownLatch(1)
            main.execute { blockMainThread(release) }
            assertNotNull(reports.poll(2, TimeUnit.SECONDS))
            release.countDown()
        }

        assertEquals(0, reports.size)
    }

    private fun blockMainThread(release: CountDownLatch) = release.await()
}
