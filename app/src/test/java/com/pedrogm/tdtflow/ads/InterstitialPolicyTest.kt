package com.pedrogm.tdtflow.ads

import com.pedrogm.tdtflow.ads.InterstitialPolicy.GRACE_AFTER_INSTALL_MS
import com.pedrogm.tdtflow.ads.InterstitialPolicy.GRACE_PER_SESSION_MS
import com.pedrogm.tdtflow.ads.InterstitialPolicy.MAX_PER_DAY
import com.pedrogm.tdtflow.ads.InterstitialPolicy.MIN_INTERVAL_MS
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterstitialPolicyTest {

    private val installed = 0L
    private val now = GRACE_AFTER_INSTALL_MS + 24 * 60 * 60 * 1000L
    private val session = now - GRACE_PER_SESSION_MS

    @Test
    fun `sale tras el periodo de gracia si nunca se ha mostrado`() {
        assertTrue(InterstitialPolicy.shouldShow(now, installed, session, 0L, 0))
    }

    @Test
    fun `nunca en los primeros dias tras instalar`() {
        assertFalse(InterstitialPolicy.shouldShow(GRACE_AFTER_INSTALL_MS - 1, installed, 0L, 0L, 0))
    }

    @Test
    fun `nunca en los primeros minutos de cada uso`() {
        assertFalse(InterstitialPolicy.shouldShow(now, installed, now - GRACE_PER_SESSION_MS + 1, 0L, 0))
    }

    @Test
    fun `como mucho uno cada diez minutos`() {
        assertFalse(InterstitialPolicy.shouldShow(now, installed, session, now - MIN_INTERVAL_MS + 1, 1))
        assertTrue(InterstitialPolicy.shouldShow(now, installed, session, now - MIN_INTERVAL_MS, 1))
    }

    @Test
    fun `como mucho cuatro al dia`() {
        assertFalse(InterstitialPolicy.shouldShow(now, installed, session, 0L, MAX_PER_DAY))
    }
}
