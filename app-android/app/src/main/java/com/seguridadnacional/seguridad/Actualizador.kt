package com.seguridadnacional.seguridad

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Auto-actualización. El panel publica en Firestore (config/app) la versión nueva y la dirección del APK
 * (alojado en Firebase Hosting). El celular, si es Device Owner, la descarga, comprueba su huella SHA-256
 * y la instala en silencio. Solo se aceptan descargas https desde los dominios del proyecto.
 */
object Actualizador {
    const val ACCION = "com.seguridadnacional.seguridad.INSTALACION"
    private const val ESPERA_MS = 3 * 3600_000L
    /** Solo los sitios de ESTE proyecto de Firebase (no cualquier *.web.app, que puede ser de otra persona). */
    private val HOSTS_PERMITIDOS = setOf("seguridad-c1729.web.app", "seguridad-c1729.firebaseapp.com")
    private const val MAX_BYTES = 80L * 1024 * 1024

    fun versionActual(ctx: Context): Pair<Long, String> {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        return code to (pi.versionName ?: "")
    }

    fun revisar(ctx: Context, forzar: Boolean = false) {
        val app = ctx.applicationContext
        if (!Storage.enrolado(app) || !PolicyManager(app).esOwner()) return
        val pref = app.getSharedPreferences("estado", Context.MODE_PRIVATE)
        if (!forzar && System.currentTimeMillis() - pref.getLong("ultimaRevisionApp", 0L) < ESPERA_MS) return
        pref.edit().putLong("ultimaRevisionApp", System.currentTimeMillis()).apply()

        fun consultar() {
            FirebaseFirestore.getInstance().document("config/app").get(Source.SERVER).addOnSuccessListener { d ->
                val nueva = d.getLong("versionCode") ?: return@addOnSuccessListener
                val url = d.getString("url") ?: return@addOnSuccessListener
                val sha = d.getString("sha256")?.lowercase()
                if (nueva <= versionActual(app).first) return@addOnSuccessListener
                val host = runCatching { URL(url).host }.getOrNull() ?: return@addOnSuccessListener
                if (!url.startsWith("https://") || host !in HOSTS_PERMITIDOS) {
                    Storage.registrar(app, "Actualización rechazada: dirección no permitida"); return@addOnSuccessListener
                }
                if (sha == null || !Regex("[0-9a-f]{64}").matches(sha)) {   // sin huella no se instala nada
                    Storage.registrar(app, "Actualización rechazada: falta la huella SHA-256"); return@addOnSuccessListener
                }
                Thread { descargarEInstalar(app, url, sha, nueva) }.start()
            }
        }
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) consultar()
        else auth.signInWithEmailAndPassword(Storage.email(app) ?: return, Storage.password(app) ?: return).addOnSuccessListener { consultar() }
    }

    private fun descargarEInstalar(ctx: Context, url: String, sha: String?, version: Long) {
        val archivo = File(ctx.cacheDir, "actualizacion.apk")
        try {
            Storage.registrar(ctx, "Descargando actualización $version…")
            val md = MessageDigest.getInstance("SHA-256")
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 20_000; c.readTimeout = 60_000
            c.instanceFollowRedirects = false          // una redirección podría sacar la descarga del dominio permitido
            if (c.responseCode != 200) { archivo.delete(); Storage.registrar(ctx, "Falló la descarga de la actualización (${c.responseCode})"); return }
            var total = 0L
            c.inputStream.use { ent -> archivo.outputStream().use { sal ->
                val buf = ByteArray(64 * 1024); var n: Int
                while (ent.read(buf).also { n = it } > 0) {
                    total += n; if (total > MAX_BYTES) throw java.io.IOException("archivo demasiado grande")
                    sal.write(buf, 0, n); md.update(buf, 0, n)
                }
            } }
            val huella = md.digest().joinToString("") { "%02x".format(it) }
            if (sha == null || !MessageDigest.isEqual(sha.toByteArray(), huella.toByteArray())) { archivo.delete(); Storage.registrar(ctx, "Actualización descartada: huella no coincide"); return }
            instalar(ctx, archivo)
        } catch (e: Exception) {
            archivo.delete(); Storage.registrar(ctx, "Falló la descarga de la actualización")
        }
    }

    private fun instalar(ctx: Context, apk: File) {
        PolicyManager(ctx).permitirInstalacion(true)
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            apk.inputStream().use { ent -> s.openWrite("seguridad", 0, apk.length()).use { sal -> ent.copyTo(sal); s.fsync(sal) } }
            val i = Intent(ctx, ActualizacionReceiver::class.java).setAction(ACCION)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(PendingIntent.getBroadcast(ctx, id, i, flags).intentSender)
        }
        Storage.registrar(ctx, "Instalando actualización…")
    }
}
