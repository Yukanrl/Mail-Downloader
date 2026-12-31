package cl.mail.downloader

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.drawerlayout.widget.DrawerLayout
import android.view.View
import android.webkit.CookieManager
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.*
import android.view.WindowManager
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.*
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var url: EditText
    private lateinit var nombre: EditText
    private var modoAudio = false
    private lateinit var formato: Spinner
    private lateinit var titulo: TextView
    private lateinit var calidad: Spinner
    private lateinit var barra: ProgressBar
    private lateinit var estado: TextView
    private lateinit var descargar: Button
    private lateinit var cancelar: Button
    private lateinit var abrir: Button
    private var ultimo: Uri? = null
    private lateinit var cajon: DrawerLayout
    private lateinit var gestos: GestureDetector
    private var tipoMime = "video/*"
    @Volatile private var cancelado = false
    private val sitios = listOf("youtube.com", "youtu.be", "twitter.com", "x.com", "instagram.com")
    private val calidades = listOf("Seleccionar calidad", "Mejor", "1080", "720", "480", "360")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 72, 56, 56)
        }
        fun agregar(v: View) = caja.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 })
        fun redondo(color: String) = GradientDrawable().apply {
            setColor(Color.parseColor(color)); cornerRadius = 60f
        }
        fun boton(texto: String, color: String = "#222222", accion: () -> Unit) = Button(this).apply {
            text = texto
            isAllCaps = false
            textSize = 16f
            background = redondo(color)
            stateListAnimator = null
            setOnClickListener { accion() }
            agregar(this)
        }
        fun campo(pista: String) = EditText(this).apply {
            hint = pista
            background = redondo("#161616")
            setPadding(48, 36, 48, 36)
            isSingleLine = true
            agregar(this)
        }
        caja.addView(Button(this).apply {
            text = "☰"
            textSize = 24f
            contentDescription = "Abrir menú"
            background = redondo("#161616")
            setOnClickListener { cajon.openDrawer(Gravity.START) }
        }, LinearLayout.LayoutParams(150, 130))
        agregar(ImageView(this).apply {
            setImageResource(R.drawable.gato)
            adjustViewBounds = true
            maxHeight = 320
        })
        titulo = TextView(this).apply { textSize = 26f; gravity = Gravity.CENTER }
        agregar(titulo)
        url = campo("Enlace de YouTube, X o Instagram")
        nombre = campo("Nombre (opcional)")
        formato = Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item,
                listOf("Seleccionar calidad", "MP3 320 kbps", "MP3 256 kbps", "MP3 192 kbps", "MP3 128 kbps", "FLAC"))
            background = redondo("#161616")
            agregar(this)
        }
        calidad = Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, calidades)
            background = redondo("#161616")
            agregar(this)
        }
        descargar = boton("Descargar", "#D9772B") { iniciar() }
        cancelar = boton("Cancelar") { cancelado = true; YoutubeDL.getInstance().destroyProcessById("job") }
        barra = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        barra.progressTintList = ColorStateList.valueOf(Color.parseColor("#D9772B"))
        estado = TextView(this).apply { text = "Preparando y buscando actualizaciones..."; textSize = 16f }
        agregar(barra)
        agregar(estado)
        abrir = boton("Abrir archivo") {
            ultimo?.let { lanzar(Intent(Intent.ACTION_VIEW).setDataAndType(it, tipoMime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
        }
        boton("Abrir carpeta de descargas") { lanzar(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
        caja.setBackgroundColor(Color.BLACK)
        val menu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#101010"))
            setPadding(40, 96, 40, 40)
            isClickable = true
        }
        fun opcion(texto: String, icono: Int = 0, accion: () -> Unit) = menu.addView(Button(this).apply {
            setCompoundDrawablesRelativeWithIntrinsicBounds(icono, 0, 0, 0)
            compoundDrawablePadding = 24
            setPadding(32, 16, 32, 16)
            text = texto
            isAllCaps = false
            textSize = 16f
            background = redondo("#222222")
            setOnClickListener { cajon.closeDrawers(); accion() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 })
        menu.addView(TextView(this).apply { text = "Mali"; textSize = 28f })
        fun modo(soloAudio: Boolean) {
            if (soloAudio != modoAudio) { url.text.clear(); nombre.text.clear() }
            modoAudio = soloAudio
            formato.visibility = if (soloAudio) View.VISIBLE else View.GONE
            calidad.visibility = if (soloAudio) View.GONE else View.VISIBLE
            titulo.text = if (soloAudio) "Descargar audio" else "Descargar video"
        }
        opcion("Descargar video", R.drawable.ic_video) { modo(false) }
        opcion("Descargar audio", R.drawable.ic_audio) { modo(true) }
        modo(false)
        fun entrar(sitio: String) = startActivity(
            Intent(this, LoginActivity::class.java).putExtra("sitio", sitio))
        opcion("Iniciar sesión en Instagram") { entrar("instagram") }
        opcion("Iniciar sesión en Twitter / X") { entrar("x") }
        opcion("Cerrar sesión") {
            listOf("instagram", "x").forEach { File(filesDir, "$it.txt").delete() }
            CookieManager.getInstance().removeAllCookies(null)
            aviso("Sesiones cerradas")
        }

        cajon = DrawerLayout(this)
        cajon.addView(ScrollView(this).apply { setBackgroundColor(Color.BLACK); addView(caja) },
            DrawerLayout.LayoutParams(-1, -1))
        val ancho = (resources.displayMetrics.widthPixels * 0.8).toInt()
        cajon.addView(menu, DrawerLayout.LayoutParams(ancho, -1, Gravity.START))
        setContentView(cajon)

        // Deslizar a la derecha abre el menú y a la izquierda lo cierra
        gestos = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                val dx = e2.x - (e1?.x ?: return false)
                if (Math.abs(dx) < 150 || Math.abs(dx) < 2 * Math.abs(e2.y - e1.y)) return false
                if (dx > 0) cajon.openDrawer(Gravity.START) else cajon.closeDrawer(Gravity.START)
                return false
            }
        })
        descargar.isEnabled = false
        cancelar.isEnabled = false
        abrir.isEnabled = false
        recibir(intent)

        if (Build.VERSION.SDK_INT in 23..29)
            requestPermissions(arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 2)

        thread {
            try {
                YoutubeDL.getInstance().init(applicationContext)
                FFmpeg.getInstance().init(applicationContext)
            } catch (e: Exception) {
                runOnUiThread { estado.text = "No se pudo iniciar: ${e.message}" }
                return@thread
            }
            runCatching {
                YoutubeDL.getInstance().updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel.STABLE)
            }
            runOnUiThread { descargar.isEnabled = true; estado.text = "Listo." }
        }
    }

    // Permite usar "Compartir > Mali" desde otras apps
    private fun recibir(i: Intent) {
        i.getStringExtra(Intent.EXTRA_TEXT)?.let { texto ->
            url.setText(Regex("https?://\\S+").find(texto)?.value ?: texto)
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); recibir(intent) }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestos.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (cajon.isDrawerOpen(Gravity.START)) cajon.closeDrawers() else super.onBackPressed()
    }

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun lanzar(i: Intent) {
        runCatching { startActivity(i) }.onFailure { aviso("No hay una app para abrirlo") }
    }

    private fun iniciar() {
        val enlace = url.text.toString().trim()
        val host = Uri.parse(enlace).host?.lowercase() ?: ""
        if (sitios.none { host == it || host.endsWith(".$it") }) {
            aviso("Pega un enlace de YouTube, Twitter/X o Instagram")
            return
        }
        val elegida = if (modoAudio) formato else calidad
        if (elegida.selectedItemPosition == 0) {
            AlertDialog.Builder(this)
                .setTitle("Falta la calidad")
                .setMessage("Debes seleccionar una calidad antes de descargar.")
                .setPositiveButton("Entendido", null)
                .show()
            return
        }
        val soloAudio = modoAudio
        val partes = formato.selectedItem.toString().split(" ")
        val res = calidad.selectedItem.toString()
        val propio = nombre.text.toString().trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)
        cancelado = false
        descargar.isEnabled = false
        cancelar.isEnabled = true
        abrir.isEnabled = false
        estado.clearAnimation()
        estado.text = "Descargando..."
        barra.progress = 0
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        thread {
            val temporal = File(cacheDir, "job").apply { deleteRecursively(); mkdirs() }
            try {
                val pedido = YoutubeDLRequest(enlace)
                pedido.addOption("--no-playlist")
                pedido.addOption("-o", "${temporal.path}/%(title).60s [%(id)s] %(autonumber)s.%(ext)s")
                if (soloAudio) {
                    pedido.addOption("-x")
                    pedido.addOption("--audio-format", partes[0].lowercase())
                    if (partes.size > 1) pedido.addOption("--audio-quality", partes[1] + "K")
                } else {
                    val limite = if (res == "Mejor") "res" else "res:$res"
                    pedido.addOption("-f", "bv*+ba/b")
                    pedido.addOption("-S", "$limite,vcodec:h264,acodec:aac")
                    pedido.addOption("--merge-output-format", "mp4")
                }
                val cuenta = when {
                    host.endsWith("instagram.com") -> "instagram"
                    host == "x.com" || host.endsWith(".x.com") || host.endsWith("twitter.com") -> "x"
                    else -> null
                }
                val cookies = cuenta?.let { File(filesDir, "$it.txt") }
                if (cookies?.exists() == true) pedido.addOption("--cookies", cookies.path)
                YoutubeDL.getInstance().execute(pedido, "job") { p, _, _ ->
                    runOnUiThread { barra.progress = p.toInt().coerceIn(0, 100) }
                }

                val carpeta = File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "Mali").apply { mkdirs() }
                val archivos = temporal.listFiles().orEmpty()
                check(archivos.isNotEmpty()) { "no se obtuvo ningún archivo" }
                var final = archivos[0]
                for (a in archivos) {
                    val base = propio.ifEmpty { a.nameWithoutExtension.substringBeforeLast(" ") }
                    var destino = File(carpeta, "$base.${a.extension}")
                    var n = 2
                    while (destino.exists()) destino = File(carpeta, "$base (${n++}).${a.extension}")
                    a.copyTo(destino)
                    final = destino
                }
                tipoMime = if (soloAudio) "audio/*" else "video/*"
                MediaScannerConnection.scanFile(this, arrayOf(final.path), null) { _, uri ->
                    runOnUiThread { terminado(final.name, uri) }
                }
            } catch (e: Exception) {
                runOnUiThread { estado.text = if (cancelado) "Descarga cancelada." else "Error: ${e.message}" }
            } finally {
                temporal.deleteRecursively()
                runOnUiThread {
                    descargar.isEnabled = true
                    cancelar.isEnabled = false
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }

    // Aviso de término: el mensaje parpadea y el teléfono vibra
    private fun terminado(archivo: String, uri: Uri?) {
        ultimo = uri
        abrir.isEnabled = uri != null
        barra.progress = 100
        estado.text = "✔ ¡DESCARGA TERMINADA!\n$archivo"
        estado.startAnimation(AlphaAnimation(1f, 0.1f).apply {
            duration = 400; repeatMode = Animation.REVERSE; repeatCount = 9
        })
        @Suppress("DEPRECATION")
        (getSystemService(VIBRATOR_SERVICE) as Vibrator).vibrate(600)
    }
}
