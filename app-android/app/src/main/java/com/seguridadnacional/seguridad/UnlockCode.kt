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

    fun validar(ctx: Context, clave: ByteArray, ingresado: String): Resultado {
        val prefs = ctx.getSharedPreferences("unlock", Context.MODE_PRIVATE)
        val ahora = System.currentTimeMillis()
        if (ahora < prefs.getLong("bloqueado_hasta", 0)) return Resultado.BLOQUEADO

        val actual = ahora / 1000 / PASO_SEGUNDOS
        val ok = listOf(actual, actual - 1).any {
            MessageDigest.isEqual(generar(clave, it).toByteArray(), ingresado.toByteArray())
        }
        if (ok) { prefs.edit().putInt("fallos", 0).apply(); return Resultado.CORRECTO }

        val fallos = prefs.getInt("fallos", 0) + 1
        if (fallos >= MAX_INTENTOS) {
            prefs.edit().putInt("fallos", 0).putLong("bloqueado_hasta", ahora + BLOQUEO_MS).apply()
            return Resultado.BLOQUEADO
        }
        prefs.edit().putInt("fallos", fallos).apply()
        return Resultado.INCORRECTO
    }
}
