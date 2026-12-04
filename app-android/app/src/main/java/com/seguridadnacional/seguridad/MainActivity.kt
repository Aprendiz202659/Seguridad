package com.seguridadnacional.seguridad

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.firebase.firestore.Source

class MainActivity : Activity() {

    private enum class Pantalla { INICIO, APPS, APPS_EDIT, SINCRO, CONFIG }

    private lateinit var raiz: LinearLayout
    private lateinit var barra: LinearLayout
    private lateinit var contenido: LinearLayout
    private lateinit var nav: LinearLayout
    private var actual = Pantalla.INICIO
    private var autenticadoHasta = 0L        // hasta cuándo vale el código ingresado
    private fun autenticado() = System.currentTimeMillis() < autenticadoHasta
    private fun iniciarSesionAdmin() {
        val g = Storage.graciaMin(this)
        autenticadoHasta = if (g == 0) Long.MAX_VALUE else System.currentTimeMillis() + g * 60_000L
    }
    private var pendientes = mutableSetOf<String>()
    private var insetArriba = 0
    private var insetAbajo = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Colores.AZUL_OSCURO
        window.navigationBarColor = Color.WHITE
        PolicyManager(this).applyLockdown()

        barra = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Colores.AZUL_OSCURO, Colores.AZUL_FIN))
        }
        contenido = LinearLayout(this).apply { layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        nav = LinearLayout(this).apply { setBackgroundColor(Color.WHITE); elevation = dp(8).toFloat() }
        raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(barra); addView(contenido); addView(nav)
        }
        @Suppress("DEPRECATION")
        raiz.setOnApplyWindowInsetsListener { _, ins ->
            insetArriba = ins.systemWindowInsetTop; insetAbajo = ins.systemWindowInsetBottom
            ajustarMargenes()
            ins
        }
        setContentView(raiz)
        iniciarServicio()
        mostrar(Pantalla.INICIO)
    }

    // ============================================================ estructura
    private fun ajustarMargenes() {
        barra.setPadding(dp(8), insetArriba + dp(8), dp(8), dp(12))
        nav.setPadding(0, dp(6), 0, insetAbajo + dp(6))
        contenido.setPadding(0, if (barra.visibility == View.GONE) insetArriba else 0, 0,
            if (nav.visibility == View.GONE) insetAbajo else 0)
    }

    /** Dibuja una pantalla: fondo oscuro o claro, barra superior opcional y barra inferior opcional. */
    private fun dibujar(oscuro: Boolean, titulo: String?, conNav: Boolean, vista: View) {
        raiz.background = if (oscuro) fondoOscuro() else ColorDrawable(Colores.FONDO)
        barra.visibility = if (titulo == null) View.GONE else View.VISIBLE
        nav.visibility = if (conNav) View.VISIBLE else View.GONE
        if (titulo != null) dibujarBarra(titulo)
        if (conNav) dibujarNav()
        ajustarMargenes()
        contenido.removeAllViews()
        contenido.addView(ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -1)
            isFillViewport = true
            addView(vista)
        })
    }

    private fun mostrar(p: Pantalla) {
        if (!Storage.enrolado(this)) { dibujar(true, null, false, vistaEscanear()); return }
        if (bloqueada()) { dibujar(true, null, false, vistaBloqueo()); return }
        actual = p
        when (p) {
            Pantalla.INICIO -> dibujar(true, null, true, vistaInicio())
            Pantalla.APPS -> dibujar(false, "Aplicaciones", true, vistaApps())
            Pantalla.APPS_EDIT -> dibujar(false, "Editar bloqueo", true, vistaAppsEdit())
            Pantalla.SINCRO -> dibujar(true, "Sincronización", true, vistaSincro())
            Pantalla.CONFIG -> dibujar(false, "Configuración", true, vistaConfig())
        }
    }

    private fun volver() = mostrar(if (actual == Pantalla.APPS_EDIT) Pantalla.APPS else Pantalla.INICIO)

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (!bloqueada() && Storage.enrolado(this) && actual != Pantalla.INICIO) volver() else super.onBackPressed()
    }

    private fun dibujarBarra(titulo: String) {
        barra.removeAllViews()
        barra.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back); setColorFilter(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            setOnClickListener { volver() }
        })
        barra.addView(TextView(this).apply {
            text = titulo; textSize = 19f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4) }
        })
        barra.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)) })
    }

    private fun dibujarNav() {
        nav.removeAllViews()
        val grupo = when (actual) { Pantalla.APPS_EDIT -> Pantalla.APPS; Pantalla.SINCRO -> Pantalla.INICIO; else -> actual }
        listOf(
            Triple(Pantalla.INICIO, R.drawable.ic_home, "Inicio"),
            Triple(Pantalla.APPS, R.drawable.ic_apps, "Aplicaciones"),
            Triple(Pantalla.CONFIG, R.drawable.ic_settings, "Configuración")
        ).forEach { (p, icono, texto) ->
            val color = if (p == grupo) Colores.AZUL else Colores.GRIS
            nav.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                setPadding(0, dp(4), 0, dp(4))
                addView(iconoVista(icono, 24, color))
                addView(TextView(context).apply { text = texto; textSize = 11f; setTextColor(color); gravity = Gravity.CENTER_HORIZONTAL })
                setOnClickListener { mostrar(p) }
            })
        }
    }

    // ============================================================ Escanear QR (equipo sin vincular)
    private fun vistaEscanear(): View {
        val marco = MarcoEscaneo(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(290)).apply { setMargins(dp(36), dp(16), dp(36), dp(4)) }
            setOnClickListener { escanear(null) }
        }
        val botonEscanear = boton("Escanear código QR", Colores.AZUL) {}
        botonEscanear.setOnClickListener { escanear(botonEscanear) }

        val consejo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = fondo(Color.argb(30, 255, 255, 255), 16, Color.argb(80, 255, 255, 255))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(circuloIcono(R.drawable.ic_info, Color.parseColor("#8EC5FF"), 44))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) }
                addView(TextView(context).apply { text = "Consejo"; textSize = 16f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD) })
                addView(TextView(context).apply {
                    text = "Mantenga el código QR dentro del marco y evite reflejos o poca luz."
                    textSize = 13f; setTextColor(Color.parseColor("#C9DAF5"))
                })
            })
        }
        val seguro = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = fondo(Color.parseColor("#E6EEFB"), 18)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(logoVista(52))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) }
                addView(TextView(context).apply { text = "Equipo Seguro"; textSize = 17f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD) })
                addView(TextView(context).apply {
                    text = "Su dispositivo estará protegido una vez vinculado."; textSize = 13f; setTextColor(Colores.GRIS)
                })
            })
        }
        val vistas = mutableListOf<View>(
            encabezadoMarca("Aplicación de Control y Bloqueo"),
            textoCentrado("Escanear Código QR", 26f, Color.WHITE, true),
            textoCentrado("Apunte la cámara hacia el código QR proporcionado por el administrador para vincular su equipo.",
                14f, Color.parseColor("#C9DAF5")),
            marco, bloque(botonEscanear)
        )
        if (PolicyManager(this).MODO_PRUEBAS) {   // solo para pruebas, p. ej. en el emulador sin cámara
            vistas += bloque(boton("Pegar datos manualmente (solo pruebas)", Colores.GRIS) { pegarDatos(botonEscanear) })
        }
        vistas += bloque(consejo); vistas += bloque(seguro)
        vistas += textoCentrado("Versión ${versionApp()}", 12f, Color.parseColor("#8FA9D6"))
        return col(*vistas.toTypedArray())
    }

    private fun versionApp(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
    } catch (e: Exception) { "1.0" }

    private fun pegarDatos(boton: Button?) {
        val campo = EditText(this).apply { hint = "Pega aquí los datos del panel"; minLines = 5 }
        AlertDialog.Builder(this).setTitle("Datos del equipo").setView(campo)
            .setPositiveButton("Enrolar") { _, _ -> enrolar(campo.text.toString().trim(), boton) }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun escanear(boton: Button?) {
        val opciones = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(this, opciones).startScan()
            .addOnSuccessListener { enrolar(it.rawValue ?: "", boton) }
            .addOnFailureListener { Toast.makeText(this, "No se pudo escanear: ${it.message}", Toast.LENGTH_LONG).show() }
    }

    private fun enrolar(texto: String, boton: Button?) {
        try {
            val j = JSONObject(texto)
            val imei = j.getString("imei"); val email = j.getString("email")
            val pass = j.getString("password"); val clave = j.getString("claveEquipo")
            boton?.isEnabled = false; boton?.alpha = 0.6f
            FirebaseAuth.getInstance().signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener {
                    Storage.guardarEnrolamiento(this, imei, email, pass, clave)
                    Storage.registrar(this, "Sincronización exitosa")
                    Toast.makeText(this, "Vinculando equipo…", Toast.LENGTH_SHORT).show()
                    // Aplicar las políticas es pesado: se hace fuera del hilo principal para que la pantalla no se congele.
                    Thread {
                        PolicyManager(this).applyLockdown()
                        runOnUiThread {
                            stopService(Intent(this, LocationService::class.java))
                            iniciarServicio()
                        }
                    }.start()
                    // Los datos se piden al servidor (no a la caché local) y se reintenta una vez, para no mostrar «—» ni datos viejos.
                    fun pedir(intento: Int) {
                        FirebaseFirestore.getInstance().document("dispositivos/$imei").get(Source.SERVER)
                            .addOnCompleteListener { t ->
                                val d = if (t.isSuccessful) t.result else null
                                if ((d == null || !d.exists()) && intento < 2) { pedir(intento + 1); return@addOnCompleteListener }
                                val fecha = d?.getTimestamp("creadoEn")?.toDate()?.time ?: System.currentTimeMillis()
                                dibujar(true, null, false, vistaVinculado(
                                    d?.getString("puesto") ?: "—", d?.getString("linea") ?: "—", imei,
                                    SimpleDateFormat("dd/MM/yyyy", Locale("es", "CO")).format(Date(fecha))))
                            }
                    }
                    pedir(0)
                }
                .addOnFailureListener {
                    boton?.isEnabled = true; boton?.alpha = 1f
                    Toast.makeText(this, "No se pudo iniciar sesión: ${it.message}", Toast.LENGTH_LONG).show()
                }
        } catch (e: Exception) {
            Toast.makeText(this, "Ese código QR no es de un equipo de Seguridad", Toast.LENGTH_LONG).show()
        }
    }

    // ============================================================ Equipo vinculado
    private fun vistaVinculado(puesto: String, linea: String, imei: String, fecha: String): View {
        val verde = Colores.VERDE
        val check = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.argb(60, 60, 220, 120)) }
            layoutParams = LinearLayout.LayoutParams(dp(170), dp(170))
            addView(FrameLayout(context).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(verde) }
                layoutParams = FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER)
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_check); setColorFilter(Color.WHITE)
                    layoutParams = FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
                })
            })
        }
        fun dato(etq: String, v: String) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(4))
            addView(TextView(context).apply { text = etq; textSize = 12f; setTextColor(Colores.GRIS) })
            addView(TextView(context).apply { text = v; textSize = 17f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD) })
        }
        val ficha = tarjetaClara(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(circuloIcono(R.drawable.ic_phone, Colores.AZUL, 84))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(16) }
                addView(dato("Puesto", puesto)); addView(dato("Línea telefónica", linea))
                addView(dato("IMEI", imei)); addView(dato("Fecha de registro", fecha))
            })
        })
        return col(
            encabezadoMarca(),
            centrado(check),
            textoCentrado("¡Equipo vinculado!", 26f, Color.WHITE, true),
            textoCentrado("Tu dispositivo ha sido registrado correctamente.", 15f, Color.parseColor("#C9DAF5")),
            ficha,
            bloque(boton("Continuar  →", Colores.AZUL) { mostrar(Pantalla.INICIO) })
        )
    }

    // ============================================================ Inicio
    private fun vistaInicio(): View {
        val modo = PolicyManager(this).modoProteccion()
        val protegido = modo == "completa"
        val color = if (protegido) Colores.VERDE else Colores.AMBAR
        val permiso = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val ult = Storage.ultimoReporte(this)
        val enLinea = ult != 0L && System.currentTimeMillis() - ult < 10 * 60_000L
        val bateria = (getSystemService(BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val halo = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.argb(45, 80, 160, 255)) }
            layoutParams = LinearLayout.LayoutParams(dp(190), dp(190)).apply { topMargin = dp(12) }
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_logo)
                layoutParams = FrameLayout.LayoutParams(dp(124), dp(124), Gravity.CENTER)
            })
        }
        val vistas = mutableListOf<View>(
            encabezadoMarca(),
            centrado(pillEstado(when (modo) { "completa" -> "Protección Activa"; "respaldo" -> "Protección básica"; else -> "Protección parcial" }, color)),
            centrado(halo),
            textoCentrado(when (modo) {
                "completa" -> "Tu dispositivo está protegido"
                "respaldo" -> "Bloqueo de respaldo activo en este equipo."
                else -> "El bloqueo de aplicaciones no está activo en este equipo."
            }, 17f, Color.WHITE),
            filaDosTarjetas(
                tarjetaDato(R.drawable.ic_pin, "Ubicación", if (permiso) "Activa" else "Sin permiso", Colores.AZUL,
                    if (permiso) Colores.VERDE else Colores.ROJO),
                tarjetaDato(R.drawable.ic_sync, "Última sincro.", haceCuanto(ult), Colores.AZUL)),
            filaDosTarjetas(
                tarjetaDato(R.drawable.ic_battery, "Batería", "$bateria%", Colores.VERDE),
                tarjetaDato(R.drawable.ic_signal, "Estado", if (enLinea) "En línea" else "Sin conexión", Colores.AZUL,
                    if (enLinea) Colores.VERDE else Colores.AMBAR))
        )
        if (modo == "ninguna") vistas += bloque(boton("Activar bloqueo de respaldo", Colores.AMBAR) { activarRespaldo() })
        Storage.error(this)?.let {
            vistas += tarjetaClara(filaDato(R.drawable.ic_block, "No se pudo enviar al servidor", it.take(110), Colores.ROJO))
        }
        if (!Storage.exigirCodigo(this)) {
            vistas += tarjetaClara(filaDato(R.drawable.ic_block, "Verificación de administrador",
                "Inactiva · actívala en Configuración", Colores.AMBAR))
        }
        vistas += bloque(etiqueta("Acceso rápido", 16f, Color.WHITE, true))
        vistas += bloque(boton("Ver detalles  →", Colores.AZUL) { mostrar(Pantalla.SINCRO) })
        return col(*vistas.toTypedArray())
    }

    private fun activarRespaldo() {
        AlertDialog.Builder(this).setTitle("Activar el bloqueo")
            .setMessage("El bloqueo de aplicaciones lo hace el servicio de accesibilidad y está APAGADO: sin él nada se bloquea.\n\n" +
                "1. Pulsa «Abrir ajustes».\n2. Busca «Seguridad – Bloqueo de aplicaciones» y actívalo.\n\n" +
                "Si Android dice que el ajuste está restringido: Ajustes → Apps → Seguridad → ⋮ → «Permitir ajustes restringidos».")
            .setPositiveButton("Abrir ajustes") { _, _ -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun haceCuanto(ms: Long): String {
        if (ms == 0L) return "Sin datos"
        val m = (System.currentTimeMillis() - ms) / 60000
        return if (m < 1) "Hace segundos" else if (m < 60) "Hace $m min" else "Hace ${m / 60} h"
    }

    // ============================================================ Aplicaciones (lista de bloqueadas)
    private fun vistaApps(): View {
        val bloq = PolicyManager(this).bloqueadasActuales().toSet()
        val lista = AppsManager.instaladas(this).filter { it.paquete in bloq }

        val banner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = fondo(Color.parseColor("#FDE6E6"), 16)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(16), dp(16), 0) }
            addView(iconoVista(R.drawable.ic_block, 40, Colores.ROJO))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) }
                addView(TextView(context).apply { text = "Aplicaciones bloqueadas"; textSize = 17f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD) })
                addView(TextView(context).apply { text = "Por políticas de seguridad"; textSize = 13f; setTextColor(Colores.GRIS) })
            })
        }
        val tarjetaFilas = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = fondo(Colores.TARJETA, 16); clipToOutline = true; elevation = dp(2).toFloat()
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(14), dp(16), 0) }
        }
        if (lista.isEmpty()) {
            tarjetaFilas.addView(etiqueta("  No hay aplicaciones bloqueadas en este equipo.", 14f, Colores.GRIS).apply { setPadding(dp(16), dp(16), dp(16), dp(16)) })
        }
        lista.forEachIndexed { i, a ->
            if (i > 0) tarjetaFilas.addView(divisorPlano())
            tarjetaFilas.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(12), dp(14), dp(12))
                addView(ImageView(context).apply { setImageDrawable(a.icono); layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)) })
                addView(TextView(context).apply {
                    text = a.nombre; textSize = 16f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) }
                })
                addView(TextView(context).apply {
                    text = "Bloqueada"; textSize = 13f; setTextColor(Colores.ROJO); setTypeface(null, Typeface.BOLD)
                    background = fondo(Color.parseColor("#FBD9D9"), 16)
                    setPadding(dp(14), dp(6), dp(14), dp(6))
                })
            })
        }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = fondo(Color.parseColor("#E1ECFB"), 16)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(14), dp(16), 0) }
            addView(iconoVista(R.drawable.ic_info, 28, Colores.AZUL))
            addView(TextView(context).apply {
                text = "Estas aplicaciones están restringidas por el administrador."
                textSize = 14f; setTextColor(Colores.TEXTO); setPadding(dp(12), 0, 0, 0)
            })
        }
        return col(banner, tarjetaFilas, info,
            bloque(botonContorno("Administrar bloqueo", Colores.AZUL, R.drawable.ic_lock) { requiereAdmin { mostrar(Pantalla.APPS_EDIT) } }))
    }

    // ============================================================ Editar bloqueo (administrador)
    private fun vistaAppsEdit(): View {
        pendientes = PolicyManager(this).bloqueadasActuales().toMutableSet()
        val apps = AppsManager.instaladas(this)
        val (cajaBusqueda, campo) = campoBusqueda()
        val lista = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = fondo(Colores.TARJETA, 16); clipToOutline = true; elevation = dp(2).toFloat()
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(16), dp(16), 0) }
        }
        val filas = apps.map { it to filaApp(it) }
        filas.forEach { lista.addView(it.second) }
        campo.doAfterTextChanged { t ->
            val q = t.toString().trim().lowercase()
            filas.forEach { (a, v) ->
                v.visibility = if (q.isEmpty() || a.nombre.lowercase().contains(q) || a.paquete.contains(q)) View.VISIBLE else View.GONE
            }
        }
        return col(
            cajaBusqueda,
            if (apps.isEmpty()) tarjeta(etiqueta("No se encontraron aplicaciones.", 14f, Colores.GRIS)) else lista,
            bloque(boton("Guardar cambios", Colores.AZUL) { requiereAdmin { guardarApps() } })
        )
    }

    private fun filaApp(app: AppInfo): View {
        val estado = TextView(this).apply { textSize = 13f }
        fun pintar() {
            val b = app.paquete in pendientes
            estado.text = if (b) "Bloqueada" else "Permitida"
            estado.setTextColor(if (b) Colores.ROJO else Colores.GRIS)
        }
        pintar()
        val interruptor = Switch(this).apply {
            estiloSwitch(this); isChecked = app.paquete in pendientes
            setOnCheckedChangeListener { _, activo ->
                if (activo) pendientes += app.paquete else pendientes -= app.paquete
                pintar()
            }
        }
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
            addView(ImageView(context).apply { setImageDrawable(app.icono); layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)) })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14); marginEnd = dp(8) }
                addView(TextView(context).apply { text = app.nombre; textSize = 16f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD) })
                addView(estado)
            })
            addView(interruptor)
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fila)
            addView(View(context).apply {
                setBackgroundColor(Colores.DIVISOR)
                layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { marginStart = dp(72) }
            })
        }
    }

    private fun guardarApps() {
        val lista = pendientes.toList()
        val antes = PolicyManager(this).bloqueadasActuales()
        val liberadas = antes.filter { it !in lista }
        Storage.marcarListaPendiente(this, true)          // el servidor no puede pisar esta lista hasta que se suba
        val pm = PolicyManager(this)
        pm.actualizarBloqueadas(lista)
        subirLista(lista)
        Storage.registrar(this, "Lista de apps bloqueadas actualizada")
        val siguen = pm.siguenBloqueadas(liberadas)
        Toast.makeText(this,
            if (siguen.isEmpty()) "Cambios guardados" else "Guardado, pero ${siguen.size} app(s) no se pudieron liberar",
            Toast.LENGTH_LONG).show()
        mostrar(Pantalla.APPS)
    }

    private fun subirLista(lista: List<String>) {
        val imei = Storage.imei(this) ?: return
        val app = applicationContext
        FirebaseFirestore.getInstance().document("dispositivos/$imei").update("appsBloqueadas", lista)
            .addOnSuccessListener { Storage.marcarListaPendiente(app, false) }
            .addOnFailureListener { e ->
                if ((e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
                    Storage.marcarListaPendiente(app, false)   // el servidor rechaza la escritura: no bloquear para siempre las órdenes del panel
                Toast.makeText(app, "No se pudo enviar al panel; se reintentará con internet", Toast.LENGTH_LONG).show()
            }
    }

    // ============================================================ Sincronización
    private fun vistaSincro(): View {
        val ult = Storage.ultimoReporte(this)
        val reciente = ult != 0L && System.currentTimeMillis() - ult < 15 * 60_000L
        val conexion = hayConexion()
        val circulo = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.argb(45, 80, 160, 255)) }
            layoutParams = LinearLayout.LayoutParams(dp(180), dp(180)).apply { topMargin = dp(24) }
            addView(FrameLayout(context).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Colores.AZUL) }
                layoutParams = FrameLayout.LayoutParams(dp(120), dp(120), Gravity.CENTER)
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_sync); setColorFilter(Color.WHITE)
                    layoutParams = FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
                })
            })
        }
        val ultima = tarjetaClara(filaDato(
            if (reciente) R.drawable.ic_check_circle else R.drawable.ic_block,
            "Última sincronización",
            if (ult == 0L) "Aún sin sincronizar" else "${haceCuanto(ult)}\n${fechaCorta(ult)}",
            if (reciente) Colores.VERDE else Colores.AMBAR))
        val colorCon = if (conexion) Colores.VERDE else Colores.AMBAR
        val estadoConexion = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = fondo(if (conexion) Color.parseColor("#D9F2E3") else Color.parseColor("#FFF0D6"), 16)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(iconoVista(R.drawable.ic_signal, 26, colorCon))
            addView(TextView(context).apply {
                text = if (conexion) "Conexión estable" else "Sin conexión"
                textSize = 17f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD); setPadding(dp(12), 0, 0, 0)
            })
        }
        return col(
            centrado(circulo),
            textoCentrado(if (reciente) "Sincronización exitosa" else "Sin sincronizar", 24f, Color.WHITE, true),
            textoCentrado(if (reciente) "Tu dispositivo está actualizado con el servidor." else "Pulsa «Sincronizar ahora» para actualizar.",
                15f, Color.parseColor("#C9DAF5")),
            ultima,
            bloque(boton("Sincronizar ahora", Colores.AZUL) { sincronizarAhora() }),
            bloque(estadoConexion)
        )
    }

    private fun hayConexion(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun sincronizarAhora() {
        Toast.makeText(this, "Sincronizando…", Toast.LENGTH_SHORT).show()
        stopService(Intent(this, LocationService::class.java))
        iniciarServicio()
        contenido.postDelayed({ if (actual == Pantalla.SINCRO && !bloqueada()) mostrar(Pantalla.SINCRO) }, 4000)
    }

    // ============================================================ Configuración
    private fun vistaConfig(): View {
        val exigir = Storage.exigirCodigo(this)
        val lista = tarjetaLista(
            fila(R.drawable.ic_shield, "Verificación de administrador",
                if (exigir) "Activa · pide el código al abrir la app" else "Inactiva · toca para activarla", Colores.AZUL) { alternarVerificacion() },
            fila(R.drawable.ic_clock, "Tiempo sin pedir el código", textoGracia(), Colores.AZUL) { requiereAdmin { elegirGracia() } },
            fila(R.drawable.ic_settings, "Ajustes del sistema", textoAjustes(), Colores.AZUL) { requiereAdmin { elegirAjustes() } },
            fila(R.drawable.ic_signal, "Medición de consumo de datos",
                if (Storage.consumoOk(this)) "Funcionando" else "No disponible · toca para conceder acceso", Colores.AZUL) { requiereAdmin { abrirAccesoUso() } },
            fila(R.drawable.ic_check_circle, "Permisos", "Ver permisos otorgados", Colores.AZUL) { mostrarPermisos() },
            fila(R.drawable.ic_info, "Acerca de", "Versión ${versionApp()}", Colores.AZUL) {
                AlertDialog.Builder(this).setTitle("Seguridad Nacional")
                    .setMessage("Aplicación de Control y Bloqueo\nVersión ${versionApp()}")
                    .setPositiveButton("Cerrar", null).show()
            }
        )
        val desactivar = botonContorno("Desactivar protección", Colores.ROJO, R.drawable.ic_block) {
            pedirCodigoDesactivar {
                AlertDialog.Builder(this).setTitle("¿Desactivar la protección?")
                    .setMessage("El equipo dejará de estar controlado y las aplicaciones se liberarán.")
                    .setPositiveButton("Desactivar") { _, _ ->
                        stopService(Intent(this, LocationService::class.java))
                        PolicyManager(this).release()
                        Storage.activarCodigo(this, false)
                        Toast.makeText(this, "Protección desactivada", Toast.LENGTH_LONG).show()
                        mostrar(Pantalla.CONFIG)
                    }.setNegativeButton("Cancelar", null).show()
            }
        }
        val marca = tarjeta(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(logoVista(52))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) }
                addView(TextView(context).apply { text = "Seguridad Nacional"; textSize = 17f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD) })
                addView(TextView(context).apply { text = "Tu seguridad, nuestra prioridad"; textSize = 13f; setTextColor(Colores.GRIS) })
            })
        })
        return col(lista, bloque(desactivar),
            bloque(etiqueta("Solo con autorización del administrador.", 13f, Colores.GRIS)), marca)
    }

    private fun textoGracia() = when (Storage.graciaMin(this)) {
        0 -> "Se pide cada vez que se abre la app"
        60 -> "Se recuerda 1 hora"
        else -> "Se recuerda ${Storage.graciaMin(this)} minutos"
    }

    private fun elegirGracia() {
        val minutos = intArrayOf(0, 5, 15, 60)
        val nombres = arrayOf("Cada vez que se abra la app", "5 minutos", "15 minutos", "1 hora")
        AlertDialog.Builder(this).setTitle("Pedir el código del administrador")
            .setSingleChoiceItems(nombres, minutos.indexOf(Storage.graciaMin(this)).coerceAtLeast(0)) { d, i ->
                Storage.guardarGracia(this, minutos[i]); d.dismiss(); mostrar(Pantalla.CONFIG)
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun textoAjustes(): String {
        val h = maxOf(Storage.ajustesHasta(this), Storage.ajustesRemotoHasta(this))
        return if (h > System.currentTimeMillis()) "Habilitados hasta ${horaCorta(h)}" else "Bloqueados para el vigilante"
    }

    /** Modo técnico: deja los Ajustes disponibles un rato y luego se vuelven a ocultar solos. */
    private fun elegirAjustes() {
        val nombres = arrayOf("Habilitar 15 minutos", "Habilitar 1 hora", "Bloquear ahora")
        val minutos = intArrayOf(15, 60, 0)
        AlertDialog.Builder(this).setTitle("Ajustes del sistema (modo técnico)")
            .setItems(nombres) { _, i ->
                PolicyManager(this).permitirAjustes(minutos[i])
                Toast.makeText(this, if (minutos[i] == 0) "Ajustes bloqueados" else "Ajustes habilitados", Toast.LENGTH_SHORT).show()
                mostrar(Pantalla.CONFIG)
            }.setNegativeButton("Cancelar", null).show()
    }

    /** Abre «Acceso a datos de uso». Habilita Ajustes 5 minutos porque normalmente están ocultos. */
    private fun abrirAccesoUso() {
        PolicyManager(this).permitirAjustes(5)
        contenido.postDelayed({
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).setData(Uri.parse("package:$packageName")))
            } catch (e: Exception) {
                Toast.makeText(this, "No se pudo abrir la pantalla de acceso", Toast.LENGTH_LONG).show()
            }
        }, 900)
    }

    private fun alternarVerificacion() {
        if (Storage.exigirCodigo(this)) {
            requiereAdmin {
                Storage.activarCodigo(this, false)
                Toast.makeText(this, "Verificación desactivada", Toast.LENGTH_SHORT).show()
                mostrar(Pantalla.CONFIG)
            }
        } else {
            pedirCodigo(alExito = {
                Storage.activarCodigo(this, true)
                Toast.makeText(this, "Verificación activada", Toast.LENGTH_SHORT).show()
                mostrar(Pantalla.CONFIG)
            })
        }
    }

    private fun mostrarPermisos() {
        val owner = PolicyManager(this).esOwner()
        val ubic = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        fun m(b: Boolean) = if (b) "✓" else "✗"
        AlertDialog.Builder(this).setTitle("Permisos otorgados")
            .setMessage("${m(owner)}  Bloqueo de aplicaciones\n${m(ubic)}  Control de ubicación\n${m(owner)}  Protección contra desinstalación")
            .setPositiveButton("Cerrar", null).show()
    }

    // ============================================================ Bloqueo al abrir la app
    private fun bloqueada() = Storage.enrolado(this) && Storage.exigirCodigo(this) && !autenticado()

    override fun onStart() {
        super.onStart()
        if (bloqueada()) dibujar(true, null, false, vistaBloqueo())
        // Al abrir la app, trae los cambios que el administrador hizo en el panel y refresca la lista si está a la vista
        if (Storage.enrolado(this)) Sincronizador.ahora(this) {
            runOnUiThread { if (!bloqueada() && (actual == Pantalla.APPS || actual == Pantalla.INICIO)) mostrar(actual) }
        }
    }

    /** Al salir de la app, hay que volver a ingresar el código. */
    override fun onStop() {
        super.onStop()
        if (Storage.graciaMin(this) == 0) autenticadoHasta = 0L   // «cada vez»: se olvida al salir
    }

    private fun vistaBloqueo(): View {
        val campo = estiloCampo(EditText(this).apply {
            hint = "Código del administrador"; inputType = InputType.TYPE_CLASS_NUMBER
            gravity = Gravity.CENTER; textSize = 20f
        })
        val error = TextView(this).apply {
            textSize = 13f; setTextColor(Color.parseColor("#FF9E9E")); gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0)
        }
        val desbloquear = boton("Desbloquear", Colores.AZUL) {}
        desbloquear.setOnClickListener {
            val clave = Storage.claveEquipo(this)
            if (clave == null) {
                error.text = "Equipo sin clave asignada"
            } else {
                when (UnlockCode.validar(this, clave, campo.text.toString().trim())) {
                    UnlockCode.Resultado.CORRECTO -> { iniciarSesionAdmin(); mostrar(Pantalla.INICIO) }
                    UnlockCode.Resultado.INCORRECTO -> { error.text = "Código incorrecto"; campo.text.clear() }
                    UnlockCode.Resultado.BLOQUEADO -> { error.text = "Demasiados intentos. Espera 15 minutos." }
                }
            }
        }
        val candado = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.argb(45, 80, 160, 255)) }
            layoutParams = LinearLayout.LayoutParams(dp(150), dp(150)).apply { topMargin = dp(24) }
            addView(logoVista(96).apply { layoutParams = FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER) })
        }
        return col(
            encabezadoMarca("Aplicación de Control y Bloqueo"),
            centrado(candado),
            textoCentrado("Aplicación protegida", 24f, Color.WHITE, true),
            textoCentrado("Ingresa el código del administrador para continuar.", 15f, Color.parseColor("#C9DAF5")),
            bloque(campo), bloque(error), bloque(desbloquear)
        )
    }

    // ============================================================ Código del administrador
    private fun requiereAdmin(alCancelar: () -> Unit = {}, alExito: () -> Unit) {
        if (autenticado()) alExito() else pedirCodigo(alCancelar, alExito)
    }

    private fun pedirCodigo(alCancelar: () -> Unit = {}, alExito: () -> Unit) {
        val campo = EditText(this).apply { hint = "Código del administrador"; inputType = InputType.TYPE_CLASS_NUMBER }
        AlertDialog.Builder(this).setTitle("Código del administrador").setView(campo)
            .setPositiveButton("Continuar") { _, _ ->
                val clave = Storage.claveEquipo(this)
                if (clave == null) { alCancelar(); return@setPositiveButton }
                when (UnlockCode.validar(this, clave, campo.text.toString().trim())) {
                    UnlockCode.Resultado.CORRECTO -> { iniciarSesionAdmin(); alExito() }
                    UnlockCode.Resultado.INCORRECTO -> {
                        Toast.makeText(this, "Código incorrecto", Toast.LENGTH_SHORT).show(); alCancelar()
                    }
                    UnlockCode.Resultado.BLOQUEADO -> {
                        Toast.makeText(this, "Demasiados intentos. Espera 15 minutos.", Toast.LENGTH_LONG).show(); alCancelar()
                    }
                }
            }
            .setNegativeButton("Cancelar") { _, _ -> alCancelar() }
            .setOnCancelListener { alCancelar() }
            .show()
    }

    /** Siempre pide el código de DESACTIVACIÓN (distinto al de abrir apps); nunca usa la sesión ni la gracia. */
    private fun pedirCodigoDesactivar(alExito: () -> Unit) {
        val campo = EditText(this).apply { hint = "Código de desactivación"; inputType = InputType.TYPE_CLASS_NUMBER }
        AlertDialog.Builder(this).setTitle("Código de desactivación")
            .setMessage("Es distinto al código que se usa para abrir aplicaciones. Solo lo da el administrador.")
            .setView(campo)
            .setPositiveButton("Continuar") { _, _ ->
                val clave = Storage.claveEquipo(this) ?: return@setPositiveButton
                when (UnlockCode.validarDesactivar(this, clave, campo.text.toString().trim())) {
                    UnlockCode.Resultado.CORRECTO -> alExito()
                    UnlockCode.Resultado.INCORRECTO -> Toast.makeText(this, "Código incorrecto", Toast.LENGTH_SHORT).show()
                    UnlockCode.Resultado.BLOQUEADO -> Toast.makeText(this, "Demasiados intentos. Espera 15 minutos.", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Cancelar", null).show()
    }

    // ============================================================ Servicio de ubicación
    private fun iniciarServicio() {
        if (!Storage.enrolado(this)) return
        VigilanteJob.programar(this)
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS), 1)
        } else {
            startForegroundService(Intent(this, LocationService::class.java))
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (Storage.enrolado(this) &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            startForegroundService(Intent(this, LocationService::class.java))
        }
    }
}
