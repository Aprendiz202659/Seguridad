package com.seguridadnacional.seguridad

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import java.util.Calendar

/**
 * Mide el consumo de datos del equipo (móviles y Wi-Fi) y por aplicación.
 * Si el equipo es Device Owner, Android permite consultarlo sin pedir permisos al usuario.
 * Las cifras por app son aproximadas: el sistema las agrupa en intervalos de 2 horas.
 */
object ConsumoDatos {
    private const val UMBRAL_BLOQUEADA_KB = 300L          // una app bloqueada no debería gastar nada
    private const val VENTANA_MS = 2 * 60 * 60 * 1000L    // se mira lo gastado en las últimas 2 horas

    private fun inicioDia(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun inicioMes(): Long = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun mb(bytes: Long): Double = Math.round(bytes / 1048576.0 * 10) / 10.0

    private fun total(nsm: NetworkStatsManager, tipo: Int, desde: Long, hasta: Long): Long = try {
        val b = nsm.querySummaryForDevice(tipo, if (tipo == ConnectivityManager.TYPE_WIFI) "" else null, desde, hasta)
        b.rxBytes + b.txBytes
    } catch (e: Exception) { 0L }

    private fun porUid(nsm: NetworkStatsManager, desde: Long, hasta: Long, wifi: Boolean = false): Map<Int, Long> {
        val mapa = mutableMapOf<Int, Long>()
        val st = if (wifi) nsm.querySummary(ConnectivityManager.TYPE_WIFI, "", desde, hasta)
                 else nsm.querySummary(ConnectivityManager.TYPE_MOBILE, null, desde, hasta)
        try {
            val b = NetworkStats.Bucket()
            while (st.hasNextBucket()) {
                st.getNextBucket(b)
                mapa[b.uid] = (mapa[b.uid] ?: 0L) + b.rxBytes + b.txBytes
            }
        } finally { st.close() }
        return mapa
    }

    /** Devuelve el resumen listo para enviar a Firestore, o null si el sistema no permite medir. */
    fun calcular(ctx: Context): Map<String, Any>? = try {
        val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        val pm = ctx.packageManager
        val ahora = System.currentTimeMillis()
        val dia = inicioDia()
        val hoy = porUid(nsm, dia, ahora)
        val recienteMovil = porUid(nsm, ahora - VENTANA_MS, ahora)
        // Wi-Fi también cuenta para detectar apps bloqueadas que siguen usando red
        val recienteWifi = runCatching { porUid(nsm, ahora - VENTANA_MS, ahora, true) }.getOrDefault(emptyMap())
        val reciente = (recienteMovil.keys + recienteWifi.keys).associateWith { (recienteMovil[it] ?: 0L) + (recienteWifi[it] ?: 0L) }

        fun nombre(p: String): String = try {
            pm.getApplicationLabel(pm.getApplicationInfo(p, PackageManager.MATCH_UNINSTALLED_PACKAGES)).toString()
        } catch (e: Exception) { p }

        val porPaquete = mutableMapOf<String, Long>()
        hoy.forEach { (uid, bytes) ->
            pm.getPackagesForUid(uid)?.firstOrNull()?.let { porPaquete[it] = (porPaquete[it] ?: 0L) + bytes }
        }
        val top = porPaquete.entries.sortedByDescending { it.value }.take(10)
            .map { mapOf("p" to it.key, "n" to nombre(it.key), "mb" to mb(it.value)) }

        val consumiendo = PolicyManager(ctx).bloqueadasActuales().mapNotNull { p ->
            val uid = try {
                pm.getApplicationInfo(p, PackageManager.MATCH_UNINSTALLED_PACKAGES).uid
            } catch (e: Exception) { return@mapNotNull null }
            val kb = (reciente[uid] ?: 0L) / 1024
            if (kb >= UMBRAL_BLOQUEADA_KB) mapOf("p" to p, "n" to nombre(p), "kb" to kb) else null
        }

        mapOf(
            "actualizado" to ahora,
            "movilHoyMB" to mb(total(nsm, ConnectivityManager.TYPE_MOBILE, dia, ahora)),
            "movilMesMB" to mb(total(nsm, ConnectivityManager.TYPE_MOBILE, inicioMes(), ahora)),
            "wifiHoyMB" to mb(total(nsm, ConnectivityManager.TYPE_WIFI, dia, ahora)),
            "apps" to top,
            "bloqueadasConsumiendo" to consumiendo
        )
    } catch (e: Exception) {
        mapOf("actualizado" to System.currentTimeMillis(), "error" to (e.message ?: e.javaClass.simpleName))
    }
}
