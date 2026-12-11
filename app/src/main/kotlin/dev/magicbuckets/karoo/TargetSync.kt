package dev.magicbuckets.karoo

import dev.magicbuckets.karoo.engine.Xss
import dev.magicbuckets.karoo.xert.XertApi
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.SystemNotification
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/**
 * Pulls today's targets from Xert and tells the rider with a Karoo notification (Control Center):
 * updated, failed (with a Sync button that opens the app), or not signed in.
 */
class TargetSync(private val karoo: KarooSystemService, private val prefs: Prefs) {
    private val lock = Mutex()

    /** Returns the new targets, or null if the sync didn't happen or failed. */
    suspend fun sync(): Xss? = lock.withLock {
        if (!prefs.signedIn) {
            notify(
                "Sign in to Xert for live targets",
                "Open Magic Buckets on Wi-Fi and tap Sign in.",
                SystemNotification.Style.SETUP, "Sign in",
            )
            return null
        }
        return runCatching { XertApi(karoo, prefs).sync() }.fold(
            onSuccess = {
                val t = prefs.targets ?: Xss()
                Timber.i("Xert sync: $it")
                notify("Xert targets updated", "Low %.1f · High %.1f · Peak %.1f".format(t.low, t.high, t.peak), SystemNotification.Style.UPDATE)
                t
            },
            onFailure = {
                Timber.w(it, "Xert sync failed")
                val using = prefs.targetsSource?.let { s -> "Using targets from $s. " } ?: "No targets saved. "
                notify("Couldn't update Xert targets", using + "Open Magic Buckets to sync.", SystemNotification.Style.ERROR, "Sync")
                null
            },
        )
    }

    private fun notify(message: String, sub: String, style: SystemNotification.Style, action: String? = null) {
        karoo.dispatch(
            SystemNotification(
                id = "xert-targets",
                message = message,
                subText = sub,
                header = "Magic Buckets",
                style = style,
                action = action,
                actionIntent = if (action != null) MAIN_ACTION else null,
            ),
        )
    }

    companion object {
        const val MAIN_ACTION = "dev.magicbuckets.karoo.MAIN"
    }
}
