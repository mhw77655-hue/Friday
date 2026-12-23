package ai.friday.assistant.business

import ai.friday.assistant.MainActivity
import ai.friday.assistant.github.reporting.GitHubCredentialStore
import ai.friday.assistant.github.reporting.GitHubDevelopmentRepositoryClient
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.util.Linkify
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Explicit share target: text/HTML to a site branch, images to the business inbox. */
class BusinessShareIntakeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isSiteTextShare(intent)) {
            val shared = runCatching { readSharedSiteContent(intent) }
            shared.exceptionOrNull()?.let { error ->
                Toast.makeText(this, "Cannot read shared website content: ${error.message ?: error.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            }
            showSiteBranchDialog(shared.getOrNull())
        } else importBusinessInboxShare()
    }

    private fun isSiteTextShare(source: Intent): Boolean {
        if (source.action != Intent.ACTION_SEND) return false
        val mime = source.type?.substringBefore(';')?.lowercase()
        val uriMime = source.data?.let { contentResolver.getType(it)?.substringBefore(';')?.lowercase() }
        return mime in setOf(MIME_TEXT, MIME_HTML) || uriMime in setOf(MIME_TEXT, MIME_HTML)
    }

    private fun readSharedSiteContent(source: Intent): String? {
        val uri = source.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
            ?: source.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            ?: source.data
        if (uri != null) {
            val mime = contentResolver.getType(uri)?.substringBefore(';')?.lowercase()
                ?: source.type?.substringBefore(';')?.lowercase()
            require(mime == MIME_TEXT || mime == MIME_HTML) { "Only text/plain and text/html files are supported." }
            return contentResolver.openInputStream(uri)?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= MAX_SITE_BYTES) { "Website content exceeds the 500 KiB limit." }
                    output.write(buffer, 0, count)
                }
                output.toByteArray().toString(Charsets.UTF_8)
            } ?: throw IOException("Shared website file could not be opened.")
        }
        val html = source.getCharSequenceExtra(Intent.EXTRA_HTML_TEXT)?.toString()
        val text = source.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val value = if (source.type?.substringBefore(';')?.lowercase() == MIME_HTML) html ?: text else text ?: html
        require(!value.isNullOrEmpty()) { "The share did not contain text or an HTML file." }
        require(value.toByteArray(Charsets.UTF_8).size <= MAX_SITE_BYTES) { "Website content exceeds the 500 KiB limit." }
        return value
    }

    private fun showSiteBranchDialog(initialContent: String?) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }
        val siteName = EditText(this).apply {
            hint = "site-name"
            singleLine = true
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        val contentStatus = TextView(this).apply {
            text = initialContent?.let { "Shared content ready (${it.toByteArray(Charsets.UTF_8).size} bytes)." }
                ?: "No shared text found. Paste website HTML from the clipboard."
        }
        var pendingContent = initialContent
        val paste = Button(this).apply {
            text = "Paste from clipboard"
            setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip: ClipData? = clipboard.primaryClip
                val item = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
                val pasted = item?.htmlText ?: item?.text?.toString()
                when {
                    pasted.isNullOrEmpty() -> Toast.makeText(this@BusinessShareIntakeActivity, "Clipboard has no text.", Toast.LENGTH_SHORT).show()
                    pasted.toByteArray(Charsets.UTF_8).size > MAX_SITE_BYTES ->
                        Toast.makeText(this@BusinessShareIntakeActivity, "Clipboard content exceeds 500 KiB.", Toast.LENGTH_LONG).show()
                    else -> {
                        pendingContent = pasted
                        contentStatus.text = "Clipboard content ready (${pasted.toByteArray(Charsets.UTF_8).size} bytes)."
                    }
                }
            }
        }
        layout.addView(TextView(this).apply { text = "Site name (lowercase letters, digits, hyphens)" })
        layout.addView(siteName, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        layout.addView(paste)
        layout.addView(contentStatus)
        val dialog = AlertDialog.Builder(this)
            .setTitle("Send to site branch")
            .setView(layout)
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .setPositiveButton("Send to site branch", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = siteName.text.toString()
                val content = pendingContent
                if (!SITE_NAME.matches(name)) {
                    siteName.error = "Use lowercase letters, digits and hyphens only."
                    return@setOnClickListener
                }
                if (content.isNullOrEmpty()) {
                    Toast.makeText(this, "Share or paste website content first.", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                lifecycleScope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            val token = GitHubCredentialStore(this@BusinessShareIntakeActivity).read()
                                ?: throw IllegalStateException("GitHub development credential is not configured in Friday.")
                            GitHubDevelopmentRepositoryClient(token).publishSiteContent(name, content)
                        }
                    }
                    result.fold(
                        onSuccess = { committed ->
                            val link = TextView(this@BusinessShareIntakeActivity).apply {
                                text = "Committed ${committed.bytes} bytes to ${committed.branch}\n${committed.commitUrl}"
                                autoLinkMask = Linkify.WEB_URLS
                                setTextIsSelectable(true)
                                setPadding(dp(24), dp(16), dp(24), dp(16))
                            }
                            dialog.dismiss()
                            AlertDialog.Builder(this@BusinessShareIntakeActivity)
                                .setTitle("Site branch updated")
                                .setView(link)
                                .setPositiveButton("Done") { _, _ -> finish() }
                                .show()
                        },
                        onFailure = { error ->
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                            Toast.makeText(this@BusinessShareIntakeActivity,
                                "GitHub write failed: ${error.message ?: error.javaClass.simpleName}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
        }
        dialog.show()
    }

    private fun importBusinessInboxShare() {
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    BusinessShareIntakeRepository(this@BusinessShareIntakeActivity).importSharedIntent(intent)
                }
            }
            result.fold(
                onSuccess = { imported ->
                    Toast.makeText(this@BusinessShareIntakeActivity,
                        "Saved ${imported.imageCount} image(s) and ${imported.textCount} text item(s) to Friday Business Inbox.",
                        Toast.LENGTH_LONG).show()
                },
                onFailure = { error ->
                    Toast.makeText(this@BusinessShareIntakeActivity,
                        "Business share not saved: ${error.message ?: "unsupported content"}", Toast.LENGTH_LONG).show()
                }
            )
            startActivity(Intent(this@BusinessShareIntakeActivity, MainActivity::class.java)
                .putExtra(BusinessFollowUpWorker.EXTRA_OPEN_BUSINESS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val MIME_TEXT = "text/plain"
        private const val MIME_HTML = "text/html"
        private const val MAX_SITE_BYTES = 500 * 1024
        private val SITE_NAME = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
    }
}
