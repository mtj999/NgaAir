package com.ngaair.client.ui.login

import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.SessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * 最简登录：account.html 按普通网页开（不伪装官方 UA）。
 * 页内成功调 loginSuccess → 接住 uid/token → Toast → 返回。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    onCancel: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val repo = NgaAirApp.instance.sessionRepository

    var progress by remember { mutableIntStateOf(0) }
    var finishing by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun navigateBack() {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onCancel()
        }
    }

    fun tryCaptureFromLoginSuccess(rawJson: String) {
        if (finishing) return
        val uid: String
        val token: String
        val nameHint: String
        try {
            val obj = JSONObject(rawJson)
            uid = obj.optString("uid").trim()
            token = obj.optString("token").trim()
            nameHint = obj.optString("username").trim()
                .ifBlank { obj.optString("userName").trim() }
        } catch (_: Exception) {
            return
        }
        if (uid.isBlank() || token.isBlank()) return
        finishing = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                repo.saveFromUidToken(uid, token, nameHint)
            }
            if (!ok) {
                finishing = false
                return@launch
            }
            Toast.makeText(context, "登录成功", Toast.LENGTH_SHORT).show()
            onLoggedIn()
        }
    }

    BackHandler { navigateBack() }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text("登录 NGA") },
                navigationIcon = {
                    IconButton(onClick = { navigateBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LoginWebView(
                modifier = Modifier.fillMaxSize(),
                onCreated = { webViewRef = it },
                onProgress = { progress = it },
                onLoginSuccessJson = { tryCaptureFromLoginSuccess(it) },
                onUnsupportedScheme = {
                    Toast.makeText(
                        context,
                        "请用短信或账号密码登录",
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                onJsMessage = { msg ->
                    val text = msg.trim()
                    if (text.isNotEmpty()) {
                        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    }
                },
            )
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface,
                )
            }
        }
    }
}

/** 网页形态下接住 loginSuccess（页内会调 parent.__API / __appDoAction）。 */
private class NgaLoginBridge(
    private val mainHandler: Handler,
    private val onLoginSuccessJson: (String) -> Unit,
) {
    @JavascriptInterface
    fun onLoginSuccess(json: String?) {
        val raw = json.orEmpty().trim()
        if (raw.isEmpty()) return
        mainHandler.post { onLoginSuccessJson(raw) }
    }
}

private const val INJECT_LOGIN_HOOK = """
(function(){
  try {
    if (window.__ngaLoginHooked) return;
    window.__ngaLoginHooked = true;
    function emit(a){
      try {
        var s = (typeof a === 'string') ? a : JSON.stringify(a || {});
        if (window.NgaLoginBridge) window.NgaLoginBridge.onLoginSuccess(s);
      } catch (e) {}
    }
    window.__API = window.__API || {};
    var prevGet = window.__API.get;
    window.__API.get = function(n, a){
      if (n === 'loginSuccess') { emit(a); return ''; }
      return prevGet ? prevGet(n, a) : '';
    };
    var prevApp = window.__appDoAction;
    window.__appDoAction = function(n, a){
      if (n === 'loginSuccess') emit(a);
      return prevApp ? prevApp(n, a) : (window.__getDataFromApp ? window.__getDataFromApp(n, a) : '');
    };
    if (typeof __client === 'number') {
      __client |= 512;
      if (typeof _loginUI === 'function') {
        try { _loginUI(); } catch (e2) {}
      }
    }
  } catch (e) {}
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LoginWebView(
    modifier: Modifier,
    onCreated: (WebView) -> Unit,
    onProgress: (Int) -> Unit,
    onLoginSuccessJson: (String) -> Unit,
    onUnsupportedScheme: () -> Unit,
    onJsMessage: (String) -> Unit,
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SessionRepository.clearWebViewCookies()
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)

            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(AndroidColor.TRANSPARENT)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                // 不设官方 UA：按普通网页登录，验证码在页内

                addJavascriptInterface(
                    NgaLoginBridge(mainHandler, onLoginSuccessJson),
                    "NgaLoginBridge",
                )

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgress(newProgress)
                    }

                    override fun onJsAlert(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        result: JsResult?,
                    ): Boolean {
                        onJsMessage(message.orEmpty())
                        result?.confirm()
                        return true
                    }

                    override fun onJsConfirm(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        result: JsResult?,
                    ): Boolean {
                        onJsMessage(message.orEmpty())
                        result?.confirm()
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val uri = request?.url ?: return false
                        val scheme = uri.scheme?.lowercase().orEmpty()
                        // http(s) 留在 WebView；QQ 等自定义协议拦下，避免整页报错
                        if (scheme == "http" || scheme == "https" || scheme.isEmpty()) {
                            return false
                        }
                        onUnsupportedScheme()
                        return true
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        view?.evaluateJavascript(INJECT_LOGIN_HOOK, null)
                    }
                }

                onCreated(this)
                loadUrl(NgaUrls.LOGIN)
            }
        },
    )
}
