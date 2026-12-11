package dev.magicbuckets.karoo

import dev.magicbuckets.karoo.engine.BucketEngine
import dev.magicbuckets.karoo.engine.BucketState
import dev.magicbuckets.karoo.engine.EngineProvider
import dev.magicbuckets.karoo.engine.Xss
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.RideState
import io.hammerhead.karooext.models.StreamState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.math.PI
import kotlin.math.sin

/**
 * Runs inside the extension service. Feeds 1 Hz power into the bucket engine while a ride
 * is recording and publishes the result for the data field.
 */
object RideSession {
    private val _state = MutableStateFlow<BucketState?>(null)
    val state: StateFlow<BucketState?> = _state

    @Volatile private var latestWatts = 0.0
    @Volatile private var rideState: RideState = RideState.Idle
    private var engine: BucketEngine? = null
    private var rideSeconds = 0L
    private val recent = ArrayDeque<Double>()
    private var job: Job? = null

    val riding: Boolean get() = rideState is RideState.Recording || rideState is RideState.Paused

    fun start(scope: CoroutineScope, karoo: KarooSystemService, prefs: Prefs, sync: TargetSync) {
        if (job != null) return
        publishIdle(prefs)
        job = scope.launch {
            launch {
                karoo.streamDataFlow(DataType.Type.POWER).collect { s ->
                    latestWatts = (s as? StreamState.Streaming)?.dataPoint?.singleValue ?: 0.0
                }
            }
            launch {
                karoo.consumerFlow<RideState>().collect { rs ->
                    val prev = rideState
                    rideState = rs
                    Timber.d("ride state $prev -> $rs")
                    if (rs is RideState.Recording && engine == null) {
                        synchronized(this@RideSession) { newRide(prefs) }
                        // Targets from an earlier day: fetch today's now and use them if they arrive
                        // in the first couple of minutes (nothing meaningful filled yet).
                        if (!prefs.targetsAreToday) launch {
                            val fresh = sync.sync() ?: return@launch
                            synchronized(this@RideSession) { if (rideSeconds < 120) engine?.setDay(fresh) }
                        }
                    }
                    if (rs is RideState.Idle && prev !is RideState.Idle) synchronized(this@RideSession) { endRide() }
                }
            }
            // 1 Hz ticker: Xert's engine wants exactly one sample per second.
            while (isActive) {
                delay(1000)
                synchronized(this@RideSession) { tick(prefs) }
            }
        }
    }

    // One engine, one thread at a time (Xert's engine isn't thread-safe): callers hold the lock.
    private fun tick(prefs: Prefs) {
        run {
                val e = engine
                if (e != null && rideState is RideState.Recording) {
                    rideSeconds++
                    val watts = if (prefs.demoMode) demoWatts(rideSeconds, prefs) else latestWatts
                    e.push(rideSeconds, watts)
                    recent.addLast(watts)
                    while (recent.size > 10) recent.removeFirst()
                    _state.value = e.state().copy(currentPower = averagePower(prefs.guidancePowerSeconds))
                } else if (e == null) {
                    publishIdle(prefs)
                }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        synchronized(this) { endRide() }
    }

    private fun newRide(prefs: Prefs) {
        val sig = prefs.signature ?: Prefs.DEFAULT_SIGNATURE
        engine = EngineProvider.factory.create(sig).also { it.setDay(prefs.targets ?: Xss()) }
        rideSeconds = 0
        recent.clear()
        Timber.i("new ride: engine=${engine?.name} sig=$sig targets=${prefs.targets}")
    }

    /** Mean of the last [seconds] 1 Hz samples; null when off (0) or no samples yet. */
    private fun averagePower(seconds: Int): Double? {
        if (seconds <= 0 || recent.isEmpty()) return null
        return recent.takeLast(seconds).average()
    }

    private fun endRide() {
        // Keep the last numbers on screen after the ride; free the engine.
        engine?.close()
        engine = null
    }

    private fun publishIdle(prefs: Prefs) {
        // Before a ride: show today's targets with nothing filled yet. After a ride, keep the result.
        if (_state.value == null || _state.value?.done == Xss()) {
            _state.value = BucketState(prefs.targets ?: Xss(), Xss(), if (prefs.targets == null) "No targets yet" else null)
        }
    }

    /** Fake power for indoor testing: endurance with 3-min surges and 20-s sprints. */
    private fun demoWatts(t: Long, prefs: Prefs): Double {
        val ftp = (prefs.signature ?: Prefs.DEFAULT_SIGNATURE).ftp
        return when {
            t % 600 in 300..330 -> ftp * 2.2
            t % 300 in 120..300 -> ftp * 1.1
            else -> ftp * (0.65 + 0.05 * sin(2 * PI * t / 60.0))
        }
    }
}
