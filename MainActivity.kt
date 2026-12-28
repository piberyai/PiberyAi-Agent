package com.piberyai.agent

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val http = OkHttpClient.Builder()
        .callTimeout(90, TimeUnit.SECONDS).build()
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var provider: Spinner
    private lateinit var apiKey: EditText
    private lateinit var model: EditText
    private lateinit var prompt: EditText
    private lateinit var output: TextView
    private lateinit var status: TextView
    private lateinit var speakButton: Button
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var busy = false

    private val providers = listOf("Claude", "OpenAI", "Gemini")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildUi()
        requestMicPermissionIfNeeded()
    }

    private fun buildUi() {
        val bg = 0xFF0B1020.toInt()
        val panel = 0xFF151D32.toInt()
        val cyan = 0xFF38BDF8.toInt()
        val white = 0xFFF1F5F9.toInt()

        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 28)
        }
        scroll.addView(root)
        setContentView(scroll)

        fun label(text: String, size: Float = 14f): TextView =
            TextView(this).apply {
                this.text = text
                textSize = size
                setTextColor(white)
                setPadding(0, 12, 0, 7)
            }

        fun field(hintText: String, single: Boolean = true): EditText =
            EditText(this).apply {
                hint = hintText
                setHintTextColor(0xFF94A3B8.toInt())
                setTextColor(white)
                textSize = 15f
                setPadding(14, 10, 14, 10)
                setBackgroundColor(panel)
                if (single) setSingleLine(true)
            }

        root.addView(label("PiberyAi Agent", 28f))
        root.addView(label("Your bilingual voice-powered AI workspace", 14f))
        status = label("Ready • API key is used only for this session")
        status.setTextColor(cyan)
        root.addView(status)

        root.addView(label("AI Provider"))
        provider = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, providers)
        }
        root.addView(provider)

        root.addView(label("API Key (not saved)"))
        apiKey = field("Paste your provider API key")
        apiKey.inputType = 129
        root.addView(apiKey)

        root.addView(label("Model ID"))
        model = field("Enter model ID")
        root.addView(model)
        provider.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                model.setText(when (providers[position]) {
                    "Claude" -> "claude-sonnet-4-5"
                    "OpenAI" -> "gpt-4.1-mini"
                    else -> "gemini-2.5-flash"
                })
            }
        }

        root.addView(label("Your command"))
        prompt = field("বাংলায় বা English-এ লিখুন / speak করুন", false).apply {
            minLines = 3
            gravity = Gravity.TOP
        }
        root.addView(prompt, LinearLayout.LayoutParams(-1, 120))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val mic = Button(this).apply { text = "🎙 Speak"; setOnClickListener { startListening() } }
        speakButton = Button(this).apply { text = "Ask AI"; setOnClickListener { sendPrompt() } }
        row.addView(mic, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(speakButton, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(row)

        root.addView(label("Agent response", 18f))
        output = TextView(this).apply {
            text = "Your AI response will appear here."
            textSize = 16f
            setTextColor(white)
            setPadding(16, 16, 16, 16)
            setBackgroundColor(panel)
        }
        root.addView(output)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(Button(this).apply {
            text = "🔊 Read aloud"
            setOnClickListener { if (output.text.isNotBlank()) speak(output.text.toString()) }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(Button(this).apply {
            text = "Clear"
            setOnClickListener { prompt.setText(""); output.text = "" }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)

        root.addView(label("Quick phone actions (Android confirmation required)"))
        root.addView(Button(this).apply {
            text = "Open YouTube"
            setOnClickListener { openPackage("com.google.android.youtube") }
        })
        root.addView(Button(this).apply {
            text = "Create alarm"
            setOnClickListener {
                val i = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
                    .putExtra(android.provider.AlarmClock.EXTRA_HOUR, 7)
                    .putExtra(android.provider.AlarmClock.EXTRA_MINUTES, 0)
                    .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, "PiberyAi reminder")
                runCatching { startActivity(i) }.onFailure { showStatus("No alarm app found") }
            }
        })
        root.addView(label("Privacy: do not paste passwords or private data. For production, route provider calls through your own secure backend."))
    }

    private fun openPackage(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) startActivity(launch) else showStatus("App not installed")
    }

    private fun requestMicPermissionIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 41)
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showStatus("Speech recognition is unavailable on this device")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestMicPermissionIfNeeded()
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
            recognizer.setRecognitionListener(object : android.speech.RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { showStatus("Listening…") }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { showStatus("Processing voice…") }
                override fun onError(error: Int) { showStatus("Voice error: $error") }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!text.isNullOrBlank()) prompt.setText(text)
                    showStatus("Voice captured")
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in Bangla or English")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            recognizer.startListening(intent)
        }
    }

    private fun sendPrompt() {
        val text = prompt.text.toString().trim()
        val key = apiKey.text.toString().trim()
        val modelId = model.text.toString().trim()
        if (text.isEmpty()) { showStatus("Please enter or speak a task"); return }
        if (key.isEmpty()) { showStatus("Please enter your API key"); return }
        if (busy) return
        busy = true
        speakButton.isEnabled = false
        output.text = "Thinking…"
        val selected = provider.selectedItem.toString()
        executor.execute {
            try {
                val answer = when (selected) {
                    "Claude" -> askClaude(key, modelId, text)
                    "OpenAI" -> askOpenAI(key, modelId, text)
                    else -> askGemini(key, modelId, text)
                }
                runOnUiThread {
                    output.text = answer
                    showStatus("$selected replied")
                    speak(answer)
                    busy = false
                    speakButton.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    output.text = "Request failed: ${e.message ?: "Unknown error"}"
                    showStatus("Check API key, model ID and internet")
                    busy = false
                    speakButton.isEnabled = true
                }
            }
        }
    }

    private fun post(url: String, key: String, body: JSONObject, headers: Map<String, String> = emptyMap()): JSONObject {
        val req = Request.Builder().url(url)
            .header("Content-Type", "application/json")
            .apply { if (key.isNotEmpty()) header("Authorization", "Bearer $key") }
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        http.newCall(req).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}: ${raw.take(700)}")
            return JSONObject(raw)
        }
    }

    private fun askClaude(key: String, modelId: String, text: String): String {
        val body = JSONObject()
            .put("model", modelId)
            .put("max_tokens", 1200)
            .put("system", "You are PiberyAi Agent, a careful bilingual Bangla-English assistant. Make a plan for tasks. Never claim to perform phone actions unless an Android action actually happened. Ask before sensitive or irreversible actions.")
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", text)))
        val json = post("https://api.anthropic.com/v1/messages", key, body,
            mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01"))
        val content = json.optJSONArray("content") ?: JSONArray()
        return (0 until content.length()).mapNotNull { content.optJSONObject(it)?.optString("text") }
            .joinToString("\n").ifBlank { "No text response returned." }
    }

    private fun askOpenAI(key: String, modelId: String, text: String): String {
        val body = JSONObject()
            .put("model", modelId)
            .put("instructions", "You are PiberyAi Agent, a careful bilingual Bangla-English assistant. Plan tasks clearly. Never claim to perform phone actions unless an Android action actually happened. Ask before sensitive or irreversible actions.")
            .put("input", text)
        val json = post("https://api.openai.com/v1/responses", key, body)
        val out = StringBuilder()
        val arr = json.optJSONArray("output") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val content = arr.optJSONObject(i)?.optJSONArray("content") ?: continue
            for (j in 0 until content.length()) {
                val item = content.optJSONObject(j) ?: continue
                if (item.optString("type") == "output_text") out.append(item.optString("text"))
            }
        }
        return out.toString().ifBlank { "No text response returned." }
    }

    private fun askGemini(key: String, modelId: String, text: String): String {
        val body = JSONObject().put("contents",
            JSONArray().put(JSONObject().put("role", "user").put("parts",
                JSONArray().put(JSONObject().put("text",
                    "You are PiberyAi Agent, a careful bilingual Bangla-English assistant. Plan tasks clearly. Never claim to perform phone actions unless an Android action actually happened. Ask before sensitive or irreversible actions.\n\n$text")))))
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$key"
        val json = post(url, "", body)
        val candidates = json.optJSONArray("candidates") ?: JSONArray()
        val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
        return (0 until parts.length()).mapNotNull { parts.optJSONObject(it)?.optString("text") }
            .joinToString("\n").ifBlank { "No text response returned." }
    }

    private fun showStatus(message: String) {
        if (::status.isInitialized) status.text = message
    }

    override fun onInit(statusCode: Int) {
        ttsReady = statusCode == TextToSpeech.SUCCESS
        if (ttsReady) tts?.language = Locale("bn", "BD")
    }

    private fun speak(text: String) {
        if (!ttsReady) return
        val result = tts?.setLanguage(Locale("bn", "BD")) ?: TextToSpeech.LANG_MISSING_DATA
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale.US
        }
        tts?.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "pibery-response")
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        executor.shutdownNow()
        super.onDestroy()
    }
}
