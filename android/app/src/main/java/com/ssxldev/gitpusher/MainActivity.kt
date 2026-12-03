package com.ssxldev.gitpusher

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.provider.DocumentsContract
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.webkit.WebViewAssetLoader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import org.json.JSONObject

class MainActivity : ComponentActivity() {

    private lateinit var web: WebView
    private var chooser: ValueCallback<Array<Uri>>? = null

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        chooser?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
        chooser = null
    }

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scanFolder(uri) else web.evaluateJavascript("window.__gpFolder(null)", null)
    }

    private fun scanFolder(tree: Uri) {
        thread {
            val files = org.json.JSONArray()
            var count = 0
            var name = ""
            try {
                val rootId = DocumentsContract.getTreeDocumentId(tree)
                name = rootId.substringAfterLast(':').substringAfterLast('/')
                fun walk(docId: String, prefix: String) {
                    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
                    val cols = arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE,
                    )
                    contentResolver.query(children, cols, null, null, null)?.use { c ->
                        while (c.moveToNext() && count < 5000) {
                            val id = c.getString(0)
                            val n = c.getString(1)
                            val mime = c.getString(2)
                            val size = c.getLong(3)
                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                if (n != ".git" && n != "node_modules") walk(id, prefix + n + "/")
                            } else {
                                val u = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString()
                                files.put(JSONObject().put("p", prefix + n).put("u", u).put("s", size))
                                count++
                            }
                        }
                    }
                }
                walk(rootId, "")
            } catch (e: Exception) {
                // an unreadable folder just yields fewer files
            }
            val payload = JSONObject().put("name", name).put("files", files).toString()
            runOnUiThread {
                web.evaluateJavascript("window.__gpFolder(" + JSONObject.quote(payload) + ")", null)
            }
        }
    }

    inner class Bridge {
        @JavascriptInterface
        fun pickFolder() {
            runOnUiThread { folderPicker.launch(null) }
        }

        @JavascriptInterface
        fun read(uri: String): String {
            return try {
                val u = Uri.parse(uri)
                require(u.scheme == "content")
                val bytes = contentResolver.openInputStream(u)?.use { it.readBytes() } ?: ByteArray(0)
                if (bytes.size > 40 * 1024 * 1024) "E:" + uri.substringAfterLast('/') else android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            } catch (e: Exception) {
                "E:" + (e.message ?: "read")
            }
        }

        @JavascriptInterface
        fun theme(bg: String, light: Boolean) {
            runOnUiThread {
                try {
                    val c = Color.parseColor(bg)
                    window.statusBarColor = c
                    window.navigationBarColor = c
                    window.decorView.setBackgroundColor(c)
                    web.setBackgroundColor(c)
                    val ic = WindowCompat.getInsetsController(window, window.decorView)
                    ic.isAppearanceLightStatusBars = light
                    ic.isAppearanceLightNavigationBars = light
                } catch (e: Exception) {
                    // ignore an invalid colour
                }
            }
        }

        @JavascriptInterface
        fun post(id: String, url: String, body: String) {
            thread {
                var code = 0
                var text = ""
                try {
                    val u = URL(url)
                    require(u.protocol == "https" && u.host == "github.com")
                    val c = u.openConnection() as HttpURLConnection
                    c.requestMethod = "POST"
                    c.connectTimeout = 15000
                    c.readTimeout = 20000
                    c.setRequestProperty("Accept", "application/json")
                    c.setRequestProperty("Content-Type", "application/json")
                    c.doOutput = true
                    c.outputStream.use { it.write(body.toByteArray()) }
                    code = c.responseCode
                    val stream = if (code >= 400) c.errorStream else c.inputStream
                    text = stream?.bufferedReader()?.use { it.readText() } ?: ""
                } catch (e: Exception) {
                    code = 0
                    text = e.message ?: "error"
                }
                val payload = JSONObject().put("status", code).put("text", text).toString()
                runOnUiThread {
                    web.evaluateJavascript("window.__gpNative(" + JSONObject.quote(id) + "," + JSONObject.quote(payload) + ")", null)
                }
            }
        }

        @JavascriptInterface
        fun copy(text: String) {
            runOnUiThread {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("code", text))
            }
        }
    }

    private val home = "https://appassets.androidplatform.net/assets/index.html"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web = WebView(this)
        setContentView(web)

        web.addJavascriptInterface(Bridge(), "GPNative")

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.url.host == "appassets.androidplatform.net") {
                    return false
                }

                openExternal(request.url)
                return true
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                val popup = WebView(this@MainActivity)

                popup.webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        openExternal(Uri.parse(url))
                        view.stopLoading()
                        view.destroy()
                    }
                }

                (resultMsg.obj as WebView.WebViewTransport).webView = popup
                resultMsg.sendToTarget()
                return true
            }

            override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                chooser?.onReceiveValue(null)
                chooser = callback

                return try {
                    picker.launch(params.createIntent())
                    true
                } catch (e: ActivityNotFoundException) {
                    chooser = null
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) {
                    web.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState)
        } else {
            web.loadUrl(home)
        }
    }

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            return
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
