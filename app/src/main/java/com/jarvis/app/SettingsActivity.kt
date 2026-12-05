package com.jarvis.app

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun field(root: LinearLayout, label: String, value: String, pwd: Boolean = false): EditText {
        root.addView(TextView(this).apply { text = label; setPadding(0, dp(14), 0, 0) })
        val e = EditText(this).apply {
            setText(value)
            setSingleLine(true)
            if (pwd) inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        root.addView(e, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return e
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(20))
        }
        root.addView(TextView(this).apply { text = "Settings"; textSize = 24f })

        val key = field(root, "API key", Prefs.key(this), pwd = true)
        val url = field(root, "API URL (OpenAI-compatible chat completions)", Prefs.url(this))
        val model = field(root, "Model", Prefs.model(this))
        val lang = field(root, "Voice language (ur-PK, hi-IN, en-US ...)", Prefs.lang(this))

        root.addView(Button(this).apply {
            text = "Save"
            setOnClickListener {
                Prefs.save(this@SettingsActivity, key.text.toString(), url.text.toString(),
                    model.text.toString(), lang.text.toString())
                Toast.makeText(this@SettingsActivity, "Saved", Toast.LENGTH_SHORT).show()
                finish()
            }
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
