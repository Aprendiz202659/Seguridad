package com.seguridadnacional.seguridad

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** Ventana que pide el código del administrador para entrar a una aplicación bloqueada. */
class CodigoAppActivity : Activity() {
    private var pkg = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        pkg = intent.getStringExtra("pkg") ?: ""
        val nombre = intent.getStringExtra("nombre") ?: pkg
        fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

        val titulo = TextView(this).apply { text = "Aplicación bloqueada"; textSize = 22f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER }
        val sub = TextView(this).apply { text = "$nombre está protegida.\nIngresa el código del administrador para abrirla."; textSize = 15f; setTextColor(Color.parseColor("#B8C7E6")); gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(20)) }
        val campo = EditText(this).apply {
            hint = "Código"; inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            textSize = 24f; gravity = Gravity.CENTER; setTextColor(Color.BLACK); setHintTextColor(Color.GRAY)
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(12).toFloat() }
            setPadding(dp(12), dp(14), dp(12), dp(14))
        }
        val error = TextView(this).apply { textSize = 14f; setTextColor(Color.parseColor("#FF8A8A")); gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0) }
        val ok = Button(this).apply { text = "Entrar"; filterTouchesWhenObscured = true; setOnClickListener { validar(campo.text.toString().trim(), error) } }
        val cancelar = Button(this).apply { text = "Cancelar"; setOnClickListener { irAlInicio() } }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0A1F44")); setPadding(dp(28), dp(28), dp(28), dp(28))
            addView(titulo); addView(sub); addView(campo); addView(error); addView(ok); addView(cancelar)
        })
    }

    private fun validar(codigo: String, error: TextView) {
        val clave = Storage.claveEquipo(this)
        if (clave == null) { error.text = "El equipo aún no está enrolado"; return }
        when (UnlockCode.validar(this, clave, codigo)) {
            UnlockCode.Resultado.CORRECTO -> {
                Storage.permitirApp(this, pkg, System.currentTimeMillis() + 30 * 60 * 1000L)
                Storage.registrar(this, "Código correcto: acceso a $pkg por 30 min", 0)
                // Vuelve a abrir la app para que quede al frente
                packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                finish()
            }
            UnlockCode.Resultado.INCORRECTO -> error.text = "Código incorrecto"
            UnlockCode.Resultado.BLOQUEADO -> error.text = "Demasiados intentos. Espera 15 minutos."
        }
    }

    private fun irAlInicio() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    @Deprecated("Atrás equivale a cancelar")
    override fun onBackPressed() = irAlInicio()
}
