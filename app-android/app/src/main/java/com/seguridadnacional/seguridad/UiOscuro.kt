package com.seguridadnacional.seguridad

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Fondo azul marino de las pantallas oscuras. */
fun Context.fondoOscuro() = GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    intArrayOf(Color.parseColor("#0B3A8C"), Color.parseColor("#06214F"), Color.parseColor("#031433"))
)

fun Context.logoVista(tamDp: Int) = ImageView(this).apply {
    setImageResource(R.drawable.ic_logo)
    layoutParams = LinearLayout.LayoutParams(dp(tamDp), dp(tamDp))
}

fun Context.centrado(v: View) = LinearLayout(this).apply { gravity = Gravity.CENTER_HORIZONTAL; addView(v) }

fun Context.textoCentrado(t: String, tam: Float, color: Int, negrita: Boolean = false) = TextView(this).apply {
    text = t; textSize = tam; setTextColor(color); gravity = Gravity.CENTER
    if (negrita) setTypeface(null, Typeface.BOLD)
    setPadding(dp(24), dp(4), dp(24), dp(4))
}

/** Logo + nombre, como en el diseño. Con subtítulo lleva una línea divisoria. */
fun Context.encabezadoMarca(subtitulo: String? = null) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER
    setPadding(dp(24), dp(24), dp(24), dp(8))
    addView(logoVista(56))
    if (subtitulo != null) addView(View(context).apply {
        setBackgroundColor(Color.argb(110, 255, 255, 255))
        layoutParams = LinearLayout.LayoutParams(dp(1), dp(60)).apply { setMargins(dp(14), 0, dp(14), 0) }
    })
    addView(LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { if (subtitulo == null) marginStart = dp(12) }
        addView(TextView(context).apply {
            text = "Seguridad\nNacional"; textSize = 22f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
        })
        if (subtitulo != null) addView(TextView(context).apply {
            text = subtitulo; textSize = 12f; setTextColor(Colores.AZUL_CLARO)
        })
    })
}

fun Context.pillEstado(texto: String, color: Int) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    background = fondo(color, 24)
    setPadding(dp(18), dp(10), dp(22), dp(10))
    layoutParams = LinearLayout.LayoutParams(-2, -2)
    addView(iconoVista(R.drawable.ic_check_circle, 22, Color.WHITE))
    addView(TextView(context).apply {
        text = texto; textSize = 16f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD); setPadding(dp(8), 0, 0, 0)
    })
}

/** Tarjeta clara para usar sobre fondo oscuro. */
fun Context.tarjetaClara(vararg v: View) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = fondo(Color.parseColor("#EAF1FC"), 18)
    setPadding(dp(18), dp(16), dp(18), dp(16))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(20), dp(14), dp(20), 0) }
    v.forEach { addView(it) }
}

fun Context.tarjetaDato(icono: Int, titulo: String, valor: String, colorIcono: Int, colorValor: Int = Colores.GRIS) =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background = fondo(Color.parseColor("#F2F6FD"), 16)
        setPadding(dp(8), dp(14), dp(8), dp(14))
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) }
        addView(iconoVista(icono, 28, colorIcono))
        addView(TextView(context).apply {
            text = titulo; textSize = 13f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, dp(6), 0, 0)
        })
        addView(TextView(context).apply { text = valor; textSize = 13f; setTextColor(colorValor); gravity = Gravity.CENTER })
    }

fun Context.filaDosTarjetas(a: View, b: View) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    setPadding(dp(14), 0, dp(14), 0)
    addView(a); addView(b)
}
