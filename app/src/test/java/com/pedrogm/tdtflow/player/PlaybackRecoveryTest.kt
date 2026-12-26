package com.pedrogm.tdtflow.player

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackRecoveryTest {

    private var now = 100_000L
    private val recovery = PlaybackRecovery(clock = { now }, minIntervalMs = 30_000L)
    private val decoding = PlaybackException.ERROR_CODE_DECODING_FAILED

    @Test
    fun `transient errors are retried once`() {
        assertTrue(recovery.shouldRetry(decoding))
        now += 1_000
        assertFalse(recovery.shouldRetry(decoding))
    }

    @Test
    fun `a later failure can be retried again`() {
        assertTrue(recovery.shouldRetry(decoding))
        now += 30_000
        assertTrue(recovery.shouldRetry(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW))
    }

    @Test
    fun `changing channel gives a new retry`() {
        assertTrue(recovery.shouldRetry(decoding))
        recovery.reset()
        assertTrue(recovery.shouldRetry(decoding))
    }

    @Test
    fun `a channel that is down is not retried`() {
        assertFalse(recovery.shouldRetry(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
    }
}
