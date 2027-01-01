package cl.mail.downloader

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable

/** Superficie plana y redondeada. */
fun cristal(c: Context, color: String, radio: Int, borde: String): Drawable {
    val d = c.resources.displayMetrics.density
    return GradientDrawable().apply {
        setColor(Color.parseColor(color))
        cornerRadius = radio * d
        setStroke(d.toInt().coerceAtLeast(1), Color.parseColor(borde))
    }
}

/** Fondo negro con luces naranjas suaves, para dar profundidad. */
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
