package com.sysscan.repair.diag

import android.content.Context
import com.sysscan.repair.model.ScanCheck
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.sysscan.repair.model.ScanCheckBuilder
import com.sysscan.repair.model.ScanCategory

class SystemDiagnostics(private val context: Context) {

    /**
     * Roda todos os módulos em sequência. É `suspend` para poder ser cancelada: entre módulos
     * checamos a corrotina, então sair da tela no meio da varredura interrompe o trabalho em
     * vez de continuar consumindo CPU/bateria até o fim.
     */
    suspend fun runAll(
        onProgress: (done: Int, total: Int, label: String) -> Unit
    ): List<ScanCheck> {
        val checks = mutableListOf<ScanCheck>()
        val modules: List<Pair<String, () -> List<ScanCheck>>> = listOf(
            "Verificando bateria" to {
                BatteryDiagnostic(context).check()
            },
            "Medindo consumo de bateria" to {
                BatteryUsageDiagnostic(context).check()
            },
            "Verificando memória" to {
                MemoryDiagnostic(context).check()
            },
            "Verificando armazenamento" to {
                StorageDiagnostic(context).check()
            },
            "Verificando rede" to {
                NetworkDiagnostic(context).check()
            },
            "Analisando CPU" to {
                CpuDiagnostic().check()
            },
            "Verificando sensores" to {
                SensorsDiagnostic(context).check()
            },
            "Analisando aplicativos" to {
                AppDiagnostic(context).check()
            },
            "Verificando falhas recentes" to {
                CrashDiagnostic(context).check()
            },
            "Verificando integridade dos pacotes" to {
                PackageIntegrityDiagnostic(context).check()
            },
            "Verificando integridade do sistema" to {
                SystemIntegrityDiagnostic().check()
            },
            "Procurando apps ocultos e malware" to {
                SecurityDiagnostic(context).check()
            }
        )

        val totalModules = modules.size
        modules.forEachIndexed { index, (label, block) ->
            currentCoroutineContext().ensureActive()
            onProgress(index, totalModules, label)
            checks += try {
                block()
            } catch (e: Exception) {
                listOf(
                    ScanCheckBuilder.info(
                        "module_$index", ScanCategory.SYSTEM, label,
                        "Verificação interrompida: ${e.javaClass.simpleName}."
                    )
                )
            }
        }
        onProgress(totalModules, totalModules, "Varredura concluída")
        return checks
    }
}
