package com.jarvis.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Prefs {
    const val DEFAULT_URL = "https://api.openai.com/v1/chat/completions"
    const val DEFAULT_MODEL = "gpt-4o-mini"
    const val DEFAULT_LANG = "ur-PK"

    private fun sp(c: Context) = c.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
    fun key(c: Context) = sp(c).getString("key", "") ?: ""
    fun url(c: Context) = sp(c).getString("url", DEFAULT_URL) ?: DEFAULT_URL
    fun model(c: Context) = sp(c).getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
    fun lang(c: Context) = sp(c).getString("lang", DEFAULT_LANG) ?: DEFAULT_LANG

    fun save(c: Context, key: String, url: String, model: String, lang: String) {
        sp(c).edit()
            .putString("key", key.trim())
            .putString("url", url.trim().ifEmpty { DEFAULT_URL })
            .putString("model", model.trim().ifEmpty { DEFAULT_MODEL })
            .putString("lang", lang.trim().ifEmpty { DEFAULT_LANG })
            .apply()
    }
}

object AiClient {

    private const val SYSTEM = """You are Jarvis, a voice assistant that controls the user's Android phone.
Reply in the same language the user speaks (Urdu, Hindi, Hinglish or English). Keep the spoken reply short.
Output ONLY one JSON object, no markdown, in this exact shape:
{"reply":"short spoken answer","actions":[ ... ]}
"actions" may be empty. Available actions, executed in order:
{"type":"open_app","name":"App name as shown on the phone"}
{"type":"click","text":"visible text of a button or item on the current screen"}
{"type":"type","text":"text to type into the focused/first input field"}
{"type":"scroll","direction":"down"|"up"}
{"type":"back"} {"type":"home"} {"type":"recents"} {"type":"notifications"}
{"type":"url","url":"https://..."}
{"type":"search","query":"web search text"}
{"type":"dial","number":"phone number"}
{"type":"read_screen"}
{"type":"wait","ms":1500}
After open_app add a wait action before click/type. Only use actions when the user asks to do something on the phone."""

    /** history: list of (role, content) with role "user" or "assistant". Returns the model's raw text. */
    fun chat(ctx: Context, history: List<Pair<String, String>>): String {
        val key = Prefs.key(ctx)
        if (key.isEmpty()) throw Exception("Pehle Settings mein API key daalo.")

        val msgs = JSONArray()
        msgs.put(JSONObject().put("role", "system").put("content", SYSTEM))
        for ((role, content) in history) {
            msgs.put(JSONObject().put("role", role).put("content", content))
        }
        val body = JSONObject()
            .put("model", Prefs.model(ctx))
            .put("messages", msgs)
            .put("temperature", 0.3)

        val conn = URL(Prefs.url(ctx)).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20000
            conn.readTimeout = 60000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer $key")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw Exception("Server error $code: ${text.take(300)}")

            return JSONObject(text)
                .getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        } finally {
            conn.disconnect()
        }
    }
}
