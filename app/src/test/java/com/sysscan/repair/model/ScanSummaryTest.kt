package com.sysscan.repair.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * O score é o número principal do app (aparece na home, no histórico e no assistente).
 * Estes testes travam a regressão que fazia um aparelho com itens críticos aparecer com
 * nota alta — o denominador antigo era `checks.size * 50`.
 */
class ScanSummaryTest {

    private fun check(severity: ScanSeverity, id: String = "c") = ScanCheck(
        id = id,
        category = ScanCategory.SYSTEM,
        severity = severity,
        title = "t",
        detail = "d"
    )

    private fun summary(vararg severities: ScanSeverity): ScanSummary = ScanSummary(
        checks = severities.mapIndexed { index, severity -> check(severity, "c$index") },
        startedAt = 0L,
        finishedAt = 1L
    )

    @Test
    fun `varredura vazia vale 100 e esta ok`() {
        val summary = summary()
        assertEquals(100, summary.score)
        assertEquals(HealthLevel.OK, summary.healthLevel)
    }

    @Test
    fun `um item critico derruba 25 pontos e muda o nivel`() {
        val summary = summary(ScanSeverity.CRITICAL, ScanSeverity.OK, ScanSeverity.INFO)
        assertEquals(100 - 25 - 1, summary.score)
        assertEquals(HealthLevel.CRITICAL, summary.healthLevel)
    }

    @Test
    fun `score nao depende da quantidade de verificacoes`() {
        val poucas = ScanSummary(
            checks = listOf(check(ScanSeverity.CRITICAL)),
            startedAt = 0L,
            finishedAt = 1L
        )
        val muitas = ScanSummary(
            checks = List(40) { check(ScanSeverity.OK, "ok$it") } + check(ScanSeverity.CRITICAL),
            startedAt = 0L,
            finishedAt = 1L
        )
        assertEquals(poucas.score, muitas.score)
        assertEquals(75, muitas.score)
    }

    @Test
    fun `cinco criticos zeram o score`() {
        val summary = summary(*Array(5) { ScanSeverity.CRITICAL })
        assertEquals(0, summary.score)
        assertEquals(HealthLevel.CRITICAL, summary.healthLevel)
    }

    @Test
    fun `atencao sem critico fica no nivel warning`() {
        val summary = summary(ScanSeverity.WARNING, ScanSeverity.WARNING, ScanSeverity.OK)
        assertEquals(HealthLevel.WARNING, summary.healthLevel)
        assertEquals(100 - 16, summary.score)
    }

    @Test
    fun `apenas informativos mantem o nivel ok`() {
        val summary = summary(ScanSeverity.INFO, ScanSeverity.INFO, ScanSeverity.OK)
        assertEquals(HealthLevel.OK, summary.healthLevel)
        assertEquals(98, summary.score)
    }

    @Test
    fun `score fica sempre entre 0 e 100`() {
        val summary = ScanSummary(
            checks = List(200) { check(ScanSeverity.CRITICAL, "x$it") },
            startedAt = 0L,
            finishedAt = 1L
        )
        assertEquals(0, summary.score)
    }

    @Test
    fun `fixaveis ignoram itens ok`() {
        val summary = ScanSummary(
            checks = listOf(
                ScanCheck("a", ScanCategory.SYSTEM, ScanSeverity.WARNING, "t", "d", "fix_a"),
                ScanCheck("b", ScanCategory.SYSTEM, ScanSeverity.OK, "t", "d", "fix_b"),
                ScanCheck("c", ScanCategory.SYSTEM, ScanSeverity.WARNING, "t", "d", null)
            ),
            startedAt = 0L,
            finishedAt = 1L
        )
        assertEquals(listOf("a"), summary.fixableChecks.map { it.id })
    }
}
