package com.seguridadnacional.seguridad

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.telecom.TelecomManager

data class AppInfo(val paquete: String, val nombre: String, val icono: Drawable? = null)

object AppsManager {
    /** Aplicaciones con ícono en el menú del celular, sin las que nunca deben bloquearse. */
    fun instaladas(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val protegidas = mutableSetOf(ctx.packageName, "com.android.settings")
        (ctx.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)
            ?.defaultDialerPackage?.let { protegidas += it }
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val visibles = pm.queryIntentActivities(intent, 0)
            .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm)) }
        // Las apps bloqueadas quedan «ocultas» y el sistema deja de listarlas: se agregan aparte para que no desaparezcan.
        val conocidas = visibles.map { it.paquete }.toSet()
        val ocultas = (Storage.bloqueadas(ctx) ?: emptyList()).filter { it !in conocidas && it !in protegidas }.mapNotNull { p ->
            runCatching {
                val ai = pm.getApplicationInfo(p, PackageManager.MATCH_UNINSTALLED_PACKAGES)
                AppInfo(p, ai.loadLabel(pm).toString(), runCatching { ai.loadIcon(pm) }.getOrNull())
            }.getOrNull()
        }
        return (visibles + ocultas)
            .filter { it.paquete !in protegidas }
            .distinctBy { it.paquete }
            .sortedBy { it.nombre.lowercase() }
    }
}
