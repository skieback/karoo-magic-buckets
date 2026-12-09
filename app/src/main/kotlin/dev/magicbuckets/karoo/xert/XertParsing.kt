package dev.magicbuckets.karoo.xert

import dev.magicbuckets.karoo.engine.Signature
import dev.magicbuckets.karoo.engine.Xss
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.contentOrNull

/** Lenient JSON parsing of Xert responses (field names from xertonline.com/api/openapi.yaml). */
object XertParsing {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Tokens(val access: String, val refresh: String?, val expiresInSec: Long)

    fun tokens(body: String): Tokens {
        val o = json.parseToJsonElement(body) as JsonObject
        return Tokens(
            access = o.str("access_token") ?: error("no access_token in token response"),
            refresh = o.str("refresh_token"),
            expiresInSec = o.num("expires_in")?.toLong() ?: 3600L,
        )
    }

    /** GET /oauth/v2/sdk/licence -> {"licence": "xl1:...", "client_id": ..., "expires_at": ...}. */
    fun licence(body: String): String? =
        (json.parseToJsonElement(body) as? JsonObject)?.str("licence")?.takeIf { it.isNotBlank() }

    /** GET /oauth/v2/training/today -> targets.remaining {low, high, peak}. */
    fun remainingTargets(body: String): Xss? {
        val o = json.parseToJsonElement(body) as? JsonObject ?: return null
        val remaining = (o["targets"] as? JsonObject)?.get("remaining") as? JsonObject ?: return null
        return Xss(remaining.num("low") ?: 0.0, remaining.num("high") ?: 0.0, remaining.num("peak") ?: 0.0)
    }

    /**
     * Finds a {ftp, ltp, hie, pp} signature object in training_info or user responses.
     * The exact schema isn't in Xert's public summary, so search for a "signature" object
     * anywhere in the document and accept "tp" as an alias for ftp.
     */
    fun signature(body: String): Signature? {
        val root = json.parseToJsonElement(body)
        val sig = findObject(root, "signature") ?: return null
        val ftp = sig.num("ftp") ?: sig.num("tp") ?: return null
        val pp = sig.num("pp") ?: return null
        val hie = sig.num("hie") ?: sig.num("hieKJ") ?: return null
        val ltp = sig.num("ltp") ?: (ftp * 0.75)
        return Signature(ftp = ftp, ltp = ltp, hie = hie, pp = pp)
    }

    private fun findObject(e: JsonElement, key: String): JsonObject? = when (e) {
        is JsonObject -> (e[key] as? JsonObject) ?: e.values.firstNotNullOfOrNull { findObject(it, key) }
        is kotlinx.serialization.json.JsonArray -> e.firstNotNullOfOrNull { findObject(it, key) }
        else -> null
    }

    private fun JsonObject.str(k: String) = (this[k] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
    private fun JsonObject.num(k: String): Double? =
        (this[k] as? kotlinx.serialization.json.JsonPrimitive)?.let { it.doubleOrNull ?: it.longOrNull?.toDouble() }
}
