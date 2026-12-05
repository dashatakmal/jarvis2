package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var log: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var micBtn: Button

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    private var listening = false

    private val history = ArrayList<Pair<String, String>>()
    private lateinit var runner: ActionRunner

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runner = ActionRunner(this) { msg -> append("Jarvis", msg); speak(msg) }
        buildUi()
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) applyTtsLanguage()
        }
        append("Jarvis", "Salaam! Mic dabao ya type karo.")
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(24), dp(8), dp(8))
            setBackgroundColor(Color.parseColor("#0D47A1"))
        }
        bar.addView(TextView(this).apply {
            text = "JARVIS"; textSize = 22f; setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(Button(this).apply {
            text = "Enable service"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        bar.addView(Button(this).apply {
            text = "Settings"
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        })
        root.addView(bar)

        log = TextView(this).apply { textSize = 16f; setPadding(dp(16), dp(12), dp(16), dp(12)) }
        scroll = ScrollView(this).apply { addView(log) }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(4), dp(8), dp(8))
        }
        input = EditText(this).apply {
            hint = "Yahan likho..."
            maxLines = 3
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, id, _ ->
                if (id == EditorInfo.IME_ACTION_SEND) { sendTyped(); true } else false
            }
        }
        row.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Button(this).apply { text = "Send"; setOnClickListener { sendTyped() } })
        micBtn = Button(this).apply { text = "Mic"; setOnClickListener { onMic() } }
        row.addView(micBtn)
        root.addView(row)

        setContentView(root)
    }

    private fun sendTyped() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        input.setText("")
        handle(t)
    }

    private fun append(who: String, msg: String) {
        runOnUiThread {
            log.append("$who: $msg\n\n")
            scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    private fun applyTtsLanguage() {
        val t = tts ?: return
        val r = t.setLanguage(Locale.forLanguageTag(Prefs.lang(this)))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            t.setLanguage(Locale.getDefault())
        }
    }

    private fun speak(text: String) {
        if (ttsReady) tts?.speak(text.take(1500), TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    // ---------- AI ----------
    private fun handle(text: String) {
        append("Aap", text)
        history.add("user" to text)
        while (history.size > 10) history.removeAt(0)
        val snapshot = ArrayList(history)
        Thread {
            try {
                val raw = AiClient.chat(this, snapshot)
                runOnUiThread {
                    history.add("assistant" to raw)
                    var reply = raw
                    var actions = JSONArray()
                    val s = raw.indexOf('{')
                    val e = raw.lastIndexOf('}')
                    if (s >= 0 && e > s) {
                        try {
                            val o = JSONObject(raw.substring(s, e + 1))
                            reply = o.optString("reply", "")
                            actions = o.optJSONArray("actions") ?: JSONArray()
                        } catch (_: Exception) { /* keep raw text as reply */ }
                    }
                    if (reply.isNotEmpty()) { append("Jarvis", reply); speak(reply) }
                    if (actions.length() > 0) runner.run(actions)
                }
            } catch (ex: Exception) {
                append("Error", ex.message ?: ex.toString())
            }
        }.start()
    }

    // ---------- Voice input ----------
    private fun onMic() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            return
        }
        if (listening) { recognizer?.stopListening(); return }
        startListening()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (code == 1 && results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED) startListening()
        else Toast.makeText(this, "Mic permission chahiye", Toast.LENGTH_SHORT).show()
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Is phone par speech recognition nahi hai", Toast.LENGTH_LONG).show()
            return
        }
        tts?.stop()
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) { listening = true; micBtn.text = "Sun raha..." }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(t: Int, p: Bundle?) {}
                override fun onPartialResults(p: Bundle?) {}
                override fun onError(error: Int) {
                    listening = false; micBtn.text = "Mic"
                    if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        Toast.makeText(this@MainActivity, "Mic error $error", Toast.LENGTH_SHORT).show()
                }
                override fun onResults(r: Bundle?) {
                    listening = false; micBtn.text = "Mic"
                    val t = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!t.isNullOrBlank()) handle(t)
                }
            })
        }
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Prefs.lang(this@MainActivity))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer?.startListening(i)
    }

    override fun onResume() {
        super.onResume()
        if (ttsReady) applyTtsLanguage()
    }

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}
