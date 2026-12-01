package com.quickrevive.app.capture

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Situação de cada liberação que a captura precisa. */
data class CaptureStatus(
    val listenerEnabled: Boolean,
    /** Serviço de acessibilidade que confirma as exclusões olhando a conversa no WhatsApp. */
    val screenServiceEnabled: Boolean,
    val notificationsAllowed: Boolean,
    val batteryUnrestricted: Boolean,
    val whatsappInstalled: Boolean,
)

/** Checagens e atalhos para as telas do sistema usadas no passo a passo. */
object CaptureSetup {

    fun status(context: Context) = CaptureStatus(
        listenerEnabled = WhatsAppListenerService.isEnabled(context),
        screenServiceEnabled = WhatsAppScreenService.isEnabled(context),
        notificationsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        batteryUnrestricted = context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true,
        whatsappInstalled = isInstalled(context, WhatsAppListenerService.WHATSAPP),
    )

    /** Android 13+ bloqueia o acesso a notificações para APK instalado fora da loja até o usuário liberar. */
    val needsRestrictedSettingsHint: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun listenerSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    @SuppressLint("BatteryLife")
    fun batteryIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openWhatsAppIntent(context: Context): Intent? =
        context.packageManager.getLaunchIntentForPackage(WhatsAppListenerService.WHATSAPP)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun isInstalled(context: Context, pkg: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(pkg, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
