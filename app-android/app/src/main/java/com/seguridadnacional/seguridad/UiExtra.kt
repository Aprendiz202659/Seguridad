package com.seguridadnacional.seguridad

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun horaCorta(ms: Long): String = SimpleDateFormat("h:mm a", Locale("es", "CO")).format(Date(ms))

fun fechaCorta(ms: Long): String {
    if (ms == 0L) return "Aún sin reportes"
    val a = Calendar.getInstance(); val b = Calendar.getInstance().apply { timeInMillis = ms }
    val hoy = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    return if (hoy) "Hoy, ${horaCorta(ms)}" else SimpleDateFormat("dd/MM, h:mm a", Locale("es", "CO")).format(Date(ms))
}

fun Context.col(vararg vistas: View) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(0, 0, 0, dp(24))
    vistas.forEach { addView(it) }
}

fun Context.bloque(vista: View) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(16), dp(8), dp(16), 0)
    addView(vista)
}

fun Context.divisorPlano() = View(this).apply {
    setBackgroundColor(Colores.DIVISOR)
    layoutParams = LinearLayout.LayoutParams(-1, dp(1))
}

fun Context.filaDato(icono: Int, etiqueta: String, valor: String, color: Int = Colores.AZUL) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setPadding(0, dp(10), 0, dp(10))
    addView(circuloIcono(icono, color, 42))
    addView(LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) }
        addView(TextView(context).apply { text = etiqueta; textSize = 13f; setTextColor(Colores.GRIS) })
        addView(TextView(context).apply {
            text = valor; textSize = 16f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD)
        })
    })
}

fun Context.botonContorno(texto: String, color: Int, icono: Int?, alClic: () -> Unit) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER
    background = fondo(Color.WHITE, 12, color)
    layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) }
    if (icono != null) addView(iconoVista(icono, 22, color))
    addView(TextView(context).apply {
        this.text = texto; textSize = 16f; setTextColor(color); setTypeface(null, Typeface.BOLD)
        setPadding(if (icono != null) dp(10) else 0, 0, 0, 0)
    })
    isClickable = true
    setOnClickListener { alClic() }
}

fun Context.campoBusqueda(): Pair<LinearLayout, EditText> {
    val campo = EditText(this).apply {
        hint = "Buscar aplicación..."; background = null; textSize = 15f; maxLines = 1
        inputType = InputType.TYPE_CLASS_TEXT
        setTextColor(Colores.TEXTO); setHintTextColor(Colores.GRIS)
        layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(8) }
    }
    val caja = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = fondo(Color.parseColor("#E3EAF6"), 14)
        setPadding(dp(14), 0, dp(14), 0)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(16), dp(16), 0) }
        addView(iconoVista(R.drawable.ic_search, 22, Colores.GRIS))
        addView(campo)
    }
    return caja to campo
}
