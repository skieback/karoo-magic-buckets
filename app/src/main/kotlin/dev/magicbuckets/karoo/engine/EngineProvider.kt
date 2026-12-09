package dev.magicbuckets.karoo.engine

/** Picks the engine. Swap in the real Xert engine here when it is available. */
object EngineProvider {
    var factory: BucketEngineFactory = BucketEngineFactory { sig -> StandInEngine(sig) }
}
