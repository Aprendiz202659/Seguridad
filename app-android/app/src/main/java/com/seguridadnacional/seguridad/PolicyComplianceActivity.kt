package com.seguridadnacional.seguridad

import android.app.Activity
import android.os.Bundle

/** Último paso de la configuración con QR de fábrica: concede los permisos base y deja la app lista para escanear el QR del equipo. */
class PolicyComplianceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PolicyManager(this).concederPermisosBase()
        setResult(RESULT_OK)
        finish()
    }
}
