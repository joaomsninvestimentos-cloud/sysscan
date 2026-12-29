package com.sysscan.repair.diag.battery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryScoringTest {

    private fun signals(
        foregroundMs: Long = 0L,
        mobileBytes: Long = 0L,
        wifiBytes: Long = 0L,
        sessions: Int = 0,
        isSystemApp: Boolean = false,
        lastUsedAt: Long = 0L,
        now: Long = 1_000_000L
    ) = BatteryScoring.Signals(
        foregroundMs = foregroundMs,
        mobileBytes = mobileBytes,
        wifiBytes = wifiBytes,
        sessions = sessions,
        isSystemApp = isSystemApp,
        lastUsedAt = lastUsedAt,
        now = now
    )

    @Test
    fun `peso fica dentro de 0 a 100 mesmo com sinais extremos`() {
        val weight = BatteryScoring.weight(
            signals(
                foregroundMs = 72 * 3_600_000L,
                mobileBytes = 20L * 1024 * 1024 * 1024,
                wifiBytes = 20L * 1024 * 1024 * 1024,
                sessions = 10_000
            )
        )
        assertTrue("peso=$weight", weight in 0.0..BatteryScoring.MAX_WEIGHT)
    }

    @Test
    fun `app sem uso nao pesa`() {
        assertEquals(0.0, BatteryScoring.weight(signals()), 0.0001)
    }

    @Test
    fun `app de sistema pesa menos que app de usuario com os mesmos sinais`() {
        val foreground = 2 * 3_600_000L
        val user = BatteryScoring.weight(signals(foregroundMs = foreground))
        val system = BatteryScoring.weight(signals(foregroundMs = foreground, isSystemApp = true))
        assertTrue("user=$user system=$system", system < user)
    }

    @Test
    fun `fatias percentuais somam 100`() {
        val shares = BatteryScoring.shares(listOf(1.0, 3.0, 6.0))
        assertEquals(100.0, shares.sum(), 0.0001)
        assertEquals(10.0, shares[0], 0.0001)
        assertEquals(60.0, shares[2], 0.0001)
    }

    @Test
    fun `fatias sem peso sao zero`() {
        assertEquals(listOf(0.0, 0.0), BatteryScoring.shares(listOf(0.0, 0.0)))
    }

    @Test
    fun `trafego alto sem tela vira suspeita de segundo plano`() {
        val background = signals(mobileBytes = 8L * 1024 * 1024)
        assertTrue(BatteryScoring.isBackgroundSuspect(background))

        val used = signals(foregroundMs = 30 * 60_000L, mobileBytes = 8L * 1024 * 1024)
        assertFalse(BatteryScoring.isBackgroundSuspect(used))
    }

    @Test
    fun `rotulos qualitativos seguem as faixas`() {
        assertEquals("mínima", BatteryScoring.levelLabel(1.0))
        assertEquals("leve", BatteryScoring.levelLabel(20.0))
        assertEquals("moderada", BatteryScoring.levelLabel(40.0))
        assertEquals("alta", BatteryScoring.levelLabel(80.0))
    }
}
