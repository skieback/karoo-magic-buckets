package dev.magicbuckets.karoo.xert

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** OAuth PKCE helpers (RFC 7636, S256), as Xert requires for apps without a client secret. */
object Pkce {
    private val rng = SecureRandom()
    private val b64 = Base64.getUrlEncoder().withoutPadding()

    /** 43–128 chars from [A-Za-z0-9-._~]; 32 random bytes -> 43 base64url chars. */
    fun newVerifier(): String = ByteArray(32).also(rng::nextBytes).let(b64::encodeToString)

    fun challenge(verifier: String): String =
        b64.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    fun newState(): String = ByteArray(16).also(rng::nextBytes).let(b64::encodeToString)
}
