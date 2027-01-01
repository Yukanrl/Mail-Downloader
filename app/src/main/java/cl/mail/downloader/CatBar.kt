package cl.mail.downloader

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.sin

/** Barra de progreso con un gatito que corre. */
class CatBar(context: Context) : View(context) {
    var progress = 0
        set(v) { field = v; invalidate() }
    var corriendo = false
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    override fun onDraw(c: Canvas) {
        val u = height / 58f
        c.scale(u, u)
        val ancho = width / u
        val x = 26 + (ancho - 52) * progress / 100f
        fun color(hex: String) { p.color = Color.parseColor(hex) }

        color("#262626"); c.drawRoundRect(0f, 46f, ancho, 56f, 5f, 5f, p)
        color("#D9772B"); c.drawRoundRect(0f, 46f, x, 56f, 5f, 5f, p)

        val t = if (corriendo) SystemClock.uptimeMillis() / 70f else 0f
        val paso = if (corriendo) sin(t) * 7 else 0f
        val y = if (corriendo) sin(t * 2) * 1.5f else 0f
        c.save()
        c.scale(0.86f, 0.86f, x, 46f)  // gatito un poco más chico
        color("#F39A4B")
        p.strokeWidth = 4f
        // patas y cola
        c.drawLine(x - 10, 32 + y, x - 12 - paso, 44f, p)
        c.drawLine(x - 6, 32 + y, x - 6 + paso, 44f, p)
        c.drawLine(x + 6, 32 + y, x + 6 - paso, 44f, p)
        c.drawLine(x + 10, 32 + y, x + 12 + paso, 44f, p)
        c.drawLine(x - 14, 26 + y, x - 24, 14 + y + paso / 2, p)
        // cuerpo, cabeza y orejas
        c.drawOval(x - 17, 20 + y, x + 13, 37 + y, p)
        c.drawCircle(x + 14, 21 + y, 10f, p)
        val orejas = Path().apply {
            moveTo(x + 5, 18 + y); lineTo(x + 7, 5 + y); lineTo(x + 15, 13 + y)
            moveTo(x + 14, 13 + y); lineTo(x + 22, 6 + y); lineTo(x + 23, 19 + y)
        }
        c.drawPath(orejas, p)
        color("#1A1A1A")
        c.drawCircle(x + 14, 20 + y, 1.6f, p)
        c.drawCircle(x + 20, 20 + y, 1.6f, p)
        c.restore()
        if (corriendo) postInvalidateOnAnimation()
    }
}
