package com.seguridadnacional.seguridad

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

/**
 * 1) Resultado de la instalación de una actualización.
 * 2) Cuando la app ya quedó actualizada, vuelve a arrancar todo (Android la detiene al reemplazarla).
 */
class ActualizacionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Actualizador.ACCION -> {
                val estado = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
                if (estado != PackageInstaller.STATUS_SUCCESS) {
                    PolicyManager(ctx).permitirInstalacion(false)   // vuelve a cerrar las instalaciones
                    val msg = if (estado == PackageInstaller.STATUS_PENDING_USER_ACTION) "requiere confirmación manual" else intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    Storage.registrar(ctx, "Actualización no instalada: $msg")
                }
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                if (!Storage.enrolado(ctx)) return
                val p = PolicyManager(ctx)
                p.permitirInstalacion(false)
                p.applyLockdown()
                VigilanteJob.programar(ctx)
                runCatching { ctx.startForegroundService(Intent(ctx, LocationService::class.java)) }
                Storage.registrar(ctx, "Aplicación actualizada a la versión ${Actualizador.versionActual(ctx).second}")
            }
        }
    }
}
