package com.sysscan.repair.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Heurísticas de segurança: qualquer mudança de peso, de limiar ou de falso positivo
 * aparece aqui. Os casos legítimos estão tão cobertos quanto os suspeitos, porque falso
 * positivo é o pior defeito possível numa tela de "verificar vírus".
 */
class RiskRulesTest {

    private val safeApkPath = "/data/app/~~abc123/com.example.app-1/base.apk"

    private fun profile(
        packageName: String = "com.example.app",
        label: String = "App Exemplo",
        isSystemApp: Boolean = false,
        hasLauncher: Boolean = true,
        permissions: Set<String> = emptySet(),
        accessibilityEnabled: Boolean = false,
        notificationListener: Boolean = false,
        isKeyboard: Boolean = false,
        deviceAdmin: Boolean = false,
        drawOverlays: Boolean = false,
        installer: RiskRules.InstallerKind = RiskRules.InstallerKind.STORE,
        installerPackage: String? = "com.android.vending",
        debuggable: Boolean = false,
        targetSdk: Int = 34,
        apkPath: String = safeApkPath,
        foregroundMs: Long = 0L,
        batteryShare: Double? = null
    ) = RiskRules.Profile(
        packageName = packageName,
        label = label,
        isSystemApp = isSystemApp,
        hasLauncher = hasLauncher,
        permissions = permissions,
        accessibilityEnabled = accessibilityEnabled,
        notificationListener = notificationListener,
        isKeyboard = isKeyboard,
        deviceAdmin = deviceAdmin,
        drawOverlays = drawOverlays,
        installer = installer,
        installerPackage = installerPackage,
        debuggable = debuggable,
        targetSdk = targetSdk,
        apkPath = apkPath,
        foregroundMs = foregroundMs,
        batteryShare = batteryShare
    )

    private fun ids(profile: RiskRules.Profile) = RiskRules.evaluate(profile).map { it.id }

    @Test
    fun `app comum da loja nao gera nenhum indicio`() {
        val signals = RiskRules.evaluate(profile())
        assertTrue("indícios inesperados: ${signals.map { it.id }}", signals.isEmpty())
        assertEquals(0, RiskRules.score(signals))
        assertEquals(RiskLevel.CLEAN, RiskRules.levelFor(0))
    }

    @Test
    fun `app sem icone gera indicio de oculto`() {
        assertTrue("hidden" in ids(profile(hasLauncher = false)))
    }

    @Test
    fun `app oculto com uso recente dispara o indicio de uso`() {
        val withoutUsage = ids(profile(hasLauncher = false))
        val withUsage = ids(profile(hasLauncher = false, foregroundMs = 120_000L))
        assertFalse("hidden_used" in withoutUsage)
        assertTrue(
            "a regra depende de foregroundMs preenchido pelo SecurityScanner",
            "hidden_used" in withUsage
        )
    }

    @Test
    fun `app oculto consumindo bateria ganha indicio proprio`() {
        val ids = ids(profile(hasLauncher = false, batteryShare = 12.0))
        assertTrue("hidden_battery" in ids)
    }

    @Test
    fun `nome de app famoso em pacote diferente vira imitacao`() {
        val ids = ids(profile(packageName = "com.fake.zap", label = "WhatsApp GB"))
        assertTrue("imitation_mod" in ids)
    }

    @Test
    fun `app original da marca nao e marcado como imitacao`() {
        val ids = ids(profile(packageName = "com.whatsapp", label = "WhatsApp"))
        assertFalse("imitation_mod" in ids)
        assertFalse("imitation_name" in ids)
    }

    @Test
    fun `poderes de vigilancia com dados pessoais formam a combinacao de espiao`() {
        val ids = ids(
            profile(
                accessibilityEnabled = true,
                permissions = setOf("android.permission.READ_SMS")
            )
        )
        assertTrue("accessibility" in ids)
        assertTrue("sms" in ids)
        assertTrue("spy_combo" in ids)
    }

    @Test
    fun `teclado de terceiros e sinalizado mas nao como permissao sensivel`() {
        val ids = ids(profile(label = "Teclado Rápido", isKeyboard = true))
        assertTrue("keyboard" in ids)
        assertFalse("many_permissions" in ids)
    }

    @Test
    fun `permissoes BIND nao contam como permissao sensivel de runtime`() {
        val permissions = setOf(
            "android.permission.BIND_ACCESSIBILITY_SERVICE",
            "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
            "android.permission.CAMERA"
        )
        assertEquals(
            listOf("android.permission.CAMERA"),
            RiskRules.dangerousPermissions(permissions)
        )
        assertEquals(
            listOf(
                "android.permission.BIND_ACCESSIBILITY_SERVICE",
                "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"
            ),
            RiskRules.specialPermissions(permissions)
        )
    }

    @Test
    fun `muitas permissoes sensiveis geram indicio`() {
        val many = setOf(
            "android.permission.READ_SMS",
            "android.permission.SEND_SMS",
            "android.permission.READ_CALL_LOG",
            "android.permission.CALL_PHONE",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.READ_CONTACTS",
            "android.permission.CAMERA"
        )
        assertTrue("many_permissions" in ids(profile(permissions = many)))
    }

    @Test
    fun `apk fora das pastas de instalacao e sinalizado`() {
        val ids = ids(profile(apkPath = "/sdcard/Download/app.apk"))
        assertTrue("apk_path" in ids)
    }

    @Test
    fun `instalado por outro app e sinalizado como origem suspeita`() {
        val ids = ids(
            profile(
                installer = RiskRules.InstallerKind.THIRD_PARTY,
                installerPackage = "com.exemplo.instalador"
            )
        )
        assertTrue("installer_app" in ids)
    }

    @Test
    fun `score satura em 100`() {
        val worst = profile(
            hasLauncher = false,
            label = "WhatsApp mspy gb",
            permissions = setOf(
                "android.permission.READ_SMS",
                "android.permission.READ_CALL_LOG",
                "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.REQUEST_INSTALL_PACKAGES",
                "android.permission.SYSTEM_ALERT_WINDOW",
                "android.permission.RECORD_AUDIO"
            ),
            accessibilityEnabled = true,
            notificationListener = true,
            deviceAdmin = true,
            installer = RiskRules.InstallerKind.UNKNOWN,
            installerPackage = null,
            debuggable = true,
            targetSdk = 19,
            apkPath = "/sdcard/evil.apk"
        )
        assertEquals(100, RiskRules.score(RiskRules.evaluate(worst)))
        assertEquals(RiskLevel.CRITICAL, RiskRules.levelFor(100))
    }

    @Test
    fun `niveis acompanham as faixas de score`() {
        assertEquals(RiskLevel.CLEAN, RiskRules.levelFor(0))
        assertEquals(RiskLevel.LOW, RiskRules.levelFor(1))
        assertEquals(RiskLevel.MEDIUM, RiskRules.levelFor(SecurityScanReport.SUSPICIOUS_SCORE))
        assertEquals(RiskLevel.HIGH, RiskRules.levelFor(45))
        assertEquals(RiskLevel.CRITICAL, RiskRules.levelFor(70))
    }
}
