package com.sysscan.repair.repair

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * O `fixId` emitido por um diagnóstico precisa existir no FixRegistry, senão o botão
 * "Corrigir" responde "ação de reparo desconhecida" — foi exatamente o que acontecia com
 * `network_open_settings`, usado em três itens do NetworkDiagnostic.
 */
class FixRegistryTest {

    /** Ações executadas pelo RepairEngine por id (sem abrir tela). */
    private val engineHandled = setOf("memory_optimize", "cpu_optimize", "sys_reflash")

    @Test
    fun `todo fixId do relatorio de rede existe no registro`() {
        assertNotNull(FixRegistry.resolve("network_open_settings"))
        assertNotNull(FixRegistry.resolve("network_dns_fix"))
    }

    @Test
    fun `fixId desconhecido devolve null`() {
        assertNull(FixRegistry.resolve("nao_existe"))
    }

    @Test
    fun `chave do mapa bate com o id da definicao`() {
        FixRegistry.definitions.forEach { (key, definition) ->
            assertEquals(key, definition.id)
        }
    }

    @Test
    fun `toda definicao tem uma acao real`() {
        FixRegistry.definitions.forEach { (id, definition) ->
            val hasAction = definition.openSettingsIntent != null ||
                definition.openActivityClass != null ||
                id in engineHandled
            assertTrue("$id não tem ação executável", hasAction)
        }
    }

    @Test
    fun `rotulos sao descritivos`() {
        FixRegistry.definitions.forEach { (id, definition) ->
            assertTrue("rótulo vazio em $id", definition.label.isNotBlank())
            assertTrue("rótulo curto em $id", definition.label.length >= 8)
        }
    }

    @Test
    fun `toda tela aberta por reparo tem destino mapeado`() {
        // O RepairEngine resolve a tela por um mapa estático (sem Class.forName, que quebraria
        // com ofuscação no release). Uma chave sem destino falharia só no aparelho do usuário.
        FixRegistry.definitions.values
            .mapNotNull { it.openActivityClass }
            .forEach { key ->
                assertTrue("chave fora do pacote do app: $key", key.startsWith("com.sysscan.repair."))
                assertNotNull("sem destino para $key", RepairEngine.activityTargets[key])
            }
    }

    @Test
    fun `destinos mapeados sao activities de verdade`() {
        RepairEngine.activityTargets.forEach { (key, target) ->
            assertEquals(key, target.name)
            assertTrue(
                "$key não é uma Activity",
                android.app.Activity::class.java.isAssignableFrom(target)
            )
        }
    }
}
