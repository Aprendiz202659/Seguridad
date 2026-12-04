package com.seguridadnacional.seguridad

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import com.google.android.gms.location.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter

/** Reporta ubicación y batería a Firestore cada ~2 minutos mientras el equipo está encendido. */
class LocationService : Service() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var fused: FusedLocationProviderClient
    private var imei: String? = null
    private var activo = false
    private var escuchaPolitica: ListenerRegistration? = null
    private val handler = Handler(Looper.getMainLooper())
    private var ultimoEnvio = 0L
    private var consumo: Map<String, Any>? = null
    private var ultimaMedicion = 0L
    private var ultimaSubidaApps = 0L
    private var firmaApps = 0
    private var ultimaEnviada: Location? = null
    private var ultimoDesbloqueado = false

    /** Si pasaron más de 2,5 minutos sin enviar nada (p. ej. sin señal de GPS), envía un latido sin ubicación. */
    private val latido = object : Runnable {
        override fun run() {
            PolicyManager(this@LocationService).aplicarAjustes()
            if (PolicyManager(this@LocationService).reforzar()) enviar(null)   // corrige y avisa al panel de inmediato
            val des = PolicyManager(this@LocationService).desbloqueadoTotal()
            if (des != ultimoDesbloqueado) { ultimoDesbloqueado = des; PolicyManager(this@LocationService).applyLockdown() }
            if (System.currentTimeMillis() - ultimaMedicion > 600_000L) medirConsumo()
            Actualizador.revisar(this@LocationService)   // consulta nuevas versiones (como máximo cada 3 h)
            if (System.currentTimeMillis() - ultimaSubidaApps > 1_800_000L) Thread { subirApps() }.start()
            if (System.currentTimeMillis() - ultimoEnvio > 300_000L) enviar(null)
            handler.postDelayed(this, 60_000L)
        }
    }

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { l ->
                // Ahorro de cuota: si el celular está quieto (<40 m) solo reporta cada 5 min; en movimiento, cada ~2 min.
                val quieto = ultimaEnviada?.let { it.distanceTo(l) < 40f } ?: false
                if (quieto && System.currentTimeMillis() - ultimoEnvio < 300_000L) return
                ultimaEnviada = l
                enviar(l)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        VigilanteJob.programar(this)
        val canal = "seguimiento"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(canal, "Seguimiento", NotificationManager.IMPORTANCE_LOW))
        val notif = Notification.Builder(this, canal)
            .setContentTitle("Seguridad").setContentText("Equipo en servicio")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        else startForeground(1, notif)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        imei = Storage.imei(this)
        if (imei == null) { stopSelf(); return START_NOT_STICKY }
        if (!activo) iniciarSesion()
        return START_STICKY
    }

    private fun iniciarSesion() {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) { empezar(); return }
        auth.signInWithEmailAndPassword(Storage.email(this)!!, Storage.password(this)!!)
            .addOnSuccessListener { empezar() }
            .addOnFailureListener { Log.e("Seguridad", "Login falló", it) }
    }

    /** Si se instala o actualiza una app que debe estar bloqueada, se bloquea en el momento. */
    private val receptorPaquetes = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val p = i.data?.schemeSpecificPart ?: return
            if (p in PolicyManager(c).bloqueadasActuales() && PolicyManager(c).reforzar()) enviar(null)
        }
    }

    private fun empezar() {
        activo = true
        runCatching {
            registerReceiver(receptorPaquetes, IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REPLACED); addDataScheme("package")
            })
        }
        sincronizarPolitica()
        subirApps()
        ultimoDesbloqueado = PolicyManager(this).desbloqueadoTotal()
        medirConsumo()
        enviar(null)   // aparece «En línea» de inmediato, aunque el GPS aún no tenga posición
        handler.removeCallbacks(latido); handler.postDelayed(latido, 60_000L)
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 120_000L)
            .setMinUpdateIntervalMillis(60_000L).build()
        try {
            fused.requestLocationUpdates(req, callback, mainLooper)
            // Reporta de inmediato la última posición conocida, sin esperar 2 minutos
            fused.lastLocation.addOnSuccessListener { it?.let { l -> enviar(l) } }
        } catch (e: SecurityException) {
            activo = false   // permitirá reintentar cuando se conceda el permiso
            Log.e("Seguridad", "Sin permiso de ubicación", e)
        }
    }

    /** Escucha en vivo las apps bloqueadas que el administrador define en el panel. */
    private fun sincronizarPolitica() {
        escuchaPolitica?.remove()
        escuchaPolitica = db.document("dispositivos/$imei").addSnapshotListener { doc, _ ->
            // Orden del panel web: habilitar o bloquear los Ajustes del sistema
            val remoto = (doc?.get("ajustesHasta") as? Number)?.toLong() ?: 0L
            if (remoto != Storage.ajustesRemotoHasta(this)) {
                Storage.guardarAjustesRemotoHasta(this, remoto)
                PolicyManager(this).aplicarAjustes()
                Storage.registrar(this, if (remoto > System.currentTimeMillis()) "Ajustes habilitados por el administrador"
                    else "Ajustes bloqueados por el administrador")
            }
            // Desbloqueo total y permisos del celular ordenados desde el panel
            val desb = (doc?.get("desbloqueoHasta") as? Number)?.toLong() ?: 0L
            val perm = (doc?.get("permisos") as? Map<*, *>)
                ?.entries?.associate { it.key.toString() to (it.value == true) } ?: emptyMap()
            val permJson = JSONObject(perm).toString()
            var cambio = false
            if (desb != Storage.desbloqueoHasta(this)) {
                Storage.guardarDesbloqueoHasta(this, desb); cambio = true
                Storage.registrar(this, if (desb > System.currentTimeMillis()) "Desbloqueo total ordenado por el administrador"
                    else "Protección restaurada por el administrador")
            }
            if (permJson != Storage.permisosCelularJson(this)) { Storage.guardarPermisosCelular(this, permJson); cambio = true }
            if (cambio) PolicyManager(this).applyLockdown()
            @Suppress("UNCHECKED_CAST")
            val lista = doc?.get("appsBloqueadas") as? List<String>
            if (lista != null && !Storage.listaPendiente(this) && doc?.metadata?.hasPendingWrites() != true) {
                if (lista.toSet() != Storage.bloqueadas(this)?.toSet())
                    Storage.registrar(this, "Lista de apps actualizada por el administrador")
                PolicyManager(this).actualizarBloqueadas(lista)
                handler.postDelayed({ enviar(null) }, 2500)   // confirmación al panel: «Aplicado en el celular»
            }
        }
    }

    /** Sube la lista de apps instaladas para que el panel la muestre. */
    private fun subirApps() {
        ultimaSubidaApps = System.currentTimeMillis()
        val apps = AppsManager.instaladas(this).map { mapOf("paquete" to it.paquete, "nombre" to it.nombre) }
        if (apps.isEmpty()) return
        val firma = apps.joinToString("|") { it["paquete"] ?: "" }.hashCode()
        if (firma == firmaApps) return   // sin cambios: no gasta escrituras
        firmaApps = firma
        db.document("dispositivos/$imei/apps/lista")
            .set(mapOf("apps" to apps, "actualizado" to FieldValue.serverTimestamp()))
            .addOnFailureListener { Log.e("Seguridad", "No se pudo subir la lista de apps", it) }
    }

    /** Mide el consumo de datos (cada ~10 minutos) fuera del hilo principal. */
    private fun medirConsumo() {
        ultimaMedicion = System.currentTimeMillis()
        Thread {
            val r = ConsumoDatos.calcular(this)
            handler.post { consumo = r; Storage.guardarConsumoOk(this, r != null && !r.containsKey("error")) }
        }.start()
    }

    /** Envía batería, modo de protección y, si hay, la ubicación. */
    private fun enviar(loc: Location?) {
        ultimoEnvio = System.currentTimeMillis()
        val bat = (getSystemService(BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val datos = mutableMapOf<String, Any>(
            "bateria" to bat,
            "proteccion" to PolicyManager(this).modoProteccion(),
            "ultimoReporte" to FieldValue.serverTimestamp()
        )
        if (loc != null) datos["ubicacion"] = mapOf("lat" to loc.latitude, "lng" to loc.longitude, "precision" to loc.accuracy)
        consumo?.let { datos["consumo"] = it }
        datos["bloqueo"] = PolicyManager(this).verificarBloqueo()
        Actualizador.versionActual(this).let { datos["version"] = mapOf("code" to it.first, "name" to it.second, "sdk" to android.os.Build.VERSION.SDK_INT) }
        val ref = db.document("dispositivos/$imei")
        val ok = { Storage.marcarReporte(this); Storage.guardarError(this, null) }
        ref.update(datos).addOnSuccessListener { ok() }.addOnFailureListener { e ->
            Log.e("Seguridad", "No se pudo reportar", e)
            // Si las reglas del servidor aún no aceptan «proteccion», reintenta sin ese campo
            // para no perder la ubicación ni la batería.
            val basicos = datos.toMutableMap().apply { remove("proteccion"); remove("consumo"); remove("bloqueo"); remove("version") }
            ref.update(basicos).addOnSuccessListener { ok() }
                .addOnFailureListener { e2 -> Storage.guardarError(this, e2.message ?: "Error desconocido") }
        }
    }

    override fun onDestroy() {
        fused.removeLocationUpdates(callback)
        runCatching { unregisterReceiver(receptorPaquetes) }
        escuchaPolitica?.remove()
        handler.removeCallbacks(latido)
        super.onDestroy()
    }
}
