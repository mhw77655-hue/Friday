package ai.friday.assistant.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout

/**
 * Hosts OmniRoute's provider dashboard inside Friday, including the popup windows used by OAuth.
 * The popup remains a real child WebView so window.open/window.close and provider callback flows work.
 */
internal class OmniRouteEmbeddedBrowser(
    context: Context,
    baseUrl: String,
    cookies: List<String>
) : FrameLayout(context) {
    private val origin = baseUrl.trim().trimEnd('/')
    private val cookieManager = CookieManager.getInstance()
    private val primary = WebView(context)
    private var disposed = false

    private val popupChromeClient = object : WebChromeClient() {
        override fun onCreateWindow(
            view: WebView,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message
        ): Boolean {
            if (disposed) return false
            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
            val popup = WebView(view.context)
            configure(popup)
            popup.webChromeClient = this
            addView(
                popup,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            transport.webView = popup
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView) {
            if (!disposed && window !== primary) {
                removeView(window)
                window.stopLoading()
                window.destroy()
            }
        }
    }

    init {
        cookieManager.setAcceptCookie(true)
        addView(
            primary,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        configure(primary)
        primary.webChromeClient = popupChromeClient
        installCookie(0, cookies.toList())
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(webView: WebView) {
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.javaScriptCanOpenWindowsAutomatically = true
        webView.settings.setSupportMultipleWindows(true)
        webView.settings.allowFileAccess = false
        webView.settings.allowContentAccess = false
        webView.settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        webView.webViewClient = secureWebViewClient()
    }

    private fun secureWebViewClient() = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url
            val localRuntime = url.scheme == "http" &&
                url.host in setOf("127.0.0.1", "localhost") &&
                url.port == 20128
            return url.scheme != "https" && !localRuntime
        }
    }

    private fun installCookie(index: Int, cookies: List<String>) {
        if (disposed) return
        if (index >= cookies.size) {
            primary.loadUrl("$origin/dashboard/providers")
            return
        }
        cookieManager.setCookie(origin, cookies[index]) {
            if (!disposed) installCookie(index + 1, cookies)
        }
    }

    /** Release all WebViews when Friday closes the embedded provider setup. Safe to call repeatedly. */
    fun dispose() {
        if (disposed) return
        disposed = true
        for (index in childCount - 1 downTo 0) {
            val child = getChildAt(index) as? WebView ?: continue
            removeViewAt(index)
            child.stopLoading()
            child.destroy()
        }
    }
}
