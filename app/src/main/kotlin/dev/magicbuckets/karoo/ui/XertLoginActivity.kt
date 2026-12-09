package dev.magicbuckets.karoo.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import dev.magicbuckets.karoo.xert.XertConfig

/**
 * Shows Xert's sign-in page in a WebView on the Karoo. When Xert redirects to
 * http://127.0.0.1/callback?code=...&state=..., we catch it here (nothing is served on 127.0.0.1)
 * and hand the code back to MainActivity.
 */
class XertLoginActivity : Activity() {
    private var done = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra(EXTRA_URL) ?: return finish()
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                maybeFinish(request.url)

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                if (maybeFinish(Uri.parse(url))) view.stopLoading()
            }
        }
        setContentView(web)
        web.loadUrl(url)
    }

    private fun maybeFinish(uri: Uri): Boolean {
        if (!uri.toString().startsWith(XertConfig.REDIRECT_URI.substringBefore("/callback"))) return false
        if (done) return true
        done = true
        setResult(RESULT_OK, Intent().setData(uri))
        finish()
        return true
    }

    companion object {
        const val EXTRA_URL = "url"
    }
}
