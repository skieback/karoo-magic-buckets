package dev.magicbuckets.karoo.engine

import kotlin.math.max

/**
 * Stand-in for Xert's engine so the field works before Xert enables the app.
 *
 * NOT Xert's model. It uses a simple training-stress rule: each second adds
 * (P / FTP)^2 * 100 / 3600 XSS (so an hour at threshold = 100), put in a bucket by power:
 *  - below threshold power (FTP)                 -> Low
 *  - FTP up to a quarter of the way to peak power -> High
 *  - above that                                   -> Peak
 * Good enough to see the buckets fill on a ride; numbers will differ from Xert's.
 */
class StandInEngine(private val sig: Signature) : BucketEngine {
    override val name = "Stand-in (not Xert's numbers)"

    private var targets = Xss()
    private var done = Xss()
    private var lastSeconds: Long? = null

    override fun setDay(targets: Xss, done: Xss) {
        this.targets = targets
        this.done = done
        lastSeconds = null
    }

    override fun push(seconds: Long, watts: Double) {
        val prev = lastSeconds
        lastSeconds = seconds
        if (prev != null && seconds <= prev) return
        // Like Xert: gaps over 9 s count as zero power, so only score this one second.
        val p = max(0.0, watts)
        if (p <= 0.0 || sig.ftp <= 0.0) return
        val xss = (p / sig.ftp) * (p / sig.ftp) * 100.0 / 3600.0
        val highTop = sig.ftp + 0.25 * max(0.0, sig.pp - sig.ftp)
        done += when {
            p < sig.ftp -> Xss(low = xss)
            p < highTop -> Xss(high = xss)
            else -> Xss(peak = xss)
        }
    }

    override fun state() = BucketState(targets, done, name)
}
