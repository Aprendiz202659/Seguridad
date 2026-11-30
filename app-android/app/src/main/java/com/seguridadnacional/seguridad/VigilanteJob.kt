package com.seguridadnacional.seguridad

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Vigilante: cada ~15 minutos (mínimo que permite Android) vuelve a aplicar las políticas
 * y a arrancar el servicio de reporte si el sistema lo cerró. Sobrevive a los reinicios.
 */
class VigilanteJob : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        if (Storage.enrolado(this)) {
            Actualizador.revisar(this)
            Sincronizador.ahora(this)   // primero lo que dice el panel
            PolicyManager(this).applyLockdown()   // reaplica bloqueos y vuelve a ocultar Ajustes si venció la ventana
            runCatching { startForegroundService(Intent(this, LocationService::class.java)) }
        }
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false

    companion object {
        private const val ID = 1001

        fun programar(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java) ?: return
            if (js.getPendingJob(ID) != null) return
            val info = JobInfo.Builder(ID, ComponentName(ctx, VigilanteJob::class.java))
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build()
            js.schedule(info)
        }
    }
}
