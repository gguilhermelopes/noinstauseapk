package com.noinstause.service

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.provider.Settings

/**
 * Liga e desliga o próprio serviço de acessibilidade. Apps de banco (o Nubank, por exemplo) recusam
 * abrir enquanto há um serviço de acessibilidade ligado de um app instalado fora da Play. No modo
 * automático, o serviço só fica ligado enquanto o Instagram está na frente.
 *
 * Precisa de WRITE_SECURE_SETTINGS, concedida uma vez pelo adb:
 *   adb shell pm grant com.noinstause android.permission.WRITE_SECURE_SETTINGS
 * e do acesso ao uso, para o [WatcherService] saber quando o Instagram vem para a frente.
 */
object AccessibilityToggle {

    fun component(context: Context) = ComponentName(context, InstaGuardService::class.java)

    fun canWriteSettings(context: Context) =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Modo automático pronto: o serviço liga com o Instagram e desliga fora dele. */
    fun autoModeReady(context: Context) = canWriteSettings(context) && hasUsageAccess(context)

    fun isEnabled(context: Context): Boolean {
        val expected = component(context)
        return enabledServices(context).any { ComponentName.unflattenFromString(it) == expected }
    }

    fun enable(context: Context) {
        if (!canWriteSettings(context) || isEnabled(context)) return
        val services = enabledServices(context) + component(context).flattenToString()
        val resolver = context.contentResolver
        Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, services.joinToString(":"))
        Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
    }

    fun disable(context: Context) {
        if (!canWriteSettings(context) || !isEnabled(context)) return
        val expected = component(context)
        val services = enabledServices(context).filter { ComponentName.unflattenFromString(it) != expected }
        Settings.Secure.putString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            services.joinToString(":"),
        )
    }

    /** Launchers instalados: o carrossel de apps recentes também pertence a eles. */
    fun homePackages(context: Context): Set<String> =
        context.packageManager
            .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }
            .toSet()

    private fun enabledServices(context: Context): List<String> =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(':')
            ?.filter { it.isNotBlank() }
            .orEmpty()
}
