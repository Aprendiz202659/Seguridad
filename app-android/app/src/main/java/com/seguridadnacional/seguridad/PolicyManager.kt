package com.seguridadnacional.seguridad

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.app.admin.FactoryResetProtectionPolicy
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.os.Build
import android.os.UserManager

class PolicyManager(private val ctx: Context) {

    /**
     * true  = pruebas: bloquea apps y desinstalación, pero deja USB, instalaciones y formateo libres.
     * false = producción: aplica todas las restricciones. Cámbialo antes de entregar equipos.
     */
    /**
     * false = PRODUCCIÓN (protección completa: no se puede formatear, ni usar depuración USB, ni cambiar la hora, etc.).
     * Ponlo en true SOLO para un APK de pruebas con celulares que vas a seguir reconfigurando por cable.
     */
    /** Interruptor de pruebas; aunque alguien lo ponga en true, solo actúa en un APK depurable (nunca en el de producción). */
    private val pruebasSolicitadas = false
    val MODO_PRUEBAS: Boolean
        get() = pruebasSolicitadas && (ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val admin = ComponentName(ctx, AdminReceiver::class.java)
    private val me = ctx.packageName

    // Lista por defecto si el panel aún no ha enviado una para este equipo
    private val bloqueadasPorDefecto = listOf(
        "com.google.android.youtube", "com.facebook.katana", "com.facebook.orca",
        "com.instagram.android", "com.zhiliaoapp.musically", "com.android.vending",
        "com.google.android.apps.photos", "com.netflix.mediaclient"
    )

    // Cuentas de Google de la empresa que pueden desbloquear tras un formateo
    private val cuentasFrp = listOf("vigilanciaseguridad489@gmail.com")

    private val restriccionesTodas = listOf(
        UserManager.DISALLOW_FACTORY_RESET, UserManager.DISALLOW_SAFE_BOOT,
        UserManager.DISALLOW_DEBUGGING_FEATURES, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES,
        UserManager.DISALLOW_MODIFY_ACCOUNTS, UserManager.DISALLOW_INSTALL_APPS,
        UserManager.DISALLOW_UNINSTALL_APPS, UserManager.DISALLOW_CONFIG_LOCATION,
        UserManager.DISALLOW_APPS_CONTROL,
        UserManager.DISALLOW_AIRPLANE_MODE, UserManager.DISALLOW_CONFIG_DATE_TIME
    )
    // Permisos del celular que el administrador puede activar o quitar desde el panel.
    // clave -> restricciones de Android que se aplican cuando NO está permitido
    private val mapaPermisos: Map<String, List<String>> = mapOf(
        "usb" to listOf(UserManager.DISALLOW_USB_FILE_TRANSFER),
        "sd" to listOf(UserManager.DISALLOW_MOUNT_PHYSICAL_MEDIA),
        "bluetooth" to listOf(UserManager.DISALLOW_BLUETOOTH, UserManager.DISALLOW_BLUETOOTH_SHARING),
        "wifi" to listOf(UserManager.DISALLOW_CONFIG_WIFI),
        "redesMoviles" to listOf(UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS),
        "roaming" to listOf(UserManager.DISALLOW_DATA_ROAMING),
        "hotspot" to listOf(UserManager.DISALLOW_CONFIG_TETHERING),
        "llamadas" to listOf(UserManager.DISALLOW_OUTGOING_CALLS),
        "sms" to listOf(UserManager.DISALLOW_SMS)
    )
    private fun permitidoPorDefecto(clave: String) = if (clave == "usb") MODO_PRUEBAS else true

    private val restriccionesPrueba = listOf(UserManager.DISALLOW_CONFIG_LOCATION, UserManager.DISALLOW_AIRPLANE_MODE, UserManager.DISALLOW_CONFIG_DATE_TIME)

    fun esOwner() = dpm.isDeviceOwnerApp(me)

    /** completa = Device Owner · respaldo = servicio de accesibilidad · ninguna = no bloquea. */
    fun modoProteccion(): String = when {
        esOwner() && desbloqueadoTotal() -> "desbloqueado"
        // Owner sin el servicio de accesibilidad = NO bloquea nada (el bloqueo real es BloqueoService)
        esOwner() && accesibilidadActiva() -> "completa"
        esOwner() -> "ninguna"
        accesibilidadActiva() -> "respaldo"
        else -> "ninguna"
    }

    fun accesibilidadActiva(): Boolean {
        val s = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.split(":").any { it.startsWith("$me/") }
    }

    private fun listaBloqueada() = Storage.bloqueadas(ctx) ?: bloqueadasPorDefecto

    fun bloqueadasActuales(): List<String> = listaBloqueada()

    /** App(s) de Ajustes del sistema de ESTA marca. Nunca incluye paquetes vitales. */
    fun paquetesAjustes(): Set<String> {
        val resuelto = runCatching {
            ctx.packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo?.packageName
        }.getOrNull()
        val vitales = setOf(me, "android", "com.android.systemui", "com.google.android.gms")
        val todos = (listOf("com.android.settings") + listOfNotNull(resuelto) + Storage.paquetesAjustes(ctx))
            .filter { it !in vitales }.toSet()
        Storage.guardarPaquetesAjustes(ctx, todos)   // se recuerdan: una vez ocultos ya no se pueden consultar
        return todos
    }

    fun ajustesBloqueados() = !desbloqueadoTotal() && System.currentTimeMillis() >= maxOf(Storage.ajustesHasta(ctx), Storage.ajustesRemotoHasta(ctx))

    /**
     * Los Ajustes ya no se ocultan: BloqueoService pide el código flotante al abrirlos mientras estén bloqueados.
     * Aquí solo se asegura que no quede ninguno oculto por la versión anterior.
     */
    fun aplicarAjustes() {
        if (!esOwner() || !Storage.enrolado(ctx)) return
        paquetesAjustes().forEach { runCatching { if (dpm.isApplicationHidden(admin, it)) dpm.setApplicationHidden(admin, it, false) } }
    }

    /** minutos = 0 vuelve a bloquear los Ajustes de inmediato. */
    fun permitirAjustes(minutos: Int) {
        Storage.guardarAjustesHasta(ctx, if (minutos <= 0) 0L else System.currentTimeMillis() + minutos * 60_000L)
        aplicarAjustes()
    }

    /**
     * Bloquea o libera apps. Primero las «suspende» (ícono gris). Si el sistema no respetó la suspensión
     * (algunas capas, como MIUI de Xiaomi, la ignoran), las OCULTA, que funciona en todas las marcas.
     */
    private fun bloquearPaquetes(paquetes: List<String>, bloquear: Boolean) {
        // Nuevo esquema: las apps de la lista ya NO se suspenden ni se ocultan; BloqueoService pide el código al abrirlas.
        if (bloquear || paquetes.isEmpty()) return
        runCatching { dpm.setPackagesSuspended(admin, paquetes.toTypedArray(), bloquear) }
        paquetes.forEach { p ->
            runCatching {
                if (!bloquear) dpm.setApplicationHidden(admin, p, false)
                else if (!dpm.isPackageSuspended(admin, p)) dpm.setApplicationHidden(admin, p, true)
            }
        }
    }

    private fun instalada(p: String) = runCatching {
        ctx.packageManager.getApplicationInfo(p, PackageManager.MATCH_UNINSTALLED_PACKAGES); true
    }.getOrDefault(false)

    private fun estaBloqueada(p: String) = runCatching { dpm.isPackageSuspended(admin, p) || dpm.isApplicationHidden(admin, p) }.getOrDefault(false)

    /**
     * Comprueba, app por app, que el bloqueo REALMENTE quedó puesto (no solo que se ordenó).
     * aplicadas = bloqueadas de verdad · fallidas = el sistema no aceptó el bloqueo · noInstaladas = aún no existen en el equipo.
     */
    /**
     * El bloqueo real lo hace BloqueoService (accesibilidad), así que "aplicada" = servicio activo
     * y app instalada. (Antes se miraba suspendida/oculta, que ya no se usa y daba siempre "fallida".)
     */
    fun verificarBloqueo(): Map<String, Any> {
        val lista = listaBloqueada().filter { it != me }
        val acc = accesibilidadActiva()
        val libre = esOwner() && desbloqueadoTotal()
        val inst = lista.filter { instalada(it) }
        val noInst = lista - inst.toSet()
        val aplicadas = if (acc || libre) inst else emptyList()
        val fallidas = if (acc || libre) emptyList() else inst
        return mapOf("modo" to modoProteccion(), "aplicadas" to aplicadas, "fallidas" to fallidas, "noInstaladas" to noInst,
            "accesibilidad" to acc, "owner" to esOwner(), "ajustesOk" to acc, "en" to System.currentTimeMillis())
    }

    /**
     * Refuerzo: si alguna app que debe estar bloqueada no lo está (se instaló después, el sistema la liberó, etc.)
     * la vuelve a bloquear, primero suspendiéndola y, si no funciona, ocultándola. Devuelve true si tuvo que corregir algo.
     */
    fun reforzar(): Boolean {
        if (!esOwner() || !Storage.enrolado(ctx) || desbloqueadoTotal()) return false
        val ajustes = paquetesAjustes()
        val ajustesMal = ajustes.any { instalada(it) && runCatching { dpm.isApplicationHidden(admin, it) }.getOrDefault(false) }
        if (ajustesMal) aplicarAjustes()
        val liberadas = liberarSuspendidas()
        activarAccesibilidad()
        return ajustesMal || liberadas > 0
    }

    /** Las apps de la lista ya no se esconden: si alguna quedó suspendida u oculta por la versión anterior, se libera. */
    fun liberarSuspendidas(): Int {
        if (!esOwner()) return 0
        val ajustes = paquetesAjustes()
        val quedan = runCatching {
            ctx.packageManager.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)
                .map { it.packageName }.filter { it != me && it !in ajustes && estaBloqueada(it) }
        }.getOrDefault(emptyList())
        quedan.forEach {
            runCatching { dpm.setPackagesSuspended(admin, arrayOf(it), false) }
            runCatching { dpm.setApplicationHidden(admin, it, false) }
        }
        return quedan.size
    }

    /** Enciende por sí solo el servicio que pide el código al abrir una app bloqueada (el Device Owner puede darse el permiso). */
    fun activarAccesibilidad() {
        if (!esOwner()) return
        runCatching { dpm.setPermissionGrantState(admin, me, "android.permission.WRITE_SECURE_SETTINGS", DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED) }
        runCatching {
            val servicio = "$me/$me.BloqueoService"
            val cr = ctx.contentResolver
            val actual = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            if (!actual.split(':').contains(servicio)) {
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, if (actual.isEmpty()) servicio else "$actual:$servicio")
            }
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        }
    }

    /** No aplica nada hasta que el equipo esté enrolado: así siempre habrá clave para desbloquearlo. */
    /** Permisos que la app necesita para funcionar; como Device Owner se conceden sin preguntar al usuario. */
    fun concederPermisosBase() {
        if (!esOwner()) return
        val lista = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) lista += Manifest.permission.POST_NOTIFICATIONS
        lista.forEach { runCatching { dpm.setPermissionGrantState(admin, me, it, DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED) } }
        runCatching { dpm.setPermissionGrantState(admin, me, "android.permission.PACKAGE_USAGE_STATS", DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED) }
    }

    fun applyLockdown() {
        if (!esOwner()) return
        // Aunque el equipo aún no se haya enrolado con el QR, la app no se puede desinstalar
        runCatching { dpm.setUninstallBlocked(admin, me, true) }
        if (!Storage.enrolado(ctx)) return
        liberarSuspendidas()
        activarAccesibilidad()

        if (desbloqueadoTotal()) { liberarTemporalmente(); return }
        runCatching { dpm.setUninstallBlocked(admin, me, true) }
        aplicarAjustes()
        aplicarPermisos()
        runCatching {
            (if (MODO_PRUEBAS) restriccionesPrueba else restriccionesTodas)
                .forEach { dpm.addUserRestriction(admin, it) }
        }
        runCatching {
            bloquearPaquetes(listaBloqueada().filter { it != me }, true)
        }
        runCatching {
            val permisos = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            )
            if (Build.VERSION.SDK_INT >= 33) permisos += Manifest.permission.POST_NOTIFICATIONS
            permisos.forEach {
                dpm.setPermissionGrantState(admin, me, it, DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED)
            }
        }
        runCatching {   // permite medir el consumo de datos sin pedir nada al usuario, si el sistema lo admite
            dpm.setPermissionGrantState(admin, me, "android.permission.PACKAGE_USAGE_STATS", DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { dpm.setLocationEnabled(admin, true) }
            if (!MODO_PRUEBAS) runCatching {
                dpm.setFactoryResetProtectionPolicy(
                    admin,
                    FactoryResetProtectionPolicy.Builder()
                        .setFactoryResetProtectionAccounts(cuentasFrp)
                        .setFactoryResetProtectionEnabled(true).build()
                )
            }
        }
    }

    /**
     * Aplica la lista que el administrador definió en el panel. El panel manda: se libera TODA app que esté
     * bloqueada u oculta en el celular y ya no figure en la lista (no solo las que recordaba la lista anterior).
     */
    fun actualizarBloqueadas(nueva: List<String>) {
        val anterior = Storage.bloqueadas(ctx) ?: emptyList()
        Storage.guardarBloqueadas(ctx, nueva)
        if (!esOwner() || !Storage.enrolado(ctx)) return
        val ajustes = paquetesAjustes()
        val liberar = (runCatching {
            ctx.packageManager.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)
                .map { it.packageName }
                .filter { it != me && it !in ajustes && estaBloqueada(it) }
        }.getOrDefault(emptyList()) + anterior.filter { it != me && it !in ajustes && instalada(it) }).distinct()
        if (liberar.isNotEmpty()) {
            bloquearPaquetes(liberar, false)
            // Verificación: lo que siga bloqueado se vuelve a intentar
            liberar.filter { estaBloqueada(it) }.forEach {
                runCatching { dpm.setPackagesSuspended(admin, arrayOf(it), false) }
                runCatching { dpm.setApplicationHidden(admin, it, false) }
            }
            Storage.registrar(ctx, "Apps desbloqueadas por el administrador: ${liberar.size}", 0)
        }
        if (!desbloqueadoTotal()) bloquearPaquetes(nueva.filter { it != me && instalada(it) }, true)
    }

    /** Cuántas de las apps que debían quedar libres siguen bloqueadas (para avisar al usuario). */
    fun siguenBloqueadas(libres: Collection<String>) = libres.filter { instalada(it) && estaBloqueada(it) }

    /** Abre o cierra la puerta de instalación solo durante una auto-actualización firmada por el panel. */
    fun permitirInstalacion(permitir: Boolean) {
        if (!esOwner()) return
        val r = listOf(UserManager.DISALLOW_INSTALL_APPS, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        runCatching {
            if (permitir) r.forEach { dpm.clearUserRestriction(admin, it) }
            else if (!MODO_PRUEBAS) r.forEach { dpm.addUserRestriction(admin, it) }
        }
    }

    fun desbloqueadoTotal() = System.currentTimeMillis() < Storage.desbloqueoHasta(ctx)

    /** Aplica los permisos del celular definidos en el panel (cámara, archivos, red, etc.). */
    fun aplicarPermisos() {
        if (!esOwner() || !Storage.enrolado(ctx) || desbloqueadoTotal()) return
        val p = Storage.permisosCelular(ctx)
        fun permitido(k: String) = p[k] ?: permitidoPorDefecto(k)
        mapaPermisos.forEach { (clave, restricciones) ->
            restricciones.forEach { r ->
                runCatching { if (permitido(clave)) dpm.clearUserRestriction(admin, r) else dpm.addUserRestriction(admin, r) }
            }
        }
        runCatching { dpm.setCameraDisabled(admin, !permitido("camara")) }
        runCatching { dpm.setScreenCaptureDisabled(admin, !permitido("capturas")) }
    }

    /**
     * Desbloqueo total ordenado desde el panel: libera apps, Ajustes y restricciones.
     * Se mantienen tres cosas para no perder el equipo: no desinstalar la app, no formatear y no apagar la ubicación.
     */
    private fun liberarTemporalmente() {
        if (!esOwner()) return
        val seguir = setOf(UserManager.DISALLOW_FACTORY_RESET, UserManager.DISALLOW_CONFIG_LOCATION)
        runCatching { restriccionesTodas.filter { it !in seguir }.forEach { dpm.clearUserRestriction(admin, it) } }
        runCatching { mapaPermisos.values.flatten().forEach { dpm.clearUserRestriction(admin, it) } }
        runCatching { dpm.setCameraDisabled(admin, false); dpm.setScreenCaptureDisabled(admin, false) }
        bloquearPaquetes(listaBloqueada().filter { it != me }, false)
        runCatching { paquetesAjustes().forEach { dpm.setApplicationHidden(admin, it, false) } }
    }

    /** Solo se llama después de validar el código rotativo. */
    fun release() {
        if (!esOwner()) return
        runCatching { restriccionesTodas.forEach { dpm.clearUserRestriction(admin, it) } }
        runCatching { mapaPermisos.values.flatten().forEach { dpm.clearUserRestriction(admin, it) } }
        runCatching { dpm.setCameraDisabled(admin, false); dpm.setScreenCaptureDisabled(admin, false) }
        bloquearPaquetes(listaBloqueada().filter { it != me }, false)
        runCatching { dpm.setUninstallBlocked(admin, me, false) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) runCatching { dpm.setFactoryResetProtectionPolicy(admin, null) }
        runCatching { paquetesAjustes().forEach { dpm.setApplicationHidden(admin, it, false) } }   // devuelve los Ajustes
        dpm.clearDeviceOwnerApp(me)
    }
}
