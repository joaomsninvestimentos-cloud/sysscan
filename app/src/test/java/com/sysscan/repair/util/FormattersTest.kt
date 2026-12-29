package com.sysscan.repair.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun `bytes usam a unidade adequada`() {
        assertEquals("512 B", Formatters.bytes(512))
        assertEquals("1.5 KB", Formatters.bytes(1536))
        assertEquals("1.0 MB", Formatters.bytes(1024L * 1024L))
        assertEquals("1.00 GB", Formatters.bytes(1024L * 1024L * 1024L))
    }

    @Test
    fun `duracao curta em portugues`() {
        assertEquals("0min", Formatters.duration(0))
        assertEquals("0min", Formatters.duration(-1000))
        assertEquals("<1min", Formatters.duration(30_000))
        assertEquals("45min", Formatters.duration(45 * 60_000L))
        assertEquals("2h", Formatters.duration(2 * 3_600_000L))
        assertEquals("1h 30min", Formatters.duration(90 * 60_000L))
    }

    @Test
    fun `temperatura em milesimos de grau celsius`() {
        assertEquals("36.5°C", Formatters.celsius(365))
        assertEquals("0.0°C", Formatters.celsius(0))
    }

    @Test
    fun `percentual simples`() {
        assertEquals("42%", Formatters.percent(42))
    }
}
