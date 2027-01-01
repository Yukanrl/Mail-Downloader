package cl.mail.downloader

import android.app.Activity
import android.os.*
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.io.File

class LoginActivity : Activity() {
    private val reloj = Handler(Looper.getMainLooper())
    private lateinit var web: WebView

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val sitio = intent.getStringExtra("sitio") ?: return finish()
        val x = sitio == "x"
        val tiktok = sitio == "tiktok"
        val base = if (x) "https://x.com" else if (tiktok) "https://www.tiktok.com" else "https://www.instagram.com"
        val clave = if (x) "auth_token" else "sessionid"
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = object : WebViewClient() {
            // Si la página no carga, se muestra un aviso corto en vez del error técnico
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) fallo()
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, respuesta: WebResourceResponse) {
                if (request.isForMainFrame) fallo()
            }

            // Ignora enlaces que intentan abrir otra app
            override fun shouldOverrideUrlLoading(view: WebView, url: String) = !url.startsWith("http")
        }
        setContentView(web)
        web.loadUrl(base + if (x) "/i/flow/login" else if (tiktok) "/login" else "/accounts/login/")

        // Revisa cada segundo si ya entraste y guarda la sesión
        reloj.post(object : Runnable {
            override fun run() {
                val pares = CookieManager.getInstance().getCookie(base).orEmpty()
                    .split("; ").filter { "=" in it }
                if (pares.none { it.startsWith("$clave=") }) {
                    reloj.postDelayed(this, 1000)
                    return
                }
                val dominio = if (x) ".x.com" else if (tiktok) ".tiktok.com" else ".instagram.com"
                val vence = System.currentTimeMillis() / 1000 + 31536000
                File(filesDir, "$sitio.txt").writeText("# Netscape HTTP Cookie File\n" + pares.joinToString("") {
                    "$dominio\tTRUE\t/\tTRUE\t$vence\t${it.substringBefore("=")}\t${it.substringAfter("=")}\n"
                })
                Toast.makeText(this@LoginActivity, "Sesión iniciada", Toast.LENGTH_LONG).show()
                finish()
            }
        })
    }

    private fun fallo() {
        if (isFinishing) return
        Toast.makeText(this, "Falló el inicio de sesión, vuelve a intentarlo", Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onDestroy() {
        reloj.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
