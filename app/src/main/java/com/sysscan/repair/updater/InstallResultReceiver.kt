package com.sysscan.repair.updater

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import com.sysscan.repair.R

class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION && status != PackageInstaller.STATUS_SUCCESS) {
            // Antes as falhas eram ignoradas e o usuário não sabia por que a atualização
            // não aconteceu (assinatura incompatível, espaço, downgrade...).
            val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                ?: context.getString(android.R.string.unknownName)
            val message = context.getString(R.string.update_install_error, status, detail)
            Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show()
            return
        }
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_INTENT)
            } ?: return
            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(confirm)
        }
    }

    companion object {
        const val ACTION = "com.sysscan.repair.INSTALL_RESULT"

        fun pendingIntent(context: Context, sessionId: Int): PendingIntent {
            val intent = Intent(context, InstallResultReceiver::class.java).apply {
                action = ACTION
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            return PendingIntent.getBroadcast(context, sessionId, intent, flags)
        }
    }
}
