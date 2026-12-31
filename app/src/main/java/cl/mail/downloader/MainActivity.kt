package cl.mail.downloader

import android.app.Activity
import android.app.DownloadManager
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
    private lateinit var audio: CheckBox
    private lateinit var calidad: Spinner
    private lateinit var barra: ProgressBar
    private lateinit var estado: TextView
    private lateinit var descargar: Button
    private lateinit var cancelar: Button
    private lateinit var abrir: Button
    private var ultimo: Uri? = null
    private var tipoMime = "video/*"
    @Volatile private var cancelado = false
    private val cookies by lazy { File(filesDir, "cookies.txt") }
    private val sitios = listOf("youtube.com", "youtu.be", "twitter.com", "x.com", "instagram.com")
    private val calidades = listOf("Mejor", "1080", "720", "480", "360")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
        }
        fun boton(texto: String, accion: () -> Unit) = Button(this).apply {
            text = texto
            setOnClickListener { accion() }
            caja.addView(this)
        }
        caja.addView(TextView(this).apply { text = "⬇ Mail downloader"; textSize = 26f })
        url = EditText(this).apply { hint = "Enlace de YouTube, Twitter/X o Instagram" }
        nombre = EditText(this).apply { hint = "Nombre (opcional)" }
        audio = CheckBox(this).apply { text = "Solo audio (MP3)" }
        calidad = Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, calidades)
        }
        listOf(url, nombre, audio, calidad).forEach { caja.addView(it) }
        boton("Cargar cookies.txt (opcional)") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("text/*"), 1)
        }
        boton("Borrar cookies") { cookies.delete(); aviso("Cookies borradas") }
        descargar = boton("Descargar") { iniciar() }
        cancelar = boton("Cancelar") { cancelado = true; YoutubeDL.getInstance().destroyProcessById("job") }
        barra = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        estado = TextView(this).apply { text = "Preparando y buscando actualizaciones..."; textSize = 16f }
        caja.addView(barra)
        caja.addView(estado)
        abrir = boton("Abrir archivo") {
            ultimo?.let { lanzar(Intent(Intent.ACTION_VIEW).setDataAndType(it, tipoMime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
        }
        boton("Abrir carpeta de descargas") { lanzar(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
        setContentView(ScrollView(this).apply { addView(caja) })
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

    // Permite usar "Compartir > Mail downloader" desde otras apps
    private fun recibir(i: Intent) {
        i.getStringExtra(Intent.EXTRA_TEXT)?.let { texto ->
            url.setText(Regex("https?://\\S+").find(texto)?.value ?: texto)
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); recibir(intent) }

    override fun onActivityResult(codigo: Int, resultado: Int, data: Intent?) {
        val origen = data?.data ?: return
        if (codigo == 1 && resultado == RESULT_OK) {
            contentResolver.openInputStream(origen)?.use { e -> cookies.outputStream().use { e.copyTo(it) } }
            aviso("Cookies cargadas")
        }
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
        val soloAudio = audio.isChecked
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
                    pedido.addOption("--audio-format", "mp3")
                } else {
                    val limite = if (res == "Mejor") "res" else "res:$res"
                    pedido.addOption("-f", "bv*+ba/b")
                    pedido.addOption("-S", "$limite,vcodec:h264,acodec:aac")
                    pedido.addOption("--merge-output-format", "mp4")
                }
                if (cookies.exists()) pedido.addOption("--cookies", cookies.path)
                YoutubeDL.getInstance().execute(pedido, "job") { p, _, _ ->
                    runOnUiThread { barra.progress = p.toInt().coerceIn(0, 100) }
                }

                val carpeta = File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "MailDownloader").apply { mkdirs() }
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
