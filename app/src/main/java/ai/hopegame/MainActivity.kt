package ai.hopegame

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Native workbench shell and BYOK connection setup. The first platform frame remains pure black. */
class MainActivity : Activity() {
    private val ink = Color.rgb(8, 10, 9)
    private val panel = Color.rgb(20, 24, 21)
    private val green = Color.rgb(190, 244, 110)
    private val muted = Color.rgb(153, 163, 151)
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var root: LinearLayout
    private lateinit var vault: ProviderVault
    private var providerScreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = ink
        window.navigationBarColor = ink
        window.setBackgroundDrawableResource(android.R.color.black)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        vault = ProviderVault(this)
        showHome()
    }

    @Deprecated("Use the toolbar back action; this override also preserves the expected system-back behavior.")
    override fun onBackPressed() {
        if (providerScreen) showHome() else super.onBackPressed()
    }

    private fun showHome() {
        providerScreen = false
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(ink); alpha = 0f }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroll)
        root.setPadding(dp(24), dp(54), dp(24), dp(30))
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        top.addView(label("HOPEGAME", 12, green, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(action("Provider setup") { showProvider() })
        root.addView(top)
        space(root, 42)
        root.addView(label("Your next game\nstarts here.", 34, Color.WHITE, true))
        space(root, 10)
        root.addView(label("A focused workspace for making and testing mobile-first games.", 15, muted, false))
        space(root, 30)
        val projectCard = card()
        projectCard.addView(label("PROJECTS", 11, muted, true))
        space(projectCard, 18)
        val empty = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(16), dp(28), dp(16), dp(28)) }
        empty.addView(label("✳", 31, green, true).apply { gravity = Gravity.CENTER })
        space(empty, 12)
        empty.addView(label("No game projects yet", 19, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        space(empty, 7)
        empty.addView(label("Connect your model provider to start building.", 14, muted, false).apply { gravity = Gravity.CENTER })
        space(empty, 18)
        empty.addView(primary("Set up a provider") { showProvider() }, LinearLayout.LayoutParams(-1, dp(50)))
        projectCard.addView(empty)
        root.addView(projectCard)
        space(root, 20)
        val status = card()
        status.addView(label("LOCAL-FIRST BY DESIGN", 11, green, true))
        space(status, 10)
        status.addView(label("Your projects stay on this device. Model access is only used after you configure your own provider.", 14, muted, false))
        root.addView(status)
        root.animate().alpha(1f).setDuration(260).start()
    }

    private fun showProvider() {
        providerScreen = true
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(ink) }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroll)
        root.setPadding(dp(24), dp(54), dp(24), dp(32))
        root.addView(action("‹   Back") { showHome() })
        space(root, 28)
        root.addView(label("Bring your own\nmodel.", 32, Color.WHITE, true))
        space(root, 9)
        root.addView(label("Credentials are encrypted with Android Keystore on this device.", 14, muted, false))
        space(root, 25)

        val prefs = getSharedPreferences("provider_settings_v1", MODE_PRIVATE)
        val urlField = field("https://api.openai.com/v1", "Base URL (HTTPS)").apply { setText(prefs.getString("base_url", "https://api.openai.com/v1")) }
        val modelField = field("gpt-4.1-mini", "Model ID").apply { setText(prefs.getString("model_id", "")) }
        val keyField = field("API key", "API key (stored encrypted)", true).apply { setText(vault.load().orEmpty()) }
        root.addView(urlField); space(root, 14)
        root.addView(modelField); space(root, 14)
        root.addView(keyField); space(root, 20)
        val feedback = label("", 13, muted, false)
        root.addView(primary("Save provider") {
            val base = urlField.text.toString().trim().trimEnd('/')
            val model = modelField.text.toString().trim()
            if (!validBaseUrl(base)) { feedback.text = "Enter a valid HTTPS base URL (loopback HTTP is also allowed)."; feedback.setTextColor(Color.rgb(255, 150, 130)) }
            else if (model.isBlank()) { feedback.text = "Enter the model ID exactly as your provider exposes it."; feedback.setTextColor(Color.rgb(255, 150, 130)) }
            else try {
                prefs.edit().putString("base_url", base).putString("model_id", model).commit()
                vault.save(keyField.text.toString().trim())
                feedback.text = "Provider settings saved on this device."; feedback.setTextColor(green)
                Toast.makeText(this, "Provider saved", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) { feedback.text = "Could not secure the key with Android Keystore. It was not saved."; feedback.setTextColor(Color.rgb(255, 150, 130)) }
        }, LinearLayout.LayoutParams(-1, dp(52)))
        space(root, 12)
        root.addView(action("Test connection and discover models") {
            val base = urlField.text.toString().trim().trimEnd('/')
            val key = keyField.text.toString().trim()
            if (!validBaseUrl(base)) { feedback.text = "Use HTTPS, or HTTP on localhost/127.0.0.1 only."; feedback.setTextColor(Color.rgb(255, 150, 130)); return@action }
            if (key.isBlank()) { feedback.text = "Enter an API key before testing."; feedback.setTextColor(Color.rgb(255, 150, 130)); return@action }
            feedback.text = "Connecting securely…"; feedback.setTextColor(muted)
            executor.execute {
                val result = testModels(base, key)
                mainHandler.post {
                    if (isFinishing) return@post
                    feedback.text = result.first; feedback.setTextColor(if (result.second) green else Color.rgb(255, 150, 130))
                    if (result.second && modelField.text.isNullOrBlank() && result.third.isNotEmpty()) modelField.setText(result.third.first())
                }
            }
        })
        space(root, 18)
        root.addView(feedback)
        space(root, 20)
        val info = card()
        info.addView(label("Provider compatibility", 16, Color.WHITE, true))
        space(info, 8)
        info.addView(label("This setup checks an OpenAI-compatible /models endpoint. Keys are sent only to the base URL you enter and are never written to the event log.", 13, muted, false))
        root.addView(info)
    }

    private fun testModels(base: String, key: String): Triple<String, Boolean, List<String>> {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint = if (base.endsWith("/models")) base else "$base/models"
            conn = URL(endpoint).openConnection() as HttpURLConnection
            conn.connectTimeout = 12_000; conn.readTimeout = 12_000; conn.requestMethod = "GET"
            conn.setRequestProperty("Authorization", "Bearer $key"); conn.setRequestProperty("Accept", "application/json")
            val code = conn.responseCode
            if (code !in 200..299) {
                val detail = (conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "").take(240)
                val diagnosis = when (code) { 401, 403 -> "Check the API key and provider permissions."; 404 -> "The /models endpoint was not found. Confirm the base URL."; 429 -> "The provider rate-limited this request. Try again later."; in 500..599 -> "The provider is having a server error. Try again later."; else -> "Check the base URL, key, and provider error response." }
                Triple("HTTP $code. $diagnosis${if (detail.isNotBlank()) "\n$detail" else ""}", false, emptyList())
            } else {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val list = JSONObject(body).optJSONArray("data")
                val ids = buildList { if (list != null) for (i in 0 until list.length()) { val id = list.optJSONObject(i)?.optString("id").orEmpty(); if (id.isNotBlank()) add(id) } }
                Triple(if (ids.isEmpty()) "Connection succeeded. No models were listed; enter the model ID manually." else "Connected. Found ${ids.size} model${if (ids.size == 1) "" else "s"}. First: ${ids.first()}", true, ids)
            }
        } catch (e: Exception) {
            Triple("Connection failed: ${e.localizedMessage ?: e.javaClass.simpleName}. Check internet access, TLS, URL, and provider availability.", false, emptyList())
        } finally { conn?.disconnect() }
    }

    private fun validBaseUrl(value: String): Boolean = try {
        val url = URL(value)
        val safeAddress = url.host.isNotBlank() && url.userInfo == null && url.query == null && url.ref == null
        val loopback = url.host == "localhost" || url.host == "127.0.0.1" || url.host == "[::1]"
        safeAddress && (url.protocol == "https" || (url.protocol == "http" && loopback))
    } catch (_: Exception) { false }

    private fun field(hint: String, title: String, secret: Boolean = false): EditText {
        // Labels remain attached through accessible EditText hints for compactness.
        return EditText(this).apply {
            this.hint = title
            setSingleLine(true); textSize = 15f; setTextColor(Color.WHITE); setHintTextColor(muted)
            setPadding(dp(15), dp(14), dp(15), dp(14)); background = rounded(panel, 16)
            if (secret) { inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; contentDescription = title }
            else { inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI; contentDescription = title }
            if (hint.isNotEmpty()) setHint(hint)
        }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(18)); background = rounded(panel, 22) }
    private fun primary(text: String, click: () -> Unit): Button = Button(this).apply { this.text = text; setTextColor(Color.rgb(15, 20, 11)); textSize = 14f; typeface = Typeface.DEFAULT_BOLD; background = rounded(green, 16); setOnClickListener { click() }; isAllCaps = false }
    private fun action(text: String, click: () -> Unit): TextView = TextView(this).apply { this.text = text; textSize = 14f; setTextColor(Color.WHITE); setPadding(dp(14), dp(12), dp(14), dp(12)); background = rounded(panel, 14); isClickable = true; isFocusable = true; contentDescription = text; setOnClickListener { click() } }
    private fun label(text: String, size: Int, color: Int, bold: Boolean): TextView = TextView(this).apply { this.text = text; textSize = size.toFloat(); setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD; setLineSpacing(dp(3).toFloat(), 1f) }
    private fun space(parent: LinearLayout, dp: Int) { parent.addView(View(this), LinearLayout.LayoutParams(1, this.dp(dp))) }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    override fun onDestroy() { super.onDestroy(); if (isFinishing) executor.shutdownNow() }
}
