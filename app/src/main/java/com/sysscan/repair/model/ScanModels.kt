package com.sysscan.repair.model

/**
 * Severidade de uma verificação e quanto ela pesa no score de saúde.
 *
 * O peso é **absoluto** (não relativo ao número de verificações): assim o score depende
 * apenas do que foi encontrado no aparelho. Antes ele era dividido por `checks.size * 50`,
 * o que fazia um aparelho com 3 problemas críticos aparecer com nota 83 (verde).
 */
enum class ScanSeverity(val penalty: Int) {
    OK(0),
    INFO(1),
    WARNING(8),
    CRITICAL(25)
}

enum class ScanCategory {
    SYSTEM,
    BATTERY,
    MEMORY,
    STORAGE,
    NETWORK,
    CPU,
    SENSORS,
    APPS,
    SECURITY
}

/** Nível geral de saúde do aparelho, derivado das contagens de cada severidade. */
enum class HealthLevel {
    OK,
    WARNING,
    CRITICAL
}

data class ScanCheck(
    val id: String,
    val category: ScanCategory,
    val severity: ScanSeverity,
    val title: String,
    val detail: String,
    val fixId: String? = null
)

data class ScanReport(
    val category: ScanCategory,
    val total: Int = 0,
    val warnings: Int = 0,
    val critical: Int = 0,
    val fixed: Int = 0
)

data class ScanSummary(
    val checks: List<ScanCheck>,
    val startedAt: Long,
    val finishedAt: Long
) {
    /**
     * Score de saúde de 0 a 100: começa em 100 e desconta o peso de cada verificação.
     * Um único item crítico já derruba 25 pontos e o nível geral para [HealthLevel.CRITICAL].
     */
    val score: Int
        get() {
            if (checks.isEmpty()) return 100
            val penalty = checks.sumOf { it.severity.penalty }
            return (100 - penalty).coerceIn(0, 100)
        }

    /**
     * Nível amplo usado pelas cores e pelo texto da tela inicial. Depende só do que foi
     * encontrado (nunca do tamanho da varredura), para não existir "verde com crítico".
     */
    val healthLevel: HealthLevel
        get() = when {
            criticalCount > 0 -> HealthLevel.CRITICAL
            warningCount > 0 -> HealthLevel.WARNING
            else -> HealthLevel.OK
        }

    val criticalCount: Int get() = checks.count { it.severity == ScanSeverity.CRITICAL }
    val warningCount: Int get() = checks.count { it.severity == ScanSeverity.WARNING }
    val infoCount: Int get() = checks.count { it.severity == ScanSeverity.INFO }
    val okCount: Int get() = checks.count { it.severity == ScanSeverity.OK }

    val fixableChecks: List<ScanCheck>
        get() = checks.filter { it.fixId != null && it.severity != ScanSeverity.OK }
}
