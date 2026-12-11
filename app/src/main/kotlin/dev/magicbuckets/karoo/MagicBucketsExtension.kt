package dev.magicbuckets.karoo

import dev.magicbuckets.karoo.engine.XertNative
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.KarooExtension
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber

class MagicBucketsExtension : KarooExtension("magic-buckets", BuildConfig.VERSION_NAME) {
    private val karoo by lazy { KarooSystemService(this) }
    private val prefs by lazy { Prefs(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val types by lazy { listOf(MagicBucketsDataType(extension), GuidanceDataType(extension)) }

    override fun onCreate() {
        super.onCreate()
        // Set the saved engine licence before any engine is created; works offline.
        XertNative.applyLicence(prefs.xertLicence)
        karoo.connect { connected ->
            Timber.i("karoo connected=$connected")
            if (!connected) return@connect
            val sync = TargetSync(karoo, prefs)
            RideSession.start(scope, karoo, prefs, sync)
            // Refresh today's targets when the extension starts, then every 30 min while idle
            // whenever the saved targets aren't from today (Karoo left on overnight).
            scope.launch {
                sync.sync()
                while (isActive) {
                    delay(30 * 60 * 1000L)
                    if (!prefs.targetsAreToday && prefs.signedIn && !RideSession.riding) sync.sync()
                }
            }
        }
    }

    override fun onDestroy() {
        RideSession.stop()
        scope.cancel()
        karoo.disconnect()
        super.onDestroy()
    }
}
