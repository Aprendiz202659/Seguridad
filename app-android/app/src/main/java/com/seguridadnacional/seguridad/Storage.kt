package com.seguridadnacional.seguridad

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

/** Datos del equipo guardados cifrados (Android Keystore). */
object Storage {
    @Volatile private var cached: SharedPreferences? = null

    private fun prefs(ctx: Context): SharedPreferences =
        cached ?: synchronized(this) {
            cached ?: run {
                val key = MasterKey.Builder(ctx.applicationContext)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
                EncryptedSharedPreferences.create(
                    ctx.applicationContext, "seguridad_secure", key,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                ).also { cached = it }
            }
        }

    fun guardarEnrolamiento(ctx: Context, imei: String, email: String, password: String, claveB64: String) {
        prefs(ctx).edit()
            .putString("imei", imei).putString("email", email)
            .putString("password", password).putString("clave", claveB64).apply()
    }

    fun imei(ctx: Context) = prefs(ctx).getString("imei", null)
    fun email(ctx: Context) = prefs(ctx).getString("email", null)
    fun password(ctx: Context) = prefs(ctx).getString("password", null)
    fun claveEquipo(ctx: Context): ByteArray? =
        prefs(ctx).getString("clave", null)?.let { Base64.decode(it, Base64.DEFAULT) }
    fun enrolado(ctx: Context) = imei(ctx) != null

    /** Se guarda como texto JSON: así una lista VACÍA (todo desbloqueado) no se confunde con «sin lista» y no vuelve a la de fábrica. */
    fun guardarBloqueadas(ctx: Context, lista: List<String>) =
        prefs(ctx).edit().putString("bloqueadas_json", JSONArray(lista.distinct()).toString()).apply()
    /** true mientras la lista editada en el celular aún no llegó al servidor: el servidor no debe pisarla. */
    fun listaPendiente(ctx: Context) = prefs(ctx).getBoolean("lista_pendiente", false)
    fun marcarListaPendiente(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean("lista_pendiente", v).apply()
    fun bloqueadas(ctx: Context): List<String>? {
        prefs(ctx).getString("bloqueadas_json", null)?.let { js ->
            return runCatching { JSONArray(js).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrNull()
        }
        return prefs(ctx).getStringSet("bloqueadas", null)?.toList()   // versión anterior
    }

    fun marcarReporte(ctx: Context) =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).edit().putLong("ultimo", System.currentTimeMillis()).apply()
    fun ultimoReporte(ctx: Context): Long =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getLong("ultimo", 0L)

    /** Historial corto de eventos (los 20 más recientes). */
    fun registrar(ctx: Context, texto: String, separacionMin: Int = 0) {
        val p = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE)
        val lineas = (p.getString("actividad", "") ?: "").split("\n").filter { it.isNotBlank() }.toMutableList()
        val ahora = System.currentTimeMillis()
        if (separacionMin > 0) {
            val ult = lineas.firstOrNull { it.substringAfter("|") == texto }?.substringBefore("|")?.toLongOrNull()
            if (ult != null && ahora - ult < separacionMin * 60_000L) return
        }
        lineas.add(0, "$ahora|$texto")
        p.edit().putString("actividad", lineas.take(20).joinToString("\n")).apply()
    }

    fun actividad(ctx: Context): List<Pair<Long, String>> =
        (ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getString("actividad", "") ?: "")
            .split("\n").filter { it.contains("|") }
            .map { it.substringBefore("|").toLong() to it.substringAfter("|") }

    /** Si está activo, la app pide el código del administrador cada vez que se abre. */
    fun exigirCodigo(ctx: Context) = prefs(ctx).getBoolean("exigir_codigo", false)
    fun activarCodigo(ctx: Context, activo: Boolean) = prefs(ctx).edit().putBoolean("exigir_codigo", activo).apply()

    /** Minutos que la app recuerda el código del administrador (0 = pedirlo cada vez que se abre). */
    /** Acceso temporal a una app bloqueada después de ingresar el código correcto. */
    fun appPermitidaHasta(ctx: Context, pkg: String) = prefs(ctx).getLong("ok_$pkg", 0L)
    fun permitirApp(ctx: Context, pkg: String, hastaMs: Long) = prefs(ctx).edit().putLong("ok_$pkg", hastaMs).apply()
    fun graciaMin(ctx: Context) = prefs(ctx).getInt("gracia_min", 15)
    fun guardarGracia(ctx: Context, min: Int) = prefs(ctx).edit().putInt("gracia_min", min).apply()

    /** Último error al enviar datos al servidor (null si el último envío fue bien). */
    fun guardarError(ctx: Context, msg: String?) {
        val e = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).edit()
        if (msg == null) e.remove("error") else e.putString("error", msg)
        e.apply()
    }
    fun error(ctx: Context): String? = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getString("error", null)

    /** Hasta cuándo el administrador dejó habilitados los Ajustes del sistema (0 = bloqueados). */
    fun ajustesHasta(ctx: Context): Long = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getLong("ajustes_hasta", 0L)
    fun guardarAjustesHasta(ctx: Context, ms: Long) =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).edit().putLong("ajustes_hasta", ms).apply()

    /** Paquetes de Ajustes ya ocultados (se recuerdan para poder volver a mostrarlos). */
    fun paquetesAjustes(ctx: Context): Set<String> =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getStringSet("pkg_ajustes", emptySet()) ?: emptySet()
    fun guardarPaquetesAjustes(ctx: Context, s: Set<String>) =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).edit().putStringSet("pkg_ajustes", s).apply()

    /** Hasta cuándo el administrador habilitó los Ajustes desde el panel web (0 = bloqueados). */
    fun ajustesRemotoHasta(ctx: Context): Long = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getLong("ajustes_remoto", 0L)
    fun guardarAjustesRemotoHasta(ctx: Context, ms: Long) =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).edit().putLong("ajustes_remoto", ms).apply()

    /** Desbloqueo total ordenado desde el panel (hora en ms hasta la que vale; 0 = protección activa). */
    fun desbloqueoHasta(ctx: Context): Long = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getLong("desbloqueo_hasta", 0L)
    fun guardarDesbloqueoHasta(ctx: Context, ms: Long) =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).edit().putLong("desbloqueo_hasta", ms).apply()

    /** Permisos del celular definidos en el panel (clave -> permitido). */
    fun permisosCelularJson(ctx: Context): String =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getString("permisos_cel", "{}") ?: "{}"
    fun guardarPermisosCelular(ctx: Context, json: String) =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).edit().putString("permisos_cel", json).apply()
    fun permisosCelular(ctx: Context): Map<String, Boolean> = try {
        val o = JSONObject(permisosCelularJson(ctx))
        o.keys().asSequence().associateWith { o.getBoolean(it) }
    } catch (e: Exception) { emptyMap() }

    /** true si la última medición de consumo de datos funcionó. */
    fun consumoOk(ctx: Context): Boolean = ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).getBoolean("consumo_ok", false)
    fun guardarConsumoOk(ctx: Context, ok: Boolean) =
        ctx.getSharedPreferences("estado", Context.MODE_PRIVATE).edit().putBoolean("consumo_ok", ok).apply()
}
