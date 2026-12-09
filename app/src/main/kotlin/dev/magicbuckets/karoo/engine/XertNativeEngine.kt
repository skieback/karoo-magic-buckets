package dev.magicbuckets.karoo.engine

/**
 * Placeholder for Xert's real engine (libxertengine.so via a small JNI bridge).
 *
 * Xert only serves the native library + licence to apps it has enabled. Once enabled:
 *  1. Add libxertengine.a + xert_engine.h under app/src/main/cpp and a CMakeLists.txt
 *     (Xert's sdk.md has a full CMake file and JNI bridge example).
 *  2. At app start: GET /oauth/v2/sdk/licence with the rider's token, pass it to xert_licence_set().
 *     It works offline for 30 days; renew when a week or less is left.
 *  3. Implement this class with: xert_engine_create(pp, ftp, hie), setDay/setTargets,
 *     xert_engine_push(engine, seconds, watts), xert_engine_metrics (xss low/high/peak),
 *     xert_engine_magic_buckets, xert_engine_destroy.
 *  4. Return it from [EngineProvider] instead of [StandInEngine].
 */
object XertNativeEngine {
    /** True once the JNI bridge is built in and the licence is accepted. */
    fun isAvailable(): Boolean = false
}
