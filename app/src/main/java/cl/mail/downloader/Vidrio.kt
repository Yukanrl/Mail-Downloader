package cl.mail.downloader

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable

private fun mezclar(a: Int, b: Int, p: Float, alfa: Int) = Color.argb(alfa,
    (Color.red(a) * (1 - p) + Color.red(b) * p).toInt(),
    (Color.green(a) * (1 - p) + Color.green(b) * p).toInt(),
    (Color.blue(a) * (1 - p) + Color.blue(b) * p).toInt())

/** Superficie tipo vidrio: translúcida, con brillo arriba y borde de luz. */
fun cristal(c: Context, color: String, radio: Int, borde: String): Drawable {
    val d = c.resources.displayMetrics.density
    val base = Color.parseColor(color)
    // Los tonos oscuros dejan ver el fondo; el naranjo queda sólido
    val alfa = if (Color.red(base) < 100) 0xD4 else 0xFF
    val luz = if (Color.red(base) < 100) 0.11f else 0.25f
    return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(
        mezclar(base, Color.WHITE, luz, alfa), mezclar(base, Color.WHITE, 0.03f, alfa),
        mezclar(base, Color.BLACK, 0.18f, alfa))).apply {
        cornerRadius = radio * d
        setStroke(d.toInt().coerceAtLeast(1),
            if (borde.equals(color, true)) Color.argb(0x30, 255, 255, 255) else Color.parseColor(borde))
    }
}

/** Fondo negro con luces naranjas suaves, para que el vidrio tenga profundidad. */
fun fondo(c: Context): Drawable {
    val d = c.resources.displayMetrics.density
    fun luz(x: Float, y: Float, radio: Int) = GradientDrawable().apply {
        gradientType = GradientDrawable.RADIAL_GRADIENT
        colors = intArrayOf(Color.argb(0x55, 0xD9, 0x77, 0x2B), Color.TRANSPARENT)
        setGradientCenter(x, y)
        gradientRadius = radio * d
    }
    return LayerDrawable(arrayOf(GradientDrawable().apply { setColor(Color.BLACK) },
        luz(0.95f, 0.08f, 260), luz(0f, 0.55f, 280), luz(0.9f, 0.95f, 240)))
}
