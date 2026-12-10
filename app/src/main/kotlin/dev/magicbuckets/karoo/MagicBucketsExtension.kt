package dev.magicbuckets.karoo

import dev.magicbuckets.karoo.engine.XertNative
import dev.magicbuckets.karoo.xert.XertApi
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.KarooExtension
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
            RideSession.start(scope, karoo, prefs)
            // Refresh today's targets when the extension starts (before the ride).
            if (prefs.signedIn) {
                scope.launch {
                    runCatching { XertApi(karoo, prefs).sync() }
                        .onSuccess { Timber.i("Xert sync: $it") }
                        .onFailure { Timber.w(it, "Xert sync failed; using cached targets") }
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
