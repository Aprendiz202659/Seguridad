package com.seguridadnacional.seguridad

import android.content.Context
import java.nio.ByteBuffer
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Código rotativo. Debe dar el mismo resultado que el panel (cambia cada hora). */
object UnlockCode {
    private const val PASO_SEGUNDOS = 3600L
    private const val MAX_INTENTOS = 5
    private const val BLOQUEO_MS = 15 * 60 * 1000L

    fun generar(claveEquipo: ByteArray, contador: Long): String {
        val msg = ByteBuffer.allocate(8).putLong(contador).array()
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(claveEquipo, "HmacSHA256")) }
        val h = mac.doFinal(msg)
        val o = h.last().toInt() and 0x0F
        val n = ((h[o].toInt() and 0x7F) shl 24) or ((h[o + 1].toInt() and 0xFF) shl 16) or
                ((h[o + 2].toInt() and 0xFF) shl 8) or (h[o + 3].toInt() and 0xFF)
        return (n % 1_000_000).toString().padStart(6, '0')
    }

    enum class Resultado { CORRECTO, INCORRECTO, BLOQUEADO }

    /** Código para abrir apps / entrar a la configuración. Vale la hora actual y la anterior. */
    fun validar(ctx: Context, clave: ByteArray, ingresado: String): Resultado =
        comprobar(ctx, clave, ingresado, "", 1, "fallos", "bloqueado_hasta")

    /**
     * Código para ACCIONES DESTRUCTIVAS (desactivar la protección). Clave derivada aparte
     * (separación de dominio): el código que se le dice al guarda para abrir una app NO sirve aquí.
     * Solo vale la hora actual y tiene su propio contador de fallos.
     */
    fun validarDesactivar(ctx: Context, clave: ByteArray, ingresado: String): Resultado =
        comprobar(ctx, clave, ingresado, DOMINIO_DESACTIVAR, 0, "fallos_des", "bloqueado_des")

    const val DOMINIO_DESACTIVAR = "release-v1"

    fun subclave(clave: ByteArray, dominio: String): ByteArray {
        if (dominio.isEmpty()) return clave
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(clave, "HmacSHA256")) }
        return mac.doFinal(dominio.toByteArray())
    }

    private fun comprobar(ctx: Context, clave: ByteArray, ingresado: String, dominio: String,
                          atras: Int, kFallos: String, kBloqueo: String): Resultado {
        val prefs = ctx.getSharedPreferences("unlock", Context.MODE_PRIVATE)
        val ahora = System.currentTimeMillis()
        if (ahora < prefs.getLong(kBloqueo, 0)) return Resultado.BLOQUEADO

        val k = subclave(clave, dominio)
        val actual = ahora / 1000 / PASO_SEGUNDOS
        val ok = (0..atras).any {
            MessageDigest.isEqual(generar(k, actual - it).toByteArray(), ingresado.toByteArray())
        }
        if (ok) { prefs.edit().putInt(kFallos, 0).apply(); return Resultado.CORRECTO }

        val fallos = prefs.getInt(kFallos, 0) + 1
        if (fallos >= MAX_INTENTOS) {
            prefs.edit().putInt(kFallos, 0).putLong(kBloqueo, ahora + BLOQUEO_MS).apply()
            return Resultado.BLOQUEADO
        }
        prefs.edit().putInt(kFallos, fallos).apply()
        return Resultado.INCORRECTO
    }
}
