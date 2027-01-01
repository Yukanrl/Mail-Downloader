package cl.mail.downloader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL

object Historial {
    private fun archivo(c: Context) = File(c.filesDir, "historial.json")

    fun leer(c: Context) = runCatching { JSONArray(archivo(c).readText()) }.getOrDefault(JSONArray())

    // Los más nuevos quedan primero; se guardan hasta 100
    @Synchronized
    fun agregar(c: Context, final: File, uri: Uri?, enlace: String, tipo: String, miniUrl: String?) {
        val foto = runCatching {
            if (tipo == "AUDIO") URL(miniUrl).openStream().use { BitmapFactory.decodeStream(it) }
            else if (tipo == "GIF") BitmapFactory.decodeFile(final.path)
            else MediaMetadataRetriever().run {
                setDataSource(final.path)
                getFrameAtTime(1_000_000).also { release() }
            }
        }.getOrNull()
        var mini = ""
        if (foto != null) {
            val destino = File(c.filesDir, "mini_${System.currentTimeMillis()}.jpg")
            val chica = Bitmap.createScaledBitmap(foto, 240, maxOf(1, 240 * foto.height / foto.width), true)
            destino.outputStream().use { chica.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            mini = destino.path
        }
        val lista = JSONArray().put(JSONObject().put("nombre", final.nameWithoutExtension)
            .put("enlace", enlace).put("tipo", tipo).put("uri", uri?.toString() ?: "").put("mini", mini))
        val antes = leer(c)
        for (i in 0 until minOf(antes.length(), 99)) lista.put(antes.get(i))
        archivo(c).writeText(lista.toString())
    }

    fun borrar(c: Context) {
        c.filesDir.listFiles()?.filter { it.name.startsWith("mini_") }?.forEach { it.delete() }
        archivo(c).delete()
    }
}

class HistorialActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        pintar()
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun forma(color: String) = cristal(this, color, 22, color)
    private fun texto(t: String, tam: Float, color: String) = TextView(this).apply {
        text = t; textSize = tam; setTextColor(Color.parseColor(color))
        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }

    private fun pintar() {
        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(28))
        }
        caja.addView(Button(this).apply {
            text = "‹  Volver"; isAllCaps = false; textSize = 15f
            setTextColor(Color.WHITE); background = forma("#222222"); stateListAnimator = null
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(120), dp(46)).apply { bottomMargin = dp(16) })
        caja.addView(texto("Historial de descargas", 22f, "#FFFFFF"))
        val lista = Historial.leer(this)
        if (lista.length() == 0) caja.addView(texto("Aún no hay descargas.", 15f, "#BBBBBB"))
        for (i in 0 until lista.length()) {
            val d = lista.getJSONObject(i)
            val fila = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = forma("#121212")
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setOnClickListener { abrir(d) }
            }
            fila.addView(ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = forma("#222222"); clipToOutline = true
                val mini = d.optString("mini")
                if (mini.isNotEmpty()) setImageBitmap(BitmapFactory.decodeFile(mini))
                else setImageResource(R.drawable.gato)
            }, LinearLayout.LayoutParams(dp(72), dp(72)))
            val datos = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, 0, 0)
            }
            val n = d.optString("nombre")
            datos.addView(texto(if (n.length > 25) n.take(25) + "..." else n, 17f, "#FFFFFF"))
            datos.addView(texto(d.optString("tipo"), 13f, "#FFB066"))
            val enlace = d.optString("enlace")
            val esWeb = enlace.startsWith("http")
            datos.addView(texto(enlace, 13f, if (esWeb) "#FF9A3D" else "#999999").apply {
                if (esWeb) {
                    paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
                    setPadding(0, dp(6), 0, dp(6))
                    // Abre la publicación original en su app o en el navegador
                    setOnClickListener {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(enlace))) }
                            .onFailure {
                                Toast.makeText(context, "No se pudo abrir el enlace", Toast.LENGTH_LONG).show()
                            }
                    }
                }
            })
            fila.addView(datos, LinearLayout.LayoutParams(0, -2, 1f))
            caja.addView(fila, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
        if (lista.length() > 0) caja.addView(Button(this).apply {
            text = "Borrar historial"; isAllCaps = false; background = forma("#222222")
            setOnClickListener {
                Ventana(this@HistorialActivity).setTitle("Borrar historial")
                    .setMessage("Los archivos descargados no se eliminan.")
                    .setPositiveButton("Borrar") { _, _ -> Historial.borrar(this@HistorialActivity); pintar() }
                    .setNegativeButton("Cancelar", null).show()
            }
        }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(16) })
        setContentView(ScrollView(this).apply { background = fondo(context); addView(caja) })
    }

    private fun abrir(d: JSONObject) {
        val uri = d.optString("uri")
        if (uri.isEmpty()) return
        val mime = when (d.optString("tipo")) { "AUDIO" -> "audio/*"; "GIF" -> "image/gif"; else -> "video/*" }
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(uri), mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }.onFailure { Toast.makeText(this, "No se pudo abrir el archivo", Toast.LENGTH_LONG).show() }
    }
}
