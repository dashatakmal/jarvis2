package com.jarvis.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject

class ActionRunner(private val ctx: Context, private val say: (String) -> Unit) {

    private val handler = Handler(Looper.getMainLooper())

    fun run(actions: JSONArray) = step(actions, 0)

    private fun step(a: JSONArray, i: Int) {
        if (i >= a.length()) return
        val o = a.optJSONObject(i)
        if (o == null) { step(a, i + 1); return }
        val delay = exec(o)
        if (delay < 0) return // abort chain
        handler.postDelayed({ step(a, i + 1) }, delay)
    }

    private fun needService(): JarvisService? {
        val s = JarvisService.instance
        if (s == null) say("Pehle Enable service dabao aur Accessibility mein Jarvis ON karo.")
        return s
    }

    private fun start(i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(i) } catch (e: Exception) { say("Yeh khul nahi saka: ${e.message}") }
    }

    /** Returns delay in ms before next action, or -1 to stop. */
    private fun exec(o: JSONObject): Long {
        when (o.optString("type")) {
            "open_app" -> {
                val name = o.optString("name")
                val pm = ctx.packageManager
                val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val hit = pm.queryIntentActivities(launch, 0).firstOrNull {
                    it.loadLabel(pm).toString().contains(name, ignoreCase = true)
                }
                if (hit == null) { say("$name app nahi mila."); return -1 }
                val i = pm.getLaunchIntentForPackage(hit.activityInfo.packageName)
                if (i == null) { say("$name khul nahi saka."); return -1 }
                start(i)
                return 1800
            }
            "click" -> {
                val s = needService() ?: return -1
                if (!s.clickText(o.optString("text"))) say("\"${o.optString("text")}\" screen par nahi mila.")
                return 900
            }
            "type" -> {
                val s = needService() ?: return -1
                if (!s.typeText(o.optString("text"))) say("Type karne ke liye koi box nahi mila.")
                return 700
            }
            "scroll" -> {
                val s = needService() ?: return -1
                s.scroll(o.optString("direction", "down") != "up")
                return 700
            }
            "back" -> return global(AccessibilityService.GLOBAL_ACTION_BACK)
            "home" -> return global(AccessibilityService.GLOBAL_ACTION_HOME)
            "recents" -> return global(AccessibilityService.GLOBAL_ACTION_RECENTS)
            "notifications" -> return global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            "url" -> {
                start(Intent(Intent.ACTION_VIEW, Uri.parse(o.optString("url"))))
                return 1500
            }
            "search" -> {
                start(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + Uri.encode(o.optString("query")))))
                return 1500
            }
            "dial" -> {
                start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(o.optString("number")))))
                return 1500
            }
            "read_screen" -> {
                val s = needService() ?: return -1
                val t = s.readScreen()
                say(if (t.isEmpty()) "Screen par kuch parhne ko nahi mila." else t)
                return 500
            }
            "wait" -> return o.optLong("ms", 1000).coerceIn(200, 8000)
        }
        return 100
    }

    private fun global(action: Int): Long {
        val s = needService() ?: return -1
        s.performGlobalAction(action)
        return 800
    }
}
