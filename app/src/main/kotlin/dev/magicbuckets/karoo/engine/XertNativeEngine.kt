package dev.magicbuckets.karoo.engine

import dev.magicbuckets.karoo.BuildConfig
import timber.log.Timber

/** Raw JNI calls into Xert's engine (app/src/main/cpp/xert_jni.c). */
object XertNative {
    /** True when this build includes the engine (the private library was present at build time). */
    val loaded: Boolean = BuildConfig.XERT_NATIVE && runCatching { System.loadLibrary("xert_jni") }
        .onFailure { Timber.w(it, "xert_jni not loaded") }.isSuccess

    const val LICENCE_OK = 1

    external fun version(): String
    external fun setLicence(licence: String): Int
    external fun licenceStatus(): Int
    external fun licenceExpires(): Double
    external fun create(pp: Double, tp: Double, hieKj: Double): Long
    external fun destroy(handle: Long)
    external fun push(handle: Long, t: Double, watts: Double): Int
    external fun setLtp(handle: Long, watts: Double)
    external fun setTargets(handle: Long, low: Double, high: Double, peak: Double)
    external fun metrics(handle: Long, out: DoubleArray)
    external fun bucketState(handle: Long): String?
    external fun magicBuckets(handle: Long, out: DoubleArray): String?

    /** Sets a licence from GET /oauth/v2/sdk/licence. Returns Xert's code (1 = OK). */
    fun applyLicence(licence: String?): Int {
        if (!loaded || licence.isNullOrBlank()) return 0
        return setLicence(licence).also { Timber.i("Xert licence set: $it, status ${licenceStatus()}") }
    }

    fun ready(): Boolean = loaded && licenceStatus() == LICENCE_OK
}

/** Xert's real engine behind [BucketEngine]. One engine per ride; use from one thread. */
class XertNativeEngine private constructor(private var handle: Long, private val sig: Signature) : BucketEngine {
    override val name = "Xert engine ${runCatching { XertNative.version() }.getOrDefault("")}".trim()

    private var targets = Xss()
    private val out = DoubleArray(5)
    private val mb = DoubleArray(15)

    override fun setDay(targets: Xss, done: Xss) {
        // Targets are what's left today, so the buckets start empty for this ride (as Xert's setTargets).
        this.targets = targets
        if (handle != 0L) XertNative.setTargets(handle, targets.low, targets.high, targets.peak)
    }

    override fun push(seconds: Long, watts: Double) {
        if (handle != 0L) XertNative.push(handle, seconds.toDouble(), watts)
    }

    override fun state(): BucketState {
        if (handle == 0L) return BucketState(targets, Xss(), "Engine closed")
        XertNative.metrics(handle, out)
        fun v(d: Double) = if (d.isNaN()) 0.0 else d
        return BucketState(targets, Xss(v(out[0]), v(out[1]), v(out[2])), guidance = guidance())
    }

    private fun guidance(): Guidance? {
        val packed = XertNative.magicBuckets(handle, mb) ?: return null
        val state = packed.substringBefore('|')
        val label = packed.substringAfter('|', "")
        return Guidance(
            state, mb[0], mb[1], mb[2], mb[3], mb[4], mb[5], mb[6], mb[7], mb[8], mb[9],
            mb[10], mb[11], mb[12], mb[13], mb[14], label,
        )
    }

    override fun close() {
        if (handle != 0L) XertNative.destroy(handle)
        handle = 0L
    }

    companion object {
        /** Null when the engine isn't in this build or has no valid licence. */
        fun createOrNull(sig: Signature): XertNativeEngine? {
            if (!XertNative.ready()) return null
            val h = XertNative.create(sig.pp, sig.ftp, sig.hie)
            if (h == 0L) return null
            if (sig.ltp > 0) XertNative.setLtp(h, sig.ltp)
            return XertNativeEngine(h, sig)
        }
    }
}
