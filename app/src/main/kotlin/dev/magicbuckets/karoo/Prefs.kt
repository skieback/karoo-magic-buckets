package dev.magicbuckets.karoo

import android.content.Context
import dev.magicbuckets.karoo.engine.Signature
import dev.magicbuckets.karoo.engine.Xss

/** Small settings + token store. Private to this app. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("magic_buckets", Context.MODE_PRIVATE)

    var accessToken: String?
        get() = sp.getString("access_token", null)
        set(v) = sp.edit().putString("access_token", v).apply()
    var refreshToken: String?
        get() = sp.getString("refresh_token", null)
        set(v) = sp.edit().putString("refresh_token", v).apply()
    var tokenExpiresAt: Long
        get() = sp.getLong("token_expires_at", 0L)
        set(v) = sp.edit().putLong("token_expires_at", v).apply()

    val signedIn: Boolean get() = refreshToken != null || accessToken != null

    fun signOut() = sp.edit()
        .remove("access_token").remove("refresh_token").remove("token_expires_at")
        .apply()

    var signature: Signature?
        get() = if (!sp.contains("sig_ftp")) null else Signature(
            ftp = sp.getFloat("sig_ftp", 0f).toDouble(),
            ltp = sp.getFloat("sig_ltp", 0f).toDouble(),
            hie = sp.getFloat("sig_hie", 0f).toDouble(),
            pp = sp.getFloat("sig_pp", 0f).toDouble(),
        )
        set(v) {
            val e = sp.edit()
            if (v == null) {
                e.remove("sig_ftp").remove("sig_ltp").remove("sig_hie").remove("sig_pp")
            } else {
                e.putFloat("sig_ftp", v.ftp.toFloat()).putFloat("sig_ltp", v.ltp.toFloat())
                    .putFloat("sig_hie", v.hie.toFloat()).putFloat("sig_pp", v.pp.toFloat())
            }
            e.apply()
        }

    /** Remaining Low/High/Peak XSS for today, from Xert or typed in by hand. */
    var targets: Xss?
        get() = if (!sp.contains("t_low")) null else Xss(
            sp.getFloat("t_low", 0f).toDouble(),
            sp.getFloat("t_high", 0f).toDouble(),
            sp.getFloat("t_peak", 0f).toDouble(),
        )
        set(v) {
            val e = sp.edit()
            if (v == null) {
                e.remove("t_low").remove("t_high").remove("t_peak")
            } else {
                e.putFloat("t_low", v.low.toFloat()).putFloat("t_high", v.high.toFloat())
                    .putFloat("t_peak", v.peak.toFloat())
            }
            e.apply()
        }

    /** Where the targets came from and when, for the status line. */
    var targetsSource: String?
        get() = sp.getString("targets_source", null)
        set(v) = sp.edit().putString("targets_source", v).apply()

    /** Xert engine licence (from /oauth/v2/sdk/licence); works offline for ~30 days. */
    var xertLicence: String?
        get() = sp.getString("xert_licence", null)
        set(v) = sp.edit().putString("xert_licence", v).apply()

    /** Current power shown under the guidance target: seconds to average, 1 = instant, 0 = off. Default 3 s. */
    var guidancePowerSeconds: Int
        get() = sp.getInt("guidance_power_seconds", 3)
        set(v) = sp.edit().putInt("guidance_power_seconds", v).apply()

    /** Local date (yyyy-MM-dd) the targets were last synced from Xert. */
    var targetsDate: String?
        get() = sp.getString("targets_date", null)
        set(v) = sp.edit().putString("targets_date", v).apply()

    val targetsAreToday: Boolean get() = targetsDate == today()

    /** Simulated power so the field can be tried indoors without a power meter. */
    var demoMode: Boolean
        get() = sp.getBoolean("demo_mode", false)
        set(v) = sp.edit().putBoolean("demo_mode", v).apply()

    companion object {
        fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

        /** Used until a real signature is fetched from Xert. */
        val DEFAULT_SIGNATURE = Signature(ftp = 250.0, ltp = 190.0, hie = 20.0, pp = 900.0)
    }
}
