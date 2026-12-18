package com.starcast.app

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var safeTopDp: Int = 0
    private var safeBottomDp: Int = 0

    private fun applySafeAreaToWeb() {
        webView.post {
            webView.evaluateJavascript(
                "document.documentElement.style.setProperty('--safe-top','${safeTopDp}px');" +
                "document.documentElement.style.setProperty('--safe-bottom','${safeBottomDp}px');",
                null
            )
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0B1021"))
        }
        setContentView(webView)

        // Track Android 15/16 edge-to-edge safe-area insets
        ViewCompat.setOnApplyWindowInsetsListener(webView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val density = resources.displayMetrics.density
            safeTopDp = (bars.top / density).toInt()
            safeBottomDp = (bars.bottom / density).toInt()
            applySafeAreaToWeb()
            insets
        }

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            builtInZoomControls = false
            displayZoomControls = false
        }

        webView.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val url = request.url
                // Only allow local bundled assets; block all external requests cleanly
                if (url.host == "appassets.androidplatform.net") {
                    return assetLoader.shouldInterceptRequest(url)
                }
                return WebResourceResponse(
                    "text/plain",
                    "utf-8",
                    404,
                    "Offline Only",
                    emptyMap(),
                    ByteArrayInputStream(ByteArray(0))
                )
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                applySafeAreaToWeb()
            }
        }

        webView.addJavascriptInterface(StarcastBridge(), "StarcastAndroid")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    finish()
                }
            }
        })

        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    inner class StarcastBridge {

        @JavascriptInterface
        fun saveFile(base64Data: String, fileName: String, mimeType: String): String {
            return try {
                val cleanBase64 = base64Data.substringAfter(",", base64Data)
                val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                val savedLocation = writeBytesToStorage(bytes, fileName, mimeType)
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "已儲存至：$savedLocation",
                        Toast.LENGTH_LONG
                    ).show()
                }
                "OK:$savedLocation"
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "儲存失敗：${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
                "ERR:${e.localizedMessage}"
            }
        }

        @JavascriptInterface
        fun shareFile(base64Data: String, fileName: String, mimeType: String): String {
            return try {
                val cleanBase64 = base64Data.substringAfter(",", base64Data)
                val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                val shareDir = File(cacheDir, "shared").apply { mkdirs() }
                val outFile = File(shareDir, fileName)
                FileOutputStream(outFile).use { it.write(bytes) }

                val contentUri = FileProvider.getUriForFile(
                    this@MainActivity,
                    "${packageName}.fileprovider",
                    outFile
                )

                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                runOnUiThread {
                    startActivity(Intent.createChooser(intent, "分享 Starcast 運程報告"))
                }
                "OK"
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(
                        this@MainActivity,
                        "分享失敗：${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
                "ERR:${e.localizedMessage}"
            }
        }
    }

    private fun writeBytesToStorage(bytes: ByteArray, fileName: String, mimeType: String): String {
        val isImage = mimeType.startsWith("image/")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isImage) {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Downloads.EXTERNAL_CONTENT_URI
            }
            val relativePath = if (isImage) {
                Environment.DIRECTORY_PICTURES + "/Starcast"
            } else {
                Environment.DIRECTORY_DOWNLOADS + "/Starcast"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = contentResolver
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("無法建立系統檔案記錄")

            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("無法寫入檔案資料")

            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return "$relativePath/$fileName"
        } else {
            val baseDir = getExternalFilesDir(
                if (isImage) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS
            ) ?: filesDir
            val outDir = File(baseDir, "Starcast").apply { mkdirs() }
            val outFile = File(outDir, fileName)
            FileOutputStream(outFile).use { it.write(bytes) }
            return outFile.absolutePath
        }
    }
}
