package com.seguridadnacional.seguridad

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Cuando se abre una app de la lista, muestra una ventana que pide el código del administrador.
 * Con el código correcto la app queda disponible un rato; sin él, se vuelve al inicio.
 * Los Ajustes del sistema (si están bloqueados desde el panel) siguen devolviendo al inicio.
 */
class BloqueoService : AccessibilityService() {
    private val ultimoAviso = HashMap<String, Long>()

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || !Storage.enrolado(this)) return
        val policy = PolicyManager(this)
        if (policy.desbloqueadoTotal()) return

        if (pkg in policy.paquetesAjustes() && policy.ajustesBloqueados()) {
            performGlobalAction(GLOBAL_ACTION_HOME); return
        }
        if (pkg !in policy.bloqueadasActuales()) return
        val ahora = System.currentTimeMillis()
        if (ahora < Storage.appPermitidaHasta(this, pkg)) return      // ya ingresó el código hace poco
        if (ahora - (ultimoAviso[pkg] ?: 0L) < 1200) return             // evita abrir la ventana varias veces seguidas para la MISMA app
        ultimoAviso[pkg] = ahora
        val nombre = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() } catch (ex: Exception) { pkg }
        Storage.registrar(this, "Se pidió código para abrir: $nombre", 1)
        startActivity(Intent(this, CodigoAppActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra("pkg", pkg).putExtra("nombre", nombre))
    }

    override fun onInterrupt() {}
}
