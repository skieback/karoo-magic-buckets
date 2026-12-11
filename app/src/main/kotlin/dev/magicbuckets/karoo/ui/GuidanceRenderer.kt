package dev.magicbuckets.karoo.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import dev.magicbuckets.karoo.R
import dev.magicbuckets.karoo.engine.BucketState
import dev.magicbuckets.karoo.engine.Guidance
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The full-width "XMB GUIDANCE" field: three tiles in the same style as the buckets field.
 *  1. What to do now (INTERVAL red, RECOVERY/ENDURANCE blue, READY yellow, others grey) + challenge level bar.
 *  2. Target watts, with current power under it (optional).
 *  3. Timer (fills as it runs) + interval count, or Low XSS left on an endurance day.
 */
class GuidanceRenderer(context: Context) {
    private val low = ContextCompat.getColor(context, R.color.xert_low)
    private val high = ContextCompat.getColor(context, R.color.xert_high)
    private val peak = ContextCompat.getColor(context, R.color.xert_peak)
    private val empty = ContextCompat.getColor(context, R.color.tile_empty)
    private val grey = ContextCompat.getColor(context, R.color.title_grey)
    private val lowDark = Color.rgb(0x14, 0x33, 0x5E)
    private val peakDark = Color.rgb(0x5A, 0x16, 0x17)

    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    /** What the three tiles show; built from the engine state so it can be unit-tested apart from drawing. */
    data class View(
        val title: String,
        val right: String,
        val state: String,
        val sub: String,
        val stateColour: Kind,
        val challenge: Double?,
        val recoverTo: Double?,
        val targetLabel: String,
        val target: String,
        val now: String?,
        val nowOff: Int, // -1 under target, 0 ok, +1 over
        val timerLabel: String,
        val timer: String,
        val timerFill: Float,
        val timerColour: Kind,
        val foot: String,
        /** Endurance-day layout: one wide time-left bar filling left to right + small target tile. */
        val endurance: Boolean = false,
    )

    enum class Kind { WORK, REST, READY, NEUTRAL }

    fun render(state: BucketState, width: Int, height: Int): Bitmap = draw(describe(state), width, height)

    fun draw(v: View, width: Int, height: Int): Bitmap {
        val w = max(width, 60)
        val h = max(height, 30)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        val pad = h * 0.04f
        val showTitle = h >= 90
        val titleH = if (showTitle) h * 0.17f else 0f
        if (showTitle) {
            text.color = grey
            text.textAlign = Paint.Align.LEFT
            text.textSize = titleH * 0.85f
            c.drawText(v.title, pad * 2, titleH * 0.85f, text)
            text.textAlign = Paint.Align.RIGHT
            text.textSize = titleH * 0.6f
            c.drawText(v.right, w - pad * 2, titleH * 0.8f, text)
            text.textAlign = Paint.Align.CENTER
        }
        val gap = w * 0.015f
        val top = titleH + pad
        val bottom = h - pad
        if (v.endurance) {
            val usable = w - 2 * pad - gap
            val big = usable * 0.68f
            enduranceBar(c, RectF(pad, top, pad + big, bottom), v)
            targetTile(c, RectF(pad + big + gap, top, w - pad, bottom), v, compact = true)
            return bmp
        }
        val tw = (w - 2 * pad - 2 * gap) / 3f
        val r = List(3) { i -> RectF(pad + i * (tw + gap), top, pad + i * (tw + gap) + tw, bottom) }
        stateTile(c, r[0], v)
        targetTile(c, r[1], v)
        timerTile(c, r[2], v)
        return bmp
    }

    private fun tileBg(c: Canvas, r: RectF, bg: Int, fillColour: Int? = null, frac: Float = 0f, horizontal: Boolean = false) {
        val radius = min(r.height(), r.width()) * 0.14f
        val shape = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }
        c.save()
        c.clipPath(shape)
        fill.color = bg
        c.drawRect(r, fill)
        if (fillColour != null && frac > 0f) {
            fill.color = fillColour
            val f = frac.coerceIn(0f, 1f)
            if (horizontal) {
                c.drawRect(r.left, r.top, r.left + r.width() * f, r.bottom, fill)
            } else {
                c.drawRect(r.left, r.bottom - r.height() * f, r.right, r.bottom, fill)
            }
        }
        c.restore()
    }

    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, colour: Int, maxW: Float) {
        text.color = colour
        text.textSize = size
        val m = text.measureText(s)
        if (m > maxW) text.textSize = size * maxW / m
        c.drawText(s, x, y, text)
    }

    private fun stateTile(c: Canvas, r: RectF, v: View) {
        val bg = when (v.stateColour) {
            Kind.WORK -> peak
            Kind.REST -> low
            Kind.READY -> high
            Kind.NEUTRAL -> empty
        }
        val ink = if (v.stateColour == Kind.READY) Color.BLACK else Color.WHITE
        tileBg(c, r, bg)
        val th = r.height()
        val cx = r.centerX()
        val maxW = r.width() * 0.9f
        label(c, v.state, cx, r.top + th * 0.30f, th * 0.20f, ink, maxW)
        label(c, v.sub, cx, r.top + th * 0.53f, th * 0.12f, ink, maxW)
        val cl = v.challenge ?: return
        val x0 = r.left + r.width() * 0.10f
        val x1 = r.right - r.width() * 0.10f
        val gy = r.top + th * 0.70f
        val gh = th * 0.07f
        fill.color = if (ink == Color.WHITE) Color.BLACK else Color.argb(90, 0, 0, 0)
        c.drawRoundRect(x0, gy, x1, gy + gh, gh / 2, gh / 2, fill)
        fill.color = ink
        val cx1 = x0 + (x1 - x0) * (cl / 10.0).toFloat().coerceIn(0f, 1f)
        if (cx1 > x0) c.drawRoundRect(x0, gy, max(cx1, x0 + gh), gy + gh, gh / 2, gh / 2, fill)
        var clText = "CL %.1f".format(cl)
        v.recoverTo?.let { rt ->
            val x = x0 + (x1 - x0) * (rt / 10.0).toFloat().coerceIn(0f, 1f)
            fill.strokeWidth = gh * 0.35f
            c.drawLine(x, gy - gh * 0.6f, x, gy + gh * 1.6f, fill)
            clText += "  ›  ${rt.roundToInt()}"
        }
        label(c, clText, cx, r.top + th * 0.93f, th * 0.11f, ink, maxW)
    }

    private fun enduranceBar(c: Canvas, r: RectF, v: View) {
        tileBg(c, r, lowDark, low, v.timerFill, horizontal = true)
        val th = r.height()
        val cx = r.centerX()
        val maxW = r.width() * 0.92f
        label(c, v.timerLabel, cx, r.top + th * 0.22f, th * 0.11f, Color.WHITE, maxW)
        label(c, v.timer, cx, r.top + th * 0.70f, th * 0.50f, Color.WHITE, maxW)
        label(c, v.sub, cx, r.top + th * 0.92f, th * 0.12f, Color.WHITE, maxW)
    }

    private fun targetTile(c: Canvas, r: RectF, v: View, compact: Boolean = false) {
        tileBg(c, r, empty)
        val th = r.height()
        val cx = r.centerX()
        val maxW = r.width() * 0.9f
        label(c, v.targetLabel, cx, r.top + th * 0.22f, th * 0.11f, grey, maxW)
        if (compact) {
            // Endurance: the target barely changes, so keep it modest.
            val y = if (v.now == null) r.top + th * 0.66f else r.top + th * 0.55f
            label(c, if (v.target == "—") "—" else "${v.target} W", cx, y, th * 0.22f, Color.WHITE, maxW)
            v.now?.let { label(c, it, cx, r.top + th * 0.85f, th * 0.15f, if (v.nowOff == 0) Color.WHITE else if (v.nowOff < 0) high else peak, maxW) }
            return
        }
        // With current power off, centre the target in the space below the label.
        val y = if (v.now == null) r.top + th * 0.70f else r.top + th * 0.58f
        label(c, v.target, cx, y, th * 0.36f, Color.WHITE, r.width() * 0.62f)
        if (v.target != "—") label(c, "W", cx + r.width() * 0.36f, y, th * 0.12f, grey, maxW)
        v.now?.let {
            val col = when (v.nowOff) {
                -1 -> high
                1 -> peak
                else -> Color.WHITE
            }
            label(c, it, cx, r.top + th * 0.88f, th * 0.15f, col, maxW)
        }
    }

    private fun timerTile(c: Canvas, r: RectF, v: View) {
        val fc = when (v.timerColour) {
            Kind.WORK -> peakDark
            Kind.REST -> lowDark
            else -> null
        }
        tileBg(c, r, empty, fc, v.timerFill)
        val th = r.height()
        val cx = r.centerX()
        val maxW = r.width() * 0.9f
        label(c, v.timerLabel, cx, r.top + th * 0.22f, th * 0.11f, grey, maxW)
        label(c, v.timer, cx, r.top + th * 0.58f, th * 0.36f, Color.WHITE, maxW)
        label(c, v.foot, cx, r.top + th * 0.88f, th * 0.15f, Color.WHITE, maxW)
    }

    companion object {
        private fun Double.ok() = !isNaN() && !isInfinite()

        fun clock(sec: Double): String {
            if (!sec.ok()) return "—"
            val s = max(0, sec.roundToInt())
            return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
        }

        private fun watts(p: Double) = if (p.ok() && p > 0) p.roundToInt().toString() else "—"

        /** Turns engine state into what each tile shows. */
        fun describe(state: BucketState): View {
            val g: Guidance = state.guidance ?: return View(
                title = "XMB GUIDANCE",
                right = "",
                state = "XMB",
                sub = if (state.note == null) "starts with your ride" else state.note,
                stateColour = Kind.NEUTRAL,
                challenge = null,
                recoverTo = null,
                targetLabel = "TARGET",
                target = "—",
                now = state.currentPower?.let { "now ${it.roundToInt()}" },
                nowOff = 0,
                timerLabel = "TIME LEFT",
                timer = "—",
                timerFill = 0f,
                timerColour = Kind.NEUTRAL,
                foot = "",
            )
            if (g.state == "ENDURANCE") return enduranceView(state, g)
            val done = g.intervalsDone.takeIf { it.ok() }?.roundToInt() ?: 0
            val total = g.intervalsTotal.takeIf { it.ok() && it > 0 }?.roundToInt()
            val count = if (total != null) "Int $done / $total" else "Int $done"
            val endurance = g.state == "ENDURANCE"

            val (kind, sub) = when (g.state) {
                "INTERVAL" -> Kind.WORK to "hold it"
                "RECOVERY" -> Kind.REST to "spin down"
                "READY" -> Kind.READY to "go when ready"
                "ENDURANCE" -> Kind.REST to "steady, all Low"
                "WARMUP" -> Kind.NEUTRAL to "ride easy"
                "EASY" -> Kind.NEUTRAL to "ride easy"
                "COOLDOWN" -> Kind.NEUTRAL to "cool down"
                "FINISHED" -> Kind.NEUTRAL to "buckets done"
                else -> Kind.NEUTRAL to "start riding"
            }
            val (tLabel, tWatts) = when (g.state) {
                "INTERVAL" -> "INTERVAL PWR" to g.target
                "RECOVERY" -> "RECOVERY PWR" to g.target
                "ENDURANCE" -> "ENDURANCE PWR" to g.target
                "READY" -> "NEXT INTERVAL" to (if (g.intervalPower.ok()) g.intervalPower else g.target)
                else -> "TARGET" to g.target
            }
            val now = state.currentPower
            val judge = g.state in setOf("INTERVAL", "RECOVERY", "ENDURANCE") && now != null && tWatts.ok() && tWatts > 0
            val off = if (!judge) 0 else {
                val diff = now!! - tWatts
                if (abs(diff) <= tWatts * 0.05) 0 else if (diff < 0) -1 else 1
            }

            val lowLeft = max(0.0, state.targets.low - state.done.low)
            val timerLabel: String
            val timer: String
            val timerFill: Float
            val foot: String
            when {
                endurance -> {
                    timerLabel = "LOW XSS LEFT"
                    timer = "%.1f".format(lowLeft)
                    timerFill = if (state.targets.low > 0) (state.done.low / state.targets.low).toFloat() else 0f
                    foot = "of %.1f".format(state.targets.low)
                }
                g.state == "INTERVAL" -> {
                    timerLabel = g.timerLabel.ifBlank { "INT TIME" }
                    timer = timerText(g)
                    timerFill = if (g.intervalDuration.ok() && g.intervalDuration > 0) (g.stateTime / g.intervalDuration).toFloat() else 0f
                    foot = "Int ${done + 1}" + (total?.let { " / $it" } ?: "")
                }
                g.state == "RECOVERY" -> {
                    timerLabel = g.timerLabel.ifBlank { "REC DUR" }
                    timer = timerText(g)
                    val whole = g.stateTime + g.recoveryTimeLeft
                    timerFill = if (whole.ok() && whole > 0) (g.stateTime / whole).toFloat() else 0f
                    foot = "next: Int ${done + 1}"
                }
                else -> {
                    timerLabel = g.timerLabel.ifBlank { "ELAPSED" }
                    timer = timerText(g)
                    timerFill = 0f
                    foot = count
                }
            }
            return View(
                title = "XMB GUIDANCE",
                right = if (g.timeLeft.ok()) "Time left ${clock(g.timeLeft)}" else "",
                state = g.state,
                sub = sub,
                stateColour = kind,
                challenge = g.challengeLevel.takeIf { it.ok() },
                recoverTo = g.recoverTo.takeIf { it.ok() && it > 0 && !endurance },
                targetLabel = tLabel,
                target = watts(tWatts),
                now = now?.let { "now ${it.roundToInt()}" + when (off) { -1 -> " ▲"; 1 -> " ▼"; else -> "" } },
                nowOff = off,
                timerLabel = timerLabel,
                timer = timer,
                timerFill = timerFill.coerceIn(0f, 1f),
                timerColour = when (g.state) { "INTERVAL" -> Kind.WORK; "RECOVERY", "ENDURANCE" -> Kind.REST; else -> Kind.NEUTRAL },
                foot = foot,
            )
        }

        private fun enduranceView(state: BucketState, g: Guidance): View {
            val now = state.currentPower
            val t = g.target
            val off = if (now == null || !t.ok() || t <= 0 || abs(now - t) <= t * 0.05) 0 else if (now < t) -1 else 1
            val lowLeft = max(0.0, state.targets.low - state.done.low)
            return View(
                title = "XMB ENDURANCE",
                right = "Low XSS left %.1f".format(lowLeft),
                state = g.state,
                sub = "steady ride · all Low",
                stateColour = Kind.REST,
                challenge = null,
                recoverTo = null,
                targetLabel = "TARGET",
                target = watts(t),
                now = now?.let { "now ${it.roundToInt()}" + when (off) { -1 -> " ▲"; 1 -> " ▼"; else -> "" } },
                nowOff = off,
                timerLabel = "TIME LEFT",
                timer = clock(g.timeLeft),
                timerFill = if (state.targets.low > 0) (state.done.low / state.targets.low).toFloat().coerceIn(0f, 1f) else 0f,
                timerColour = Kind.REST,
                foot = "",
                endurance = true,
            )
        }

        private fun timerText(g: Guidance) =
            if (g.timerLabel == "XSS LEFT") (if (g.timerValue.ok()) "%.1f".format(g.timerValue) else "—") else clock(g.timerValue)
    }
}
