package com.sysscan.repair.repair

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.sysscan.repair.battery.BatteryUsageActivity
import com.sysscan.repair.security.SecurityActivity

data class FixDefinition(
    val id: String,
    val label: String,
    val openSettingsIntent: String? = null,
    /**
     * Chave da tela do próprio app aberta por esta ação (ex.: consumo por app).
     * Resolvida pelo mapa estático [RepairEngine.activityTargets], nunca por `Class.forName`.
     */
    val openActivityClass: String? = null
)

data class FixResult(
    val success: Boolean,
    val message: String
)

object FixRegistry {

    val definitions: Map<String, FixDefinition> = mapOf(
        "battery_charge" to FixDefinition(
            "battery_charge", "Abrir configurações de bateria", openSettingsIntent =
            Settings.ACTION_BATTERY_SAVER_SETTINGS
        ),
        "memory_optimize" to FixDefinition(
            "memory_optimize", "Otimizar memória agora"
        ),
        "cpu_optimize" to FixDefinition(
            "cpu_optimize", "Otimizar processos em segundo plano"
        ),
        "storage_clean" to FixDefinition(
            "storage_clean", "Abrir configurações de armazenamento", openSettingsIntent =
            Settings.ACTION_INTERNAL_STORAGE_SETTINGS
        ),
        "network_dns_fix" to FixDefinition(
            "network_dns_fix", "Abrir configurações de rede", openSettingsIntent =
            Settings.ACTION_WIFI_SETTINGS
        ),
        // Usado pelo NetworkDiagnostic quando não há rede ativa/sem internet.
        "network_open_settings" to FixDefinition(
            "network_open_settings", "Abrir configurações de rede", openSettingsIntent =
            Settings.ACTION_WIRELESS_SETTINGS
        ),
        "sensor_verify" to FixDefinition(
            "sensor_verify", "Verificar sensores", openSettingsIntent =
            Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS
        ),
        "apps_clear" to FixDefinition(
            "apps_clear", "Gerenciar aplicativos", openSettingsIntent =
            Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS
        ),
        "apps_cleanup" to FixDefinition(
            "apps_cleanup", "Revisar aplicativos instalados", openSettingsIntent =
            Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS
        ),
        "apps_permission_fix" to FixDefinition(
            "apps_permission_fix", "Revisar permissões dos apps", openSettingsIntent =
            Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS
        ),
        "apps_stability_fix" to FixDefinition(
            "apps_stability_fix", "Abrir configurações de aplicativos", openSettingsIntent =
            Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS
        ),
        "usage_grant" to FixDefinition(
            "usage_grant", "Conceder acesso ao uso de aplicativos", openSettingsIntent =
            Settings.ACTION_USAGE_ACCESS_SETTINGS
        ),
        "security_open" to FixDefinition(
            "security_open", "Abrir varredura de segurança",
            openActivityClass = "com.sysscan.repair.security.SecurityActivity"
        ),
        "security_a11y" to FixDefinition(
            "security_a11y", "Revisar acessibilidade dos apps", openSettingsIntent =
            Settings.ACTION_ACCESSIBILITY_SETTINGS
        ),
        "battery_apps_open" to FixDefinition(
            "battery_apps_open", "Ver ranking de consumo por app",
            openActivityClass = "com.sysscan.repair.battery.BatteryUsageActivity"
        ),
        "call_mode_open" to FixDefinition(
            "call_mode_open", "Abrir consumo e Modo chamada",
            openActivityClass = "com.sysscan.repair.battery.BatteryUsageActivity"
        ),
        "battery_settings" to FixDefinition(
            "battery_settings", "Abrir economia de bateria", openSettingsIntent =
            Settings.ACTION_BATTERY_SAVER_SETTINGS
        ),
        "battery_optimize_settings" to FixDefinition(
            "battery_optimize_settings", "Revisar otimização de bateria", openSettingsIntent =
            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
        ),
        "pkg_fix" to FixDefinition(
            "pkg_fix", "Reinstalar os aplicativos corrompidos",
            openSettingsIntent = Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS
        ),
        "sys_reflash" to FixDefinition(
            "sys_reflash", "Instalar ROM original (via recovery)"
        )
    )

    fun resolve(fixId: String): FixDefinition? = definitions[fixId]
}

class RepairEngine(private val context: Context) {

    companion object {
        /**
         * Telas do próprio app abertas por um reparo, por chave de [FixDefinition.openActivityClass].
         * É um mapa estático de propósito: `Class.forName("...")` usa o nome da classe como
         * string, e no release (R8/minify) esse nome é ofuscado — a ação falharia só no aparelho.
         */
        internal val activityTargets: Map<String, Class<out Activity>> = mapOf(
            "com.sysscan.repair.security.SecurityActivity" to SecurityActivity::class.java,
            "com.sysscan.repair.battery.BatteryUsageActivity" to BatteryUsageActivity::class.java
        )
    }

    fun execute(fixId: String): FixResult {
        val def = FixRegistry.resolve(fixId) ?: return FixResult(
            false, "Ação de reparo desconhecida."
        )

        return when {
            def.openActivityClass != null -> openActivity(def)
            def.openSettingsIntent != null -> openSettings(def)
            fixId == "memory_optimize" || fixId == "cpu_optimize" -> killBackgroundProcesses()
            fixId == "sys_reflash" -> FixResult(
                false,
                "Reinstalar a ROM é uma ação manual pelo modo de recuperação (recovery). " +
                    "Só é necessária se o aparelho não ligar ou apresentar falhas graves."
            )
            else -> FixResult(false, "Ação de reparo não executável automaticamente.")
        }
    }

    private fun openSettings(def: FixDefinition): FixResult {
        val action = def.openSettingsIntent ?: return FixResult(false, "Destino não definido.")
        return try {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            FixResult(true, "Configurações abertas.")
        } catch (e: Exception) {
            FixResult(false, "Não foi possível abrir as configurações: ${e.message}")
        }
    }

    private fun openActivity(def: FixDefinition): FixResult {
        val className = def.openActivityClass ?: return FixResult(false, "Tela não definida.")
        // Referência estática em vez de Class.forName: com minify/R8 o nome da classe é
        // ofuscado e a string deixaria de resolver só no aparelho do usuário.
        val target = activityTargets[className]
            ?: return FixResult(false, "Tela não disponível nesta versão do app.")
        return try {
            val intent = Intent(context, target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            FixResult(true, "Abrindo consumo de bateria por app.")
        } catch (e: Exception) {
            FixResult(false, "Não foi possível abrir a tela: ${e.javaClass.simpleName}.")
        }
    }

    private fun killBackgroundProcesses(): FixResult {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val processes = am.runningAppProcesses ?: emptyList()
            var killed = 0
            for (proc in processes) {
                try {
                    if (proc.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
                        am.killBackgroundProcesses(proc.processName)
                        killed++
                    }
                } catch (_: Exception) {
                    // processo sem permissão para encerrar
                }
            }
            FixResult(true, "$killed processo(s) em segundo plano encerrado(s).")
        } catch (e: Exception) {
            FixResult(false, "Não foi possível otimizar: ${e.message}")
        }
    }
}
