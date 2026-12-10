// JNI bridge: dev.magicbuckets.karoo.engine.XertNative <-> xert_engine.h
#include <jni.h>
#include <stdint.h>
#include <stdio.h>
#include "xert_engine.h"

#define FN(name) Java_dev_magicbuckets_karoo_engine_XertNative_##name
#define ENG(h) ((XertEngine *)(intptr_t)(h))

JNIEXPORT jstring JNICALL FN(version)(JNIEnv *env, jobject self) {
    return (*env)->NewStringUTF(env, xert_engine_version());
}

JNIEXPORT jint JNICALL FN(setLicence)(JNIEnv *env, jobject self, jstring licence) {
    const char *s = (*env)->GetStringUTFChars(env, licence, NULL);
    if (!s) return 0;
    int r = xert_licence_set(s);
    (*env)->ReleaseStringUTFChars(env, licence, s);
    return r;
}

JNIEXPORT jint JNICALL FN(licenceStatus)(JNIEnv *env, jobject self) { return xert_licence_status(); }

JNIEXPORT jdouble JNICALL FN(licenceExpires)(JNIEnv *env, jobject self) { return xert_licence_expires(); }

JNIEXPORT jlong JNICALL FN(create)(JNIEnv *env, jobject self, jdouble pp, jdouble tp, jdouble hieKj) {
    return (jlong)(intptr_t)xert_engine_create(pp, tp, hieKj);
}

JNIEXPORT void JNICALL FN(destroy)(JNIEnv *env, jobject self, jlong h) {
    if (h) xert_engine_destroy(ENG(h));
}

JNIEXPORT jint JNICALL FN(push)(JNIEnv *env, jobject self, jlong h, jdouble t, jdouble watts) {
    return xert_engine_push(ENG(h), t, watts);
}

JNIEXPORT void JNICALL FN(setLtp)(JNIEnv *env, jobject self, jlong h, jdouble watts) {
    xert_engine_set_ltp(ENG(h), watts);
}

JNIEXPORT void JNICALL FN(setTargets)(JNIEnv *env, jobject self, jlong h, jdouble low, jdouble high, jdouble peak) {
    xert_engine_set_targets(ENG(h), low, high, peak, 0);
}

/* out = [xss_low, xss_high, xss_peak, mpa, power] */
JNIEXPORT void JNICALL FN(metrics)(JNIEnv *env, jobject self, jlong h, jdoubleArray out) {
    XertMetrics m;
    xert_engine_metrics(ENG(h), &m);
    jdouble v[5] = {m.xss_low, m.xss_high, m.xss_peak, m.mpa, m.power};
    (*env)->SetDoubleArrayRegion(env, out, 0, 5, v);
}

/* Magic Buckets state name (START, WARMUP, ..., FINISHED, ENDURANCE) or null before targets are set. */
JNIEXPORT jstring JNICALL FN(bucketState)(JNIEnv *env, jobject self, jlong h) {
    XertMagicBuckets mb;
    if (!xert_engine_magic_buckets(ENG(h), &mb) || !mb.state) return NULL;
    return (*env)->NewStringUTF(env, mb.state);
}

/* Fills out[16] with the XertMagicBuckets numbers; returns "STATE|TIMER_LABEL", or null before targets are set.
   Order: target, interval_power, recovery_power, endurance_power, challenge_level, challenge_target, recover_to,
   intervals_done, intervals_total, interval_duration, recovery_time_left, time_left, state_time, intervals_left,
   timer_value */
JNIEXPORT jstring JNICALL FN(magicBuckets)(JNIEnv *env, jobject self, jlong h, jdoubleArray out) {
    XertMagicBuckets mb;
    if (!xert_engine_magic_buckets(ENG(h), &mb) || !mb.state) return NULL;
    jdouble v[15] = {mb.target, mb.interval_power, mb.recovery_power, mb.endurance_power, mb.challenge_level,
                     mb.challenge_target, mb.recover_to, mb.intervals_done, mb.intervals_total, mb.interval_duration,
                     mb.recovery_time_left, mb.time_left, mb.state_time, mb.intervals_left, mb.timer_value};
    (*env)->SetDoubleArrayRegion(env, out, 0, 15, v);
    char buf[64];
    snprintf(buf, sizeof buf, "%s|%s", mb.state, mb.timer_label ? mb.timer_label : "");
    return (*env)->NewStringUTF(env, buf);
}
