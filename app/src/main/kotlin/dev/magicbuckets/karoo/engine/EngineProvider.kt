package dev.magicbuckets.karoo.engine

/** Xert's engine when it's built in and licensed, otherwise the stand-in. */
object EngineProvider {
    var factory: BucketEngineFactory = BucketEngineFactory { sig ->
        XertNativeEngine.createOrNull(sig) ?: StandInEngine(sig)
    }
}
