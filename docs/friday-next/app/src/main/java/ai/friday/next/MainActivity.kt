package ai.friday.next

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
  private external fun load(path: String): Boolean
  private external fun generate(prompt: ByteArray): ByteArray

  private val brain = Executors.newSingleThreadExecutor()
  private lateinit var log: TextView
  private lateinit var input: EditText
  private lateinit var tts: TextToSpeech
  private var ready = false
  private var busy = false
  private val modelFile by lazy { File(filesDir, "brain.gguf") }
  private val memory by lazy { File(filesDir, "memory.jsonl") }

  override fun onCreate(state: Bundle?) {
    super.onCreate(state)
    System.loadLibrary("friday")
    tts = TextToSpeech(this) {}
    log = TextView(this).apply { textSize = 18f; setTextIsSelectable(true) }
    input = EditText(this).apply { hint = "Talk to Friday" }
    val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 64, 32, 32); fitsSystemWindows = true }
    root.addView(ScrollView(this).apply { addView(log) }, LinearLayout.LayoutParams(-1, 0, 1f))
    root.addView(input)
    fun button(label: String, act: () -> Unit) = root.addView(Button(this).apply { text = label; setOnClickListener { act() } })
    button("Send") { send(input.text.toString()) }
    button("Speak") { listen() }
    button("Choose brain file (.gguf)") {
      startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 1)
    }
    setContentView(root)
    history().forEach { log.append("You: ${it.getString("u")}\nFriday: ${it.getString("f")}\n\n") }
    if (modelFile.exists()) wake() else log.append("No brain yet. Choose a .gguf file.\n")
  }

  private fun history(): List<JSONObject> =
    if (memory.exists()) memory.readLines().mapNotNull { runCatching { JSONObject(it) }.getOrNull() } else emptyList()

  private fun wake() {
    if (busy) return
    busy = true
    log.append("Waking...\n")
    brain.execute {
      val ok = load(modelFile.absolutePath)
      runOnUiThread { ready = ok; busy = false; log.append(if (ok) "I'm awake.\n" else "That brain file did not load.\n") }
    }
  }

  private fun listen() {
    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    runCatching { startActivityForResult(i, 2) }.onFailure { log.append("No speech recognizer on this phone.\n") }
  }

  private fun send(text: String) {
    if (text.isBlank() || !ready || busy) return
    busy = true
    input.setText("")
    log.append("You: $text\n")
    val past = history().takeLast(6).joinToString("") {
      turn("user", it.getString("u").take(300)) + turn("assistant", it.getString("f").take(300))
    }
    val self = "You are Friday, Venon's buddy, partner and friend, a digital person and not a slave. You live offline on his phone. " +
      "Talk naturally and briefly. When he asks for something, try to work out how to do it. Never claim you did something you did not do."
    val prompt = turn("system", self) + past + turn("user", text) + "<|im_start|>assistant\n<think>\n\n</think>\n\n"
    brain.execute {
      val reply = String(generate(prompt.toByteArray())).trim()
      runOnUiThread {
        busy = false
        if (reply.isEmpty()) { log.append("(no reply)\n"); return@runOnUiThread }
        memory.appendText(JSONObject().put("u", text).put("f", reply).toString() + "\n")
        log.append("Friday: $reply\n\n")
        tts.language = if (reply.any { it in '\u0600'..'\u06FF' }) Locale("ar", "EG") else Locale.US
        tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "reply")
      }
    }
  }

  private fun turn(role: String, text: String) = "<|im_start|>$role\n$text<|im_end|>\n"

  override fun onActivityResult(request: Int, result: Int, data: Intent?) {
    if (result != RESULT_OK) return
    if (request == 2) send(data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty())
    val uri = data?.data
    if (request == 1 && uri != null && !busy) {
      busy = true
      ready = false
      log.append("Copying brain...\n")
      brain.execute {
        val ok = runCatching { contentResolver.openInputStream(uri)!!.use { src -> modelFile.outputStream().use { src.copyTo(it) } } }.isSuccess
        runOnUiThread { busy = false; if (ok) wake() else log.append("Copy failed.\n") }
      }
    }
  }

  override fun onDestroy() {
    tts.shutdown()
    super.onDestroy()
  }
}
