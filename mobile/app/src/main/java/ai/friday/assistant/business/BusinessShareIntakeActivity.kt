package ai.friday.assistant.business

import ai.friday.assistant.MainActivity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Explicit Android Sharesheet destination. The user chooses "Friday Business
 * Inbox" deliberately; this activity copies only the supplied content URI and
 * never listens to WhatsApp or other apps in the background.
 */
class BusinessShareIntakeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    BusinessShareIntakeRepository(this@BusinessShareIntakeActivity)
                        .importSharedIntent(intent)
                }
            }
            result.fold(
                onSuccess = { imported ->
                    Toast.makeText(
                        this@BusinessShareIntakeActivity,
                        "Saved ${imported.imageCount} image(s) and ${imported.textCount} text item(s) to Friday Business Inbox.",
                        Toast.LENGTH_LONG
                    ).show()
                },
                onFailure = { error ->
                    Toast.makeText(
                        this@BusinessShareIntakeActivity,
                        "Business share not saved: ${error.message ?: "unsupported content"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
            startActivity(
                Intent(this@BusinessShareIntakeActivity, MainActivity::class.java)
                    .putExtra(BusinessFollowUpWorker.EXTRA_OPEN_BUSINESS, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
            finish()
        }
    }
}
