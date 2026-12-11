package dev.magicbuckets.karoo.xert

import dev.magicbuckets.karoo.Prefs
import dev.magicbuckets.karoo.engine.Signature
import dev.magicbuckets.karoo.engine.XertNative
import dev.magicbuckets.karoo.engine.Xss
import dev.magicbuckets.karoo.http
import io.hammerhead.karooext.KarooSystemService
import java.net.URLEncoder
import timber.log.Timber

class XertException(msg: String) : Exception(msg)

/** Xert REST calls, sent through the Karoo (Wi-Fi or phone). */
class XertApi(private val karoo: KarooSystemService, private val prefs: Prefs) {

    suspend fun exchangeCode(code: String, verifier: String) = tokenRequest(
        "grant_type" to "authorization_code",
        "client_id" to XertConfig.clientId,
        "code" to code,
        "redirect_uri" to XertConfig.REDIRECT_URI,
        "code_verifier" to verifier,
    )

    private suspend fun refresh() {
        val rt = prefs.refreshToken ?: throw XertException("Not signed in")
        tokenRequest("grant_type" to "refresh_token", "client_id" to XertConfig.clientId, "refresh_token" to rt)
    }

    private suspend fun tokenRequest(vararg form: Pair<String, String>) {
        val body = form.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        val r = karoo.http(
            "POST", XertConfig.TOKEN,
            mapOf("Content-Type" to "application/x-www-form-urlencoded", "Accept" to "application/json"),
            body.toByteArray(),
        )
        val text = r.body?.decodeToString().orEmpty()
        if (r.statusCode !in 200..299) throw XertException("Token request failed (${r.statusCode}): ${r.error ?: text.take(200)}")
        val t = XertParsing.tokens(text)
        prefs.accessToken = t.access
        // Each refresh issues a new refresh token; always keep the latest.
        t.refresh?.let { prefs.refreshToken = it }
        prefs.tokenExpiresAt = System.currentTimeMillis() + (t.expiresInSec - 60) * 1000
    }

    private suspend fun token(): String {
        if (prefs.accessToken == null || System.currentTimeMillis() > prefs.tokenExpiresAt) refresh()
        return prefs.accessToken ?: throw XertException("Not signed in")
    }

    private suspend fun get(path: String): String {
        val r = karoo.http("GET", XertConfig.BASE + path, mapOf("Authorization" to "Bearer ${token()}", "Accept" to "application/json"))
        val text = r.body?.decodeToString().orEmpty()
        if (r.statusCode !in 200..299) throw XertException("GET $path failed (${r.statusCode}): ${r.error ?: text.take(200)}")
        return text
    }

    suspend fun todayRemainingTargets(): Xss =
        XertParsing.remainingTargets(get("/oauth/v2/training/today")) ?: throw XertException("No targets in training/today")

    suspend fun signature(): Signature =
        XertParsing.signature(get("/oauth/v2/training_info")) ?: throw XertException("No signature in training_info")

    /**
     * Keeps the engine licence fresh: fetch when missing, rejected, or a week or less from expiry.
     * Returns the licence status code (1 = OK), or 0 when the engine isn't in this build.
     */
    suspend fun ensureLicence(): Int {
        if (!XertNative.loaded) return 0
        var status = XertNative.applyLicence(prefs.xertLicence)
        val expires = XertNative.licenceExpires()
        val weekLeft = expires.isNaN() || expires * 1000 - System.currentTimeMillis() < 7L * 24 * 3600 * 1000
        if (status != XertNative.LICENCE_OK || weekLeft) {
            val lic = XertParsing.licence(get("/oauth/v2/sdk/licence")) ?: throw XertException("No licence in response")
            status = XertNative.applyLicence(lic)
            if (status == XertNative.LICENCE_OK) prefs.xertLicence = lic
        }
        return status
    }

    /** Pull targets + signature (+ engine licence) into prefs. Returns a short status line. */
    suspend fun sync(): String {
        val targets = todayRemainingTargets()
        prefs.targets = targets
        prefs.targetsDate = Prefs.today()
        prefs.targetsSource = "Xert, synced ${java.text.SimpleDateFormat("EEE HH:mm").format(java.util.Date())}"
        runCatching { signature() }
            .onSuccess { prefs.signature = it }
            .onFailure { Timber.w(it, "signature fetch failed") }
        val lic = runCatching { ensureLicence() }.onFailure { Timber.w(it, "licence fetch failed") }.getOrDefault(-99)
        val engine = when (lic) {
            0 -> ""
            XertNative.LICENCE_OK -> " · Xert engine ready"
            -99 -> " · engine licence: fetch failed"
            else -> " · engine licence code $lic"
        }
        return "Targets L %.1f / H %.1f / P %.1f".format(targets.low, targets.high, targets.peak) + engine
    }
}
