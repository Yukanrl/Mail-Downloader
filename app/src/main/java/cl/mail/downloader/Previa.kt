package cl.mail.downloader

import android.app.Dialog
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONObject
import java.io.File
import java.net.URL
import kotlin.concurrent.thread

private fun Context.dp(n: Int) = (n * resources.displayMetrics.density).toInt()
private fun Context.forma(color: String, radio: Int, borde: String) = cristal(this, color, radio, borde)

fun peso(bytes: Long) = if (bytes >= 1L shl 30) "%.1f GB".format(bytes / 1073741824.0)
    else "%.1f MB".format(bytes / 1048576.0)

/** Botón que abre un panel inferior con las opciones y su peso estimado. */
class Selector(context: Context, private val titulo: String, private val opciones: List<String>) : Button(context) {
    var selectedItemPosition = 0
        private set
    val selectedItem: Any get() = opciones[selectedItemPosition]
    var pesos = mapOf<String, Long>()
        set(v) { field = v; pintar() }

    init {
        isAllCaps = false; textSize = 15f; stateListAnimator = null
        background = context.forma("#1A1A1A", 20, "#262626")
        setOnClickListener { abrir() }
        pintar()
    }

    fun reiniciar() { selectedItemPosition = 0; pesos = emptyMap() }

    private fun nombre(o: String) = if (o.toIntOrNull() != null) "${o}p" else o
    private fun detalle(o: String) = pesos[o]?.let { "≈ " + peso(it) }

    private fun pintar() {
        val o = opciones[selectedItemPosition]
        text = listOfNotNull(nombre(o), detalle(o)).joinToString("  ·  ") + "   ▾"
    }

    private fun abrir() {
        val panel = Dialog(context)
        panel.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val caja = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(18), context.dp(18), context.dp(18), context.dp(24))
            background = context.forma("#101010", 28, "#101010")
        }
        caja.addView(TextView(context).apply { text = titulo; textSize = 20f; setTextColor(Color.WHITE) })
        opciones.forEachIndexed { i, o ->
            if (i == 0) return@forEachIndexed
            val elegida = i == selectedItemPosition
            caja.addView(Button(context).apply {
                isAllCaps = false; textSize = 16f; stateListAnimator = null
                text = (if (elegida) "✔  " else "") + nombre(o) + "     " +
                    (detalle(o) ?: "peso desconocido")
                setTextColor(Color.parseColor(if (elegida) "#FFB066" else "#FFFFFF"))
                background = context.forma(if (elegida) "#3D2512" else "#1C1C1C", 24, "#D9772B")
                setOnClickListener { selectedItemPosition = i; pintar(); panel.dismiss() }
            }, LinearLayout.LayoutParams(-1, context.dp(52)).apply { topMargin = context.dp(8) })
        }
        panel.setContentView(ScrollView(context).apply { addView(caja) })
        panel.show()
        panel.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(-1, -2)
        }
    }
}

/** Tarjeta con miniatura, título y peso del video del enlace pegado. */
class Previa(context: Context, private val video: Selector, private val audio: Selector) : LinearLayout(context) {
    private val imagen = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private val info = TextView(context).apply { textSize = 13f; setTextColor(Color.parseColor("#CCCCCC")) }
    private var ultimo = ""
    private var analizado = ""
    private var buscando = false
    var miniatura: String? = null
        private set

    fun limpiar() {
        ultimo = ""; analizado = ""; buscando = false; miniatura = null
        video.reiniciar(); audio.reiniciar()
        visibility = View.GONE
    }

    /** Verdadero mientras falta o está en curso la búsqueda del enlace. */
    fun ocupada(texto: String) = buscando ||
        (texto.trim().startsWith("http") && texto.trim() != analizado)

    init {
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
        imagen.background = context.forma("#1A1A1A", 14, "#262626")
        imagen.clipToOutline = true
        addView(imagen, LayoutParams(context.dp(112), context.dp(72)))
        addView(info.apply { setPadding(context.dp(12), 0, 0, 0) }, LayoutParams(0, -2, 1f))
    }

    // Se llama cada medio segundo: analiza cuando el enlace deja de cambiar
    fun revisar(texto: String, listo: Boolean) {
        val enlace = texto.trim()
        val estable = enlace == ultimo
        ultimo = enlace
        if (!estable || !listo || enlace == analizado) return
        analizado = enlace
        buscando = false
        video.reiniciar(); audio.reiniciar()
        imagen.setImageDrawable(null)
        visibility = if (enlace.startsWith("http")) View.VISIBLE else View.GONE
        if (visibility == View.GONE) return
        info.text = "Buscando información del video..."
        buscando = true
        thread {
            try {
                // Lo consultado en las últimas 24 horas se lee del teléfono
                val clave = File(context.cacheDir, "previa_${enlace.hashCode()}.json")
                val portada = File(context.cacheDir, "previa_${enlace.hashCode()}.jpg")
                val guardado = runCatching { JSONObject(clave.readText()) }.getOrNull()?.takeIf {
                    it.optString("enlace") == enlace && System.currentTimeMillis() - clave.lastModified() < 86_400_000
                }
                val datos = guardado ?: consultar(enlace).also { clave.writeText(it.toString()) }
                var foto = if (guardado != null) BitmapFactory.decodeFile(portada.path) else null
                if (foto == null) foto = runCatching {
                    URL(datos.getString("thumbnail")).openStream().use { BitmapFactory.decodeStream(it) }
                }.getOrNull()?.also { b ->
                    portada.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }
                }
                fun mapa(j: JSONObject) = j.keys().asSequence().associateWith { j.getLong(it) }
                val pv = mapa(datos.getJSONObject("v"))
                val pa = mapa(datos.getJSONObject("a"))
                val seg = datos.optInt("duration")
                post {
                    if (analizado != enlace) return@post
                    buscando = false
                    miniatura = datos.optString("thumbnail")
                    video.pesos = pv; audio.pesos = pa
                    imagen.setImageBitmap(foto)
                    info.text = datos.optString("title").take(70) +
                        (if (seg > 0) "\n⏱ %d:%02d".format(seg / 60, seg % 60) else "") +
                        (pv["Mejor"]?.let { "  ·  ≈ " + peso(it) } ?: "")
                }
            } catch (e: Exception) {
                post {
                    if (analizado == enlace) {
                        buscando = false
                        info.text = "No se pudo obtener la vista previa."
                    }
                }
            }
        }
    }

    private fun consultar(enlace: String): JSONObject {
        val pedido = YoutubeDLRequest(enlace)
        pedido.addOption("-J")
        pedido.addOption("--socket-timeout", "20")
        pedido.addOption("--no-playlist")
        val host = Uri.parse(enlace).host.orEmpty().lowercase()
        val cuenta = if ("instagram" in host) "instagram" else if ("tiktok" in host) "tiktok"
            else if (host == "x.com" || "twitter" in host) "x" else null
        val cookies = cuenta?.let { File(context.filesDir, "$it.txt") }
        if (cookies?.exists() == true) pedido.addOption("--cookies", cookies.path)
        var json = JSONObject(YoutubeDL.getInstance().execute(pedido).out)
        json.optJSONArray("entries")?.optJSONObject(0)?.let { json = it }
        val (pv, pa) = calcular(json)
        return JSONObject().put("enlace", enlace).put("title", json.optString("title"))
            .put("thumbnail", json.optString("thumbnail"))
            .put("duration", json.optDouble("duration", 0.0).toInt())
            .put("v", JSONObject(pv)).put("a", JSONObject(pa))
    }

    private fun calcular(json: JSONObject): Pair<Map<String, Long>, Map<String, Long>> {
        val dur = json.optDouble("duration", 0.0)
        val lista = json.optJSONArray("formats")
        val formatos = (0 until (lista?.length() ?: 0)).map { lista!!.getJSONObject(it) }
            .filter { "watermarked" !in it.optString("format_note") }
        fun num(f: JSONObject, k: String) = f.optDouble(k, 0.0).let { if (it.isNaN()) 0.0 else it }
        fun bytes(f: JSONObject): Long {
            val directo = maxOf(num(f, "filesize"), num(f, "filesize_approx"))
            return (if (directo > 0) directo else num(f, "tbr") * dur * 125).toLong()
        }
        fun lado(f: JSONObject): Int {
            val a = num(f, "width").toInt()
            val b = num(f, "height").toInt()
            return if (a > 0 && b > 0) minOf(a, b) else maxOf(a, b)
        }
        val sonido = formatos.filter { it.optString("vcodec") == "none" }.maxOfOrNull { bytes(it) } ?: 0L
        val videos = formatos.filter { it.optString("vcodec") != "none" }
        val porCalidad = mutableMapOf<String, Long>()
        for (c in listOf("Mejor", "1080", "720", "480", "360")) {
            val tope = c.toIntOrNull() ?: Int.MAX_VALUE
            val elegido = videos.filter { lado(it) <= tope }.maxWithOrNull(
                compareBy<JSONObject>({ lado(it) }, { it.optString("vcodec").startsWith("avc") }, { bytes(it) }))
                ?: continue
            val total = bytes(elegido) + if (elegido.optString("acodec") == "none") sonido else 0L
            if (bytes(elegido) > 0) porCalidad[c] = total
        }
        val porAudio = if (dur <= 0) emptyMap() else listOf(320, 256, 192, 128)
            .associate { "MP3 $it kbps" to (it * dur * 125).toLong() } + ("FLAC" to (800 * dur * 125).toLong())
        return porCalidad to porAudio
    }
}

/** Ventana de aviso con el estilo de la app. */
class Ventana(private val context: Context) {
    private val panel = Dialog(context)
    private val caja = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(context.dp(22), context.dp(22), context.dp(22), context.dp(18))
        background = context.forma("#121212", 28, "#262626")
    }

    private fun texto(t: String, tam: Float, color: String) = apply {
        caja.addView(TextView(context).apply {
            text = t; textSize = tam; setTextColor(Color.parseColor(color))
            setPadding(0, 0, 0, context.dp(10))
        })
    }

    private fun boton(t: String, color: String, accion: ((Any?, Int) -> Unit)?) = apply {
        caja.addView(Button(context).apply {
            text = t; isAllCaps = false; textSize = 15f; stateListAnimator = null
            background = context.forma(color, 26, color)
            setOnClickListener { panel.dismiss(); accion?.invoke(null, 0) }
        }, LinearLayout.LayoutParams(-1, context.dp(50)).apply { topMargin = context.dp(8) })
    }

    fun setTitle(t: String) = texto(t, 20f, "#FFFFFF")
    fun setMessage(t: String) = texto(t, 15f, "#BBBBBB")
    fun setPositiveButton(t: String, accion: ((Any?, Int) -> Unit)?) = boton(t, "#D9772B", accion)
    fun setNegativeButton(t: String, accion: ((Any?, Int) -> Unit)?) = boton(t, "#222222", accion)

    fun show() {
        panel.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        panel.setContentView(ScrollView(context).apply { addView(caja) })
        panel.show()
        panel.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout((context.resources.displayMetrics.widthPixels * 0.86).toInt(), -2)
        }
    }
}
