package com.noinstause.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Volta a acompanhar o Instagram depois de reiniciar o celular ou atualizar o app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> WatcherService.start(context)
        }
    }
}
