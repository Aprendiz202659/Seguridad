package com.seguridadnacional.seguridad

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Storage.enrolado(context)) {
            PolicyManager(context).applyLockdown()
            VigilanteJob.programar(context)
            context.startForegroundService(Intent(context, LocationService::class.java))
        }
    }
}
