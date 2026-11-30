package com.seguridadnacional.seguridad

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

/**
 * Trae del servidor la lista de apps bloqueadas y la aplica, sin depender de que el servicio de reporte esté vivo.
 * Se usa al abrir la app y desde el vigilante, así un cambio hecho en el panel nunca se queda sin aplicar.
 */
object Sincronizador {
    fun ahora(ctx: Context, alTerminar: (() -> Unit)? = null) {
        val imei = Storage.imei(ctx) ?: return
        val app = ctx.applicationContext
        fun traer() {
            FirebaseFirestore.getInstance().document("dispositivos/$imei").get(Source.SERVER).addOnSuccessListener { d ->
                @Suppress("UNCHECKED_CAST")
                val lista = d.get("appsBloqueadas") as? List<String>
                if (Storage.listaPendiente(app)) {
                    // El administrador cambió la lista desde el celular y aún no llegó al servidor: se sube la local
                    val local = Storage.bloqueadas(app)
                    if (local != null) FirebaseFirestore.getInstance().document("dispositivos/$imei")
                        .update("appsBloqueadas", local).addOnSuccessListener { Storage.marcarListaPendiente(app, false) }
                } else if (lista != null) {
                    PolicyManager(app).actualizarBloqueadas(lista)
                    Storage.registrar(app, "Lista de apps sincronizada con el panel", 5)
                }
                alTerminar?.invoke()
            }
        }
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) traer()
        else auth.signInWithEmailAndPassword(Storage.email(app) ?: return, Storage.password(app) ?: return).addOnSuccessListener { traer() }
    }
}
