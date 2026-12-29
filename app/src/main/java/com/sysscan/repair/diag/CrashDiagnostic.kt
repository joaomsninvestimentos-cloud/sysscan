package com.sysscan.repair.diag

import android.annotation.SuppressLint
import android.content.Context
import android.os.DropBoxManager
import com.sysscan.repair.model.ScanCategory
import com.sysscan.repair.model.ScanCheck
import com.sysscan.repair.model.ScanCheckBuilder
import java.util.concurrent.TimeUnit

class CrashDiagnostic(private val context: Context) {

    private val crashTags = arrayOf(
        "data_app_crash",
        "system_app_crash",
        "system_app_anr",
        "data_app_anr",
        "system_server_crash"
    )

    @SuppressLint("MissingPermission") // A leitura pode ser negada sem READ_LOGS; tratamos abaixo.
    fun check(): List<ScanCheck> {
        val results = mutableListOf<ScanCheck>()
        val dropBox = context.getSystemService(Context.DROPBOX_SERVICE) as? DropBoxManager
        if (dropBox == null) {
            results.add(ScanCheckBuilder.info(
                "crash_available", ScanCategory.APPS, "Registro de falhas",
                "Serviço de registro de falhas indisponível."
            ))
            return results
        }

        val now = System.currentTimeMillis()
        val windowMs = TimeUnit.HOURS.toMillis(24)
        val events = mutableListOf<Pair<String, Long>>()
        var readableTags = 0
        var blockedTags = 0

        for (tag in crashTags) {
            try {
                var entry = dropBox.getNextEntry(tag, now - windowMs)
                readableTags++
                while (entry != null) {
                    val e = entry
                    events.add(tag to e.timeMillis)
                    entry = dropBox.getNextEntry(tag, e.timeMillis + 1)
                }
            } catch (_: SecurityException) {
                // Sem READ_LOGS o Android entrega apenas parte dos registros. Não podemos
                // concluir "não houve falhas" a partir de uma leitura negada.
                blockedTags++
            } catch (_: Exception) {
                blockedTags++
            }
        }

        if (readableTags == 0) {
            results.add(
                ScanCheckBuilder.info(
                    "crash_count", ScanCategory.APPS, "Estabilidade dos apps",
                    "Este aparelho não libera o registro de falhas para apps comuns " +
                        "($blockedTags registro(s) bloqueado(s)). Isso não significa que está " +
                        "tudo bem: acompanhe se algum app fecha sozinho."
                )
            )
            return results
        }

        val total = events.size
        val appCrashes = events.count { it.first.contains("crash") && !it.first.contains("server") }
        val anrs = events.count { it.first.contains("anr") }

        val partialNote = if (blockedTags > 0) {
            " Leitura parcial: $blockedTags registro(s) não puderam ser lidos."
        } else {
            ""
        }

        results.add(
            when {
                total == 0 -> ScanCheckBuilder.ok(
                    "crash_count", ScanCategory.APPS, "Estabilidade dos apps",
                    "Nenhuma falha ou travamento registrado nas últimas 24 horas." + partialNote
                )
                total <= 2 -> ScanCheckBuilder.info(
                    "crash_count", ScanCategory.APPS, "Estabilidade dos apps",
                    "$total ocorrência(s) de falha/travamento nas últimas 24h " +
                        "($appCrashes crash(es), $anrs ANR(s))." + partialNote
                )
                else -> ScanCheckBuilder.warning(
                    "crash_count", ScanCategory.APPS, "Falhas recorrentes",
                    "$total ocorrência(s) de falha/travamento nas últimas 24h " +
                        "($appCrashes crash(es), $anrs ANR(s)). " +
                        "Falhas repetidas indicam instabilidade." + partialNote,
                    "apps_stability_fix"
                )
            }
        )

        return results
    }
}
