package com.seguridadnacional.seguridad

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import androidx.core.content.ContextCompat

/** Marco decorativo con esquinas azules y una línea que se desplaza, como en el diseño. */
class MarcoEscaneo(ctx: Context) : View(ctx) {
    private val trazo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = ctx.dp(4).toFloat()
        color = Color.parseColor("#3FA2FF"); strokeCap = Paint.Cap.ROUND
    }
    private val fondo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 120, 180, 255) }
    private val linea = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = ctx.dp(3).toFloat(); color = Color.parseColor("#7CC4FF") }
    private val icono = ContextCompat.getDrawable(ctx, R.drawable.ic_qr)?.mutate()?.apply { setTint(Color.argb(90, 255, 255, 255)) }
    private var t = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2200; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val m = trazo.strokeWidth
        val r = context.dp(22).toFloat(); val l = context.dp(46).toFloat()
        c.drawRoundRect(m, m, w - m, h - m, r, r, fondo)
        icono?.let {
            val s = (minOf(w, h) * 0.5f).toInt()
            it.setBounds(((w - s) / 2).toInt(), ((h - s) / 2).toInt(), ((w + s) / 2).toInt(), ((h + s) / 2).toInt())
            it.draw(c)
        }
        val y = m + t * (h - 2 * m)
        c.drawLine(m * 3, y, w - m * 3, y, linea)

        val p = Path()
        p.moveTo(m, m + l); p.lineTo(m, m + r); p.arcTo(RectF(m, m, m + 2 * r, m + 2 * r), 180f, 90f); p.lineTo(m + l, m)
        p.moveTo(w - m - l, m); p.lineTo(w - m - r, m); p.arcTo(RectF(w - m - 2 * r, m, w - m, m + 2 * r), 270f, 90f); p.lineTo(w - m, m + l)
        p.moveTo(w - m, h - m - l); p.lineTo(w - m, h - m - r); p.arcTo(RectF(w - m - 2 * r, h - m - 2 * r, w - m, h - m), 0f, 90f); p.lineTo(w - m - l, h - m)
        p.moveTo(m + l, h - m); p.lineTo(m + r, h - m); p.arcTo(RectF(m, h - m - 2 * r, m + 2 * r, h - m), 90f, 90f); p.lineTo(m, h - m - l)
        c.drawPath(p, trazo)
    }
}
