package dev.magicbuckets.karoo.xert

import android.net.Uri
import dev.magicbuckets.karoo.BuildConfig

object XertConfig {
    const val BASE = "https://www.xertonline.com"
    const val AUTHORIZE = "$BASE/oauth/authorize"
    const val TOKEN = "$BASE/oauth/token"

    /**
     * Loopback redirect. Xert allows http://127.0.0.1/callback (any port) by default for
     * apps without a secret. We never actually serve it: the sign-in WebView catches the
     * redirect before it loads and reads the code out of the URL.
     */
    const val REDIRECT_URI = "http://127.0.0.1/callback"

    /** Only what the field needs: today's remaining targets + fitness signature. */
    const val SCOPES = "training:read"

    /** Set at build time (gradle property or env XERT_CLIENT_ID). Personal "My App" ids start with xa_. */
    val clientId: String get() = BuildConfig.XERT_CLIENT_ID

    fun authorizeUrl(state: String, challenge: String): String = Uri.parse(AUTHORIZE).buildUpon()
        .appendQueryParameter("response_type", "code")
        .appendQueryParameter("client_id", clientId)
        .appendQueryParameter("redirect_uri", REDIRECT_URI)
        .appendQueryParameter("scope", SCOPES)
        .appendQueryParameter("state", state)
        .appendQueryParameter("code_challenge", challenge)
        .appendQueryParameter("code_challenge_method", "S256")
        .build().toString()
}
