package com.sysscan.repair.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCompareTest {

    @Test
    fun `versao maior na ultima casa e detectada`() {
        assertTrue(UpdateChecker.compareVersions("3.4.1", "3.4.0") > 0)
        assertTrue(UpdateChecker.compareVersions("3.4.0", "3.4.1") < 0)
    }

    @Test
    fun `casas faltantes valem zero`() {
        assertEquals(0, UpdateChecker.compareVersions("3.4", "3.4.0"))
        assertEquals(0, UpdateChecker.compareVersions("3.4.0", "3.4"))
    }

    @Test
    fun `versao instalada mais nova nao gera atualizacao`() {
        assertTrue(UpdateChecker.compareVersions("3.10.0", "3.9.9") > 0)
        assertTrue(UpdateChecker.compareVersions("4.0", "3.99.99") > 0)
    }

    @Test
    fun `comparacao numerica e nao textual`() {
        // "10" precisa ser maior que "9" (comparação de strings erraria isso).
        assertTrue(UpdateChecker.compareVersions("3.10.0", "3.9.0") > 0)
    }

    @Test
    fun `valores invalidos nao lancam excecao`() {
        assertEquals(0, UpdateChecker.compareVersions("abc", "0"))
        assertTrue(UpdateChecker.compareVersions("3.4.0-beta", "3.4.0") >= 0)
    }
}
