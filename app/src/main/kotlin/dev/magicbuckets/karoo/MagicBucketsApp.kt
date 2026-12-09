package dev.magicbuckets.karoo

import android.app.Application
import timber.log.Timber

class MagicBucketsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Timber.plant(Timber.DebugTree())
    }
}
