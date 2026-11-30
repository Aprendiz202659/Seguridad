package com.seguridadnacional.seguridad

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.*

/** Paleta de la app. Para cambiar los colores, edita solo estos valores. */
object Colores {
    val AZUL_OSCURO = Color.parseColor("#0B2545")
    val AZUL_FIN = Color.parseColor("#143A6E")
    val AZUL = Color.parseColor("#1D6FE5")
    val AZUL_CLARO = Color.parseColor("#A9C7F5")
    val VERDE = Color.parseColor("#16A34A")
    val AMBAR = Color.parseColor("#D97706")
    val ROJO = Color.parseColor("#DC2626")
    val FONDO = Color.parseColor("#EEF2F8")
    val TARJETA = Color.WHITE
    val TEXTO = Color.parseColor("#1E293B")
    val GRIS = Color.parseColor("#64748B")
    val BORDE = Color.parseColor("#CBD5E1")
    val DIVISOR = Color.parseColor("#E8EDF4")
}

fun Context.dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

fun Context.fondo(color: Int, radioDp: Int, borde: Int? = null) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radioDp).toFloat()
    if (borde != null) setStroke(dp(1), borde)
}

private fun tinte(color: Int, alfa: Int = 36) = Color.argb(alfa, Color.red(color), Color.green(color), Color.blue(color))

fun Context.iconoVista(res: Int, tamDp: Int, color: Int) = ImageView(this).apply {
    setImageResource(res); setColorFilter(color)
    layoutParams = LinearLayout.LayoutParams(dp(tamDp), dp(tamDp))
}

/** Círculo de color suave con un ícono dentro. */
fun Context.circuloIcono(res: Int, color: Int, tamDp: Int = 44): View = FrameLayout(this).apply {
    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(tinte(color, 40)) }
    layoutParams = LinearLayout.LayoutParams(dp(tamDp), dp(tamDp))
    addView(ImageView(context).apply {
        setImageResource(res); setColorFilter(color)
        layoutParams = FrameLayout.LayoutParams(dp(tamDp / 2), dp(tamDp / 2), Gravity.CENTER)
    })
}

/** Cabecera con degradado, escudo y nombre. */
fun Context.cabecera(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Colores.AZUL_OSCURO, Colores.AZUL_FIN)).apply {
        val r = dp(28).toFloat(); cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, r, r, r, r)
    }
    setPadding(dp(24), dp(52), dp(24), dp(56))
    addView(iconoVista(R.drawable.ic_shield, 36, Color.WHITE))
    addView(LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), 0, 0, 0)
        addView(TextView(context).apply {
            text = "Seguridad"; textSize = 24f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
        })
        addView(TextView(context).apply {
            text = "Seguridad Nacional"; textSize = 13f; setTextColor(Colores.AZUL_CLARO)
        })
    })
}

/** Tarjeta destacada que se solapa con la cabecera. */
fun Context.hero(icono: Int, color: Int, titulo: String, subtitulo: String) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    gravity = Gravity.CENTER_HORIZONTAL
    background = fondo(Colores.TARJETA, 20)
    elevation = dp(6).toFloat()
    setPadding(dp(20), dp(24), dp(20), dp(24))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), -dp(28), dp(16), 0) }
    addView(circuloIcono(icono, color, 76))
    addView(TextView(context).apply {
        text = titulo; textSize = 21f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD)
        gravity = Gravity.CENTER; setPadding(0, dp(14), 0, dp(4))
    })
    addView(TextView(context).apply {
        text = subtitulo; textSize = 14f; setTextColor(Colores.GRIS); gravity = Gravity.CENTER
    })
}

fun Context.tarjeta(vararg vistas: View): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = fondo(Colores.TARJETA, 16)
    elevation = dp(2).toFloat()
    setPadding(dp(20), dp(16), dp(20), dp(20))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(16), dp(16), 0) }
    vistas.forEach { addView(it) }
}

fun Context.divisor() = View(this).apply {
    setBackgroundColor(Colores.DIVISOR)
    layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { marginStart = dp(74) }
}

/** Tarjeta que contiene filas tocables separadas por líneas. */
fun Context.tarjetaLista(vararg filas: View): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = fondo(Colores.TARJETA, 16)
    clipToOutline = true
    elevation = dp(2).toFloat()
    setPadding(0, dp(4), 0, dp(4))
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(16), dp(16), dp(16), 0) }
    filas.forEachIndexed { i, f -> if (i > 0) addView(divisor()); addView(f) }
}

/** Fila tocable tipo "ajustes": ícono, título, descripción y flecha. */
fun Context.fila(icono: Int, titulo: String, sub: String, color: Int, alClic: () -> Unit): LinearLayout {
    val ripple = TypedValue().also { theme.resolveAttribute(android.R.attr.selectableItemBackground, it, true) }
    return LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(14), dp(12), dp(14))
        setBackgroundResource(ripple.resourceId)
        addView(circuloIcono(icono, color, 44))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) }
            addView(TextView(context).apply {
                text = titulo; textSize = 16f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD)
            })
            addView(TextView(context).apply { text = sub; textSize = 13f; setTextColor(Colores.GRIS) })
        })
        addView(iconoVista(R.drawable.ic_chevron, 22, Colores.BORDE))
        setOnClickListener { alClic() }
    }
}

fun Context.seccion(titulo: String) = TextView(this).apply {
    text = titulo.uppercase(); textSize = 12f; setTextColor(Colores.GRIS)
    setTypeface(null, Typeface.BOLD); letterSpacing = 0.08f
    setPadding(0, 0, 0, dp(6))
}

fun Context.dato(etiqueta: String, valor: String) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    setPadding(0, dp(7), 0, dp(7))
    addView(TextView(context).apply {
        text = etiqueta; textSize = 14f; setTextColor(Colores.GRIS)
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
    })
    addView(TextView(context).apply {
        text = valor; textSize = 14f; setTextColor(Colores.TEXTO); setTypeface(null, Typeface.BOLD); gravity = Gravity.END
    })
}

fun Context.etiqueta(texto: String, tam: Float = 15f, color: Int = Colores.TEXTO, negrita: Boolean = false) =
    TextView(this).apply {
        text = texto; textSize = tam; setTextColor(color)
        if (negrita) setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(4), 0, dp(4))
    }

fun Context.pill(texto: String, color: Int) = TextView(this).apply {
    text = texto; textSize = 14f; setTextColor(color); setTypeface(null, Typeface.BOLD)
    background = fondo(tinte(color), 20)
    gravity = Gravity.CENTER
    setPadding(dp(14), dp(6), dp(14), dp(6))
    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(8) }
}

fun Context.boton(texto: String, color: Int, alClic: () -> Unit) = Button(this).apply {
    text = texto; isAllCaps = false; textSize = 16f
    setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
    background = fondo(color, 12)
    stateListAnimator = null
    layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) }
    setOnClickListener { alClic() }
}

fun Context.estiloCampo(e: EditText) = e.apply {
    background = fondo(Color.WHITE, 12, Colores.BORDE)
    setPadding(dp(14), dp(12), dp(14), dp(12))
    setTextColor(Colores.TEXTO); setHintTextColor(Colores.GRIS)
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
}

fun estiloSwitch(s: Switch) {
    val estados = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    s.thumbTintList = ColorStateList(estados, intArrayOf(Color.WHITE, Color.WHITE))
    s.trackTintList = ColorStateList(estados, intArrayOf(Colores.AZUL, Color.parseColor("#CBD5E1")))
}
