package dev.magicbuckets.karoo.engine

/** Xert fitness signature. hie is in kJ, powers in watts. */
data class Signature(
    val ftp: Double,
    val ltp: Double,
    val hie: Double,
    val pp: Double,
)

/** One value per Magic Bucket. */
data class Xss(val low: Double = 0.0, val high: Double = 0.0, val peak: Double = 0.0) {
    operator fun plus(o: Xss) = Xss(low + o.low, high + o.high, peak + o.peak)
}

/**
 * What the data field shows.
 * [targets] are what is left to do today when the ride started; [done] is what this ride has filled.
 */
data class BucketState(
    val targets: Xss,
    val done: Xss,
    /** Short status, e.g. engine name or "No targets". */
    val note: String? = null,
    /** Xert's Magic Buckets guidance (what to ride now); null without Xert's engine or before a ride. */
    val guidance: Guidance? = null,
    /** Current power for the guidance field, averaged as the rider chose; null when off or not riding. */
    val currentPower: Double? = null,
)

/**
 * Magic Buckets guidance from Xert's engine (XertMagicBuckets in xert_engine.h). Times in seconds,
 * powers in watts; NaN where Xert doesn't know.
 */
data class Guidance(
    /** START, WARMUP, READY, INTERVAL, RECOVERY, EASY, COOLDOWN, FINISHED or ENDURANCE. */
    val state: String,
    val target: Double,
    val intervalPower: Double,
    val recoveryPower: Double,
    val endurancePower: Double,
    val challengeLevel: Double,
    val challengeTarget: Double,
    val recoverTo: Double,
    val intervalsDone: Double,
    val intervalsTotal: Double,
    val intervalDuration: Double,
    val recoveryTimeLeft: Double,
    val timeLeft: Double,
    val stateTime: Double,
    val intervalsLeft: Double,
    val timerValue: Double,
    /** ELAPSED, XSS LEFT, TIME LEFT, INT TIME or REC DUR. */
    val timerLabel: String,
)

/**
 * The bucket calculator. The real one is Xert's engine (RideEngine / xert_engine_*),
 * which drops in behind this interface once Xert enables the app.
 *
 * Calls mirror Xert's SDK: create with the signature, setDay() with targets, then push()
 * one sample per second while recording.
 */
interface BucketEngine {
    val name: String

    /** Remaining targets for today and anything already done (mirrors RideEngine.setDay). */
    fun setDay(targets: Xss, done: Xss = Xss())

    /** One power sample. [seconds] is ride time in whole seconds, [watts] instantaneous power. */
    fun push(seconds: Long, watts: Double)

    fun state(): BucketState

    /** Free native memory, if any. */
    fun close() {}
}

fun interface BucketEngineFactory {
    fun create(signature: Signature): BucketEngine
}
