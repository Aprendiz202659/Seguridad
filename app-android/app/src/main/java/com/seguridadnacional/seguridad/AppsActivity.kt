package com.seguridadnacional.seguridad

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.firestore.FirebaseFirestore

/** Lista de todas las apps del celular con un interruptor para bloquearlas. */
class AppsActivity : Activity() {

    private val bloqueadas = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Colores.AZUL_OSCURO
        bloqueadas += PolicyManager(this).bloqueadasActuales()

        val filas = AppsManager.instaladas(this).map { fila(it) }
        val columna = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Colores.FONDO)
            addView(cabecera())
            addView(tarjeta(
                etiqueta("Apps del equipo", 18f, negrita = true),
                etiqueta("Activa el interruptor para bloquear una aplicación.", 14f, Colores.GRIS)
            ))
            if (filas.isNotEmpty()) addView(tarjeta(*filas.toTypedArray()))
            addView(tarjeta(boton("Volver", Colores.AZUL) { finish() }))
            setPadding(0, 0, 0, dp(24))
        }
        setContentView(ScrollView(this).apply { setBackgroundColor(Colores.FONDO); addView(columna) })
    }

    private fun fila(app: AppInfo): View {
        val interruptor = Switch(this).apply {
            isChecked = app.paquete in bloqueadas
            setOnCheckedChangeListener { _, activo ->
                if (activo) bloqueadas += app.paquete else bloqueadas -= app.paquete
                guardar()
            }
        }
        val textos = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(TextView(context).apply { text = app.nombre; textSize = 16f; setTextColor(Colores.TEXTO) })
            addView(TextView(context).apply { text = app.paquete; textSize = 11f; setTextColor(Colores.GRIS) })
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            addView(textos); addView(interruptor)
        }
    }

    /** Aplica el bloqueo en el celular y lo sube a Firestore para que lo vea el panel. */
    private fun guardar() {
        val lista = bloqueadas.toList()
        PolicyManager(this).actualizarBloqueadas(lista)
        Storage.imei(this)?.let { imei ->
            FirebaseFirestore.getInstance().document("dispositivos/$imei")
                .update("appsBloqueadas", lista)
                .addOnFailureListener {
                    Toast.makeText(this, "No se pudo sincronizar con el panel", Toast.LENGTH_LONG).show()
                }
        }
    }
}
