package ai.friday.assistant.business

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream

class BusinessSitePreviewActivity : Activity() {
    private var preview: WebView? = null
    private var store: BusinessSiteArtifactStore? = null
    private var siteId: Long = -1L

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        siteId = intent.getLongExtra(EXTRA_SITE_ID, -1L)
        if (siteId <= 0L) {
            finishWithError("Invalid website preview request.")
            return
        }
        val artifactStore = BusinessSiteArtifactStore(this)
        store = artifactStore
        val site = BusinessLedgerDatabase(this).use { it.getSite(siteId) }
        if (site == null || !artifactStore.hasPreview(siteId)) {
            finishWithError("This website has no saved index.html preview yet.")
            return
        }
        title = site.title + " — local preview"
        val webView = WebView(this)
        preview = webView
        webView.settings.apply {
            javaScriptEnabled = false
            javaScriptCanOpenWindowsAutomatically = false
            domStorageEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = true
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val uri = request?.url ?: return blocked(404, "Not Found")
                if (uri.scheme != "https" || uri.host != LOCAL_HOST) {
                    return blocked(403, "External subresources are disabled in local previews")
                }
                val prefix = "/site/$siteId/"
                val path = uri.path?.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)
                    ?: return blocked(404, "Not Found")
                val mime = BusinessSiteArtifactPathPolicy.mimeTypeFor(path)
                if (mime.isBlank()) return blocked(415, "Unsupported media type")
                val charset = if (BusinessSiteArtifactPathPolicy.isTextMimeType(mime)) "utf-8" else null
                val verifiedStream = artifactStore.openVerifiedStream(siteId, path)
                    ?: return blocked(404, "Not Found")
                return WebResourceResponse(mime, charset, verifiedStream)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean = handleNavigation(request?.url)

            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean =
                handleNavigation(url?.let(Uri::parse))
        }
        setContentView(webView)
        webView.loadUrl("https://$LOCAL_HOST/site/$siteId/index.html")
    }

    private fun handleNavigation(uri: Uri?): Boolean {
        if (uri == null) return true
        if (uri.scheme == "https" && uri.host == LOCAL_HOST &&
            uri.path?.startsWith("/site/$siteId/") == true) {
            return false
        }
        if (uri.scheme !in setOf("https", "mailto", "tel")) {
            return true
        }
        AlertDialog.Builder(this)
            .setTitle("Open external link?")
            .setMessage(uri.toString())
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Open") { _, _ ->
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }
            .show()
        return true
    }

    private fun blocked(status: Int, reason: String) = WebResourceResponse(
        "text/plain",
        "utf-8",
        status,
        reason,
        emptyMap(),
        ByteArrayInputStream(ByteArray(0))
    )

    private fun finishWithError(message: String) {
        AlertDialog.Builder(this)
            .setTitle("Website preview unavailable")
            .setMessage(message)
            .setPositiveButton("Close") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    override fun onDestroy() {
        preview?.stopLoading()
        preview?.destroy()
        preview = null
        store?.close()
        store = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SITE_ID = "ai.friday.assistant.business.SITE_ID"
        private const val LOCAL_HOST = "friday.local"
    }
}
