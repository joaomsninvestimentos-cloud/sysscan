package com.sysscan.repair.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(
    val latestVersion: String,
    val downloadUrl: String,
    val notes: String
)

sealed class UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(val installed: String, val latest: String) : UpdateCheckResult()
    data class Failed(val reason: String) : UpdateCheckResult()
}

/** Desfecho da tentativa de instalar o APK baixado. */
sealed class InstallOutcome {
    /** O instalador do sistema foi acionado (o usuário ainda precisa confirmar). */
    data object Started : InstallOutcome()

    /** O APK baixado não tem a mesma assinatura do app instalado: foi recusado. */
    data object SignatureMismatch : InstallOutcome()

    /** Arquivo ausente/vazio ou não é um APK do SysScan. */
    data object InvalidFile : InstallOutcome()

    data class Failed(val reason: String) : InstallOutcome()
}

object UpdateChecker {

    const val GITHUB_REPO = "joaomsninvestimentos-cloud/sysscan"

    private const val API_URL = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
    private const val USER_AGENT = "SysScan-Android"

    /** Limite de tamanho do APK de atualização (proteção contra download inesperado). */
    private const val MAX_APK_BYTES = 120L * 1024 * 1024

    /**
     * Hosts aceitos em toda a cadeia de requisições. O GitHub redireciona o download do
     * asset para hosts de conteúdo; qualquer outro destino é recusado.
     */
    private val ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "codeload.github.com"
    )

    fun check(context: Context): UpdateCheckResult {
        val current = currentVersion(context)
            ?: return UpdateCheckResult.Failed("Versão instalada desconhecida")
        val body = fetch(API_URL)
            ?: return UpdateCheckResult.Failed("Sem resposta do GitHub")
        return try {
            val json = JSONObject(body)
            val tag = json.optString("tag_name").removePrefix("v")
            if (tag.isBlank()) {
                return UpdateCheckResult.Failed("Release sem tag")
            }
            val notes = json.optString("body", "")
            val downloadUrl = json.optJSONArray("assets")?.let { assets ->
                (0 until assets.length()).firstNotNullOfOrNull { i ->
                    val asset = assets.getJSONObject(i)
                    if (asset.optString("name").endsWith(".apk")) {
                        asset.optString("browser_download_url")
                    } else null
                }
            }
            if (downloadUrl.isNullOrBlank()) {
                return UpdateCheckResult.Failed("Release sem APK anexado")
            }
            if (compareVersions(tag, current) <= 0) {
                UpdateCheckResult.UpToDate(current, tag)
            } else {
                UpdateCheckResult.Available(UpdateInfo(tag, downloadUrl, notes))
            }
        } catch (e: Exception) {
            UpdateCheckResult.Failed(e.message ?: "Falha ao ler a Release")
        }
    }

    fun downloadApk(context: Context, url: String, onResult: (Result<File>) -> Unit) {
        Thread {
            try {
                val file = File(context.cacheDir, "sysscan-update.apk")
                if (file.exists()) file.delete()
                val conn = openFollowing(url)
                if (conn.responseCode !in 200..299) {
                    onResult(Result.failure(Exception("Download HTTP ${conn.responseCode}")))
                    return@Thread
                }
                val declared = conn.contentLengthLong
                if (declared > MAX_APK_BYTES) {
                    onResult(Result.failure(Exception("APK maior que o limite permitido")))
                    return@Thread
                }
                conn.inputStream.use { input ->
                    file.outputStream().use { output ->
                        copyLimited(input, output, MAX_APK_BYTES)
                    }
                }
                if (file.length() == 0L) {
                    onResult(Result.failure(Exception("Arquivo de atualização vazio")))
                } else {
                    onResult(Result.success(file))
                }
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }.start()
    }

    private fun copyLimited(input: InputStream, output: java.io.OutputStream, limit: Long) {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) throw IllegalStateException("APK maior que o limite permitido")
            output.write(buffer, 0, read)
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    /**
     * Instala o APK baixado **somente** se ele for o mesmo app assinado com a mesma chave do
     * app instalado. Sem essa checagem, qualquer release comprometida (ou um APK trocado no
     * cache) viraria execução de código no aparelho.
     */
    fun installApk(context: Context, file: File): InstallOutcome {
        if (!file.exists() || file.length() == 0L) return InstallOutcome.InvalidFile
        if (!archiveMatchesInstalledSignature(context, file)) {
            return InstallOutcome.SignatureMismatch
        }
        return try {
            installViaSession(context, file)
            InstallOutcome.Started
        } catch (e: Exception) {
            if (installViaIntent(context, file)) {
                InstallOutcome.Started
            } else {
                InstallOutcome.Failed(e.javaClass.simpleName)
            }
        }
    }

    /**
     * Compara a assinatura do APK baixado com a do app instalado.
     * Aceita rotação de chave (basta uma assinatura em comum entre os conjuntos).
     */
    fun archiveMatchesInstalledSignature(context: Context, file: File): Boolean {
        val installed = runCatching {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            certificateHashes(
                context.packageManager.getPackageInfo(context.packageName, flags)
            )
        }.getOrNull() ?: return false

        val archive = runCatching {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
                ?: return false
            if (info.packageName != context.packageName) return false
            certificateHashes(info)
        }.getOrNull() ?: return false

        return installed.intersect(archive).isNotEmpty()
    }

    private fun certificateHashes(info: PackageInfo?): Set<String>? {
        if (info == null) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return null
            val signers = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            return signers?.mapNotNull { signature ->
                signature?.toByteArray()?.let { sha256Hex(it) }
            }?.toSet()
        }
        @Suppress("DEPRECATION")
        val signatures = info.signatures ?: return null
        return signatures.mapNotNull { signature ->
            signature?.toByteArray()?.let { sha256Hex(it) }
        }.toSet()
    }

    private fun sha256Hex(value: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(value).joinToString("") { "%02x".format(it) }

    private fun installViaSession(context: Context, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("sysscan.apk", 0, file.length()).use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                session.fsync(out)
            }
            session.commit(InstallResultReceiver.pendingIntent(context, sessionId).intentSender)
        }
    }

    private fun installViaIntent(context: Context, file: File): Boolean = try {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_RETURN_RESULT, true)
        }
        val installers = linkedSetOf(
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.miui.packageinstaller",
            "com.miui.global.packageinstaller"
        )
        val resInfo = context.packageManager.queryIntentActivities(intent, 0)
        for (info in resInfo) {
            installers.add(info.activityInfo.packageName)
        }
        for (pkg in installers) {
            try {
                context.grantUriPermission(
                    pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    fun currentVersion(context: Context): String? = try {
        context.packageManager.getPackageInfo(context.packageName, 0)
            .versionName
            ?.substringBefore("-debug")
            ?.substringBefore("-")
    } catch (e: Exception) {
        null
    }

    private fun fetch(url: String): String? = try {
        val conn = openFollowing(url)
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        if (conn.responseCode == 200) {
            conn.inputStream.bufferedReader().use { it.readText() }
        } else {
            null
        }
    } catch (e: Exception) {
        null
    }

    /**
     * Abre a URL seguindo redirecionamentos **apenas** para hosts conhecidos do GitHub e
     * somente por HTTPS. Antes, qualquer `Location` era seguido, então um redirect podia
     * levar o download para fora do domínio oficial.
     */
    private fun openFollowing(startUrl: String): HttpURLConnection {
        var current = startUrl
        repeat(6) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "*/*")
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            val code = conn.responseCode
            if (code in 300..399) {
                val next = conn.getHeaderField("Location")
                    ?: return conn
                conn.disconnect()
                val resolved = if (next.startsWith("http")) next else URL(URL(current), next).toString()
                val parsed = URL(resolved)
                if (parsed.protocol != "https" || parsed.host !in ALLOWED_HOSTS) {
                    throw IllegalStateException("Redirecionamento não permitido: ${parsed.host}")
                }
                current = resolved
            } else {
                return conn
            }
        }
        throw IllegalStateException("Muitos redirecionamentos")
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = a.split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
