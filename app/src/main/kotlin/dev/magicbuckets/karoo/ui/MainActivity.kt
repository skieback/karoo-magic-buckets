package dev.magicbuckets.karoo.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.CheckBox
import android.widget.HorizontalScrollView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.magicbuckets.karoo.BuildConfig
import dev.magicbuckets.karoo.Prefs
import dev.magicbuckets.karoo.engine.BucketState
import dev.magicbuckets.karoo.engine.EngineProvider
import dev.magicbuckets.karoo.engine.XertNative
import dev.magicbuckets.karoo.engine.Xss
import dev.magicbuckets.karoo.xert.Pkce
import dev.magicbuckets.karoo.xert.XertApi
import dev.magicbuckets.karoo.xert.XertConfig
import io.hammerhead.karooext.KarooSystemService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings screen: sign in to Xert, sync targets, manual targets, demo mode, field preview. */
class MainActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private val karoo by lazy { KarooSystemService(this) }
    private val api by lazy { XertApi(karoo, prefs) }
    private val scope: CoroutineScope = MainScope()

    private lateinit var status: TextView
    private lateinit var preview: ImageView
    private lateinit var low: EditText
    private lateinit var high: EditText
    private lateinit var peak: EditText

    private var pendingVerifier: String? = null
    private var pendingState: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let {
            pendingVerifier = it.getString("verifier")
            pendingState = it.getString("state")
        }
        val pad = (12 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        fun label(t: String, size: Float = 16f) = TextView(this).apply { text = t; textSize = size }.also { col.addView(it) }
        fun button(t: String, onClick: () -> Unit) = Button(this).apply { text = t; setOnClickListener { onClick() } }.also { col.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)) }

        label("Magic Buckets ${BuildConfig.VERSION_NAME}", 22f)
        preview = ImageView(this).also { col.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, (110 * resources.displayMetrics.density).toInt())) }
        status = label("")

        button("Sign in with Xert") { signIn() }
        button("Sync today's targets") { sync() }
        button("Sign out") { prefs.signOut(); refresh("Signed out") }

        label("\nOr type today's remaining targets (XSS):")
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun num(hint: String) = EditText(this).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }.also { row.addView(it, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }
        low = num("Low"); high = num("High"); peak = num("Peak")
        col.addView(row)
        button("Save targets") {
            prefs.targets = Xss(low.d(), high.d(), peak.d())
            prefs.targetsSource = "typed in"
            refresh("Targets saved")
        }

        label("\nXMB Guidance: current power under the target")
        val choices = listOf(3 to "3 s avg", 5 to "5 s avg", 10 to "10 s avg", 1 to "Instant", 0 to "Off")
        RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            choices.forEachIndexed { i, (secs, name) ->
                addView(RadioButton(this@MainActivity).apply {
                    id = 1000 + i
                    text = name
                    isChecked = prefs.guidancePowerSeconds == secs
                })
            }
            setOnCheckedChangeListener { _, checkedId -> prefs.guidancePowerSeconds = choices[checkedId - 1000].first }
        }.also { col.addView(HorizontalScrollView(this).apply { addView(it) }) }

        CheckBox(this).apply {
            text = "Demo mode (fake power, for trying it indoors)"
            isChecked = prefs.demoMode
            setOnCheckedChangeListener { _, on -> prefs.demoMode = on }
        }.also { col.addView(it) }

        label("\nBuckets fill only while a ride is recording. Add the \"Magic Buckets\" and \"XMB Guidance\" fields to a ride page, each full width and one row tall.", 13f)
        setContentView(ScrollView(this).apply { addView(col) })

        XertNative.applyLicence(prefs.xertLicence)
        karoo.connect { }
        refresh(null)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("verifier", pendingVerifier)
        outState.putString("state", pendingState)
    }

    override fun onDestroy() {
        scope.cancel()
        karoo.disconnect()
        super.onDestroy()
    }

    private fun signIn() {
        if (XertConfig.clientId.isBlank()) {
            refresh("No Xert client id in this build. Set XERT_CLIENT_ID and rebuild.")
            return
        }
        val verifier = Pkce.newVerifier().also { pendingVerifier = it }
        val state = Pkce.newState().also { pendingState = it }
        val url = XertConfig.authorizeUrl(state, Pkce.challenge(verifier))
        startActivityForResult(Intent(this, XertLoginActivity::class.java).putExtra(XertLoginActivity.EXTRA_URL, url), REQ_LOGIN)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_LOGIN || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        uri.getQueryParameter("error")?.let { refresh("Xert said: $it ${uri.getQueryParameter("error_description").orEmpty()}"); return }
        val code = uri.getQueryParameter("code")
        if (code == null || uri.getQueryParameter("state") != pendingState) {
            refresh("Sign-in failed (missing code or state mismatch)")
            return
        }
        val verifier = pendingVerifier ?: return
        refresh("Signing in…")
        scope.launch {
            val msg = runCatching {
                withContext(Dispatchers.IO) { api.exchangeCode(code, verifier); api.sync() }
            }.fold({ "Signed in. $it" }, { "Sign-in error: ${it.message}" })
            refresh(msg)
        }
    }

    private fun sync() {
        if (!prefs.signedIn) { refresh("Sign in first, or type targets below."); return }
        refresh("Syncing…")
        scope.launch {
            val msg = runCatching { withContext(Dispatchers.IO) { api.sync() } }
                .fold({ it }, { "Sync error: ${it.message}" })
            refresh(msg)
        }
    }

    private fun refresh(message: String?) {
        val t = prefs.targets
        val sig = prefs.signature
        status.text = buildString {
            message?.let { appendLine(it) }
            appendLine(if (prefs.signedIn) "Xert: signed in" else "Xert: not signed in")
            appendLine(if (t == null) "Targets: none" else "Targets: L %.1f  H %.1f  P %.1f (%s)".format(t.low, t.high, t.peak, prefs.targetsSource ?: "?"))
            appendLine(if (sig == null) "Signature: default (sign in to fetch yours)" else "Signature: FTP %.0f W, LTP %.0f W, HIE %.1f kJ, PP %.0f W".format(sig.ftp, sig.ltp, sig.hie, sig.pp))
            append("Engine: ").append(
                EngineProvider.factory.create(sig ?: Prefs.DEFAULT_SIGNATURE).also { it.close() }.name,
            )
        }
        t?.let { if (low.text.isEmpty()) { low.setText("%.1f".format(it.low)); high.setText("%.1f".format(it.high)); peak.setText("%.1f".format(it.peak)) } }
        val w = resources.displayMetrics.widthPixels - 2 * (12 * resources.displayMetrics.density).toInt()
        val h = (110 * resources.displayMetrics.density).toInt()
        preview.setImageBitmap(BucketRenderer(this).render(BucketState(t ?: Xss(), Xss(), null), w, h))
    }

    private fun EditText.d() = text.toString().toDoubleOrNull() ?: 0.0

    companion object {
        private const val REQ_LOGIN = 1
    }
}
