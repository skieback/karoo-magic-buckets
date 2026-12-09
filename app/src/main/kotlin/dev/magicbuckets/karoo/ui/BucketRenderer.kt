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
import kotlin.math.max
import kotlin.math.min

/**
 * Draws the full-width Magic Buckets field: a "MAGIC BUCKETS" title and three rounded tiles
 * (Low / High / Peak) that fill from the bottom. Target on top, done-this-ride below,
 * label in the middle, replaced by a check mark once the bucket is full.
 */
class BucketRenderer(context: Context) {
    private val low = ContextCompat.getColor(context, R.color.xert_low)
    private val high = ContextCompat.getColor(context, R.color.xert_high)
    private val peak = ContextCompat.getColor(context, R.color.xert_peak)
    private val empty = ContextCompat.getColor(context, R.color.tile_empty)
    private val titleGrey = ContextCompat.getColor(context, R.color.title_grey)

    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = bold }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    private data class Tile(val label: String, val color: Int, val ink: Int, val target: Double, val done: Double)

    fun render(state: BucketState, width: Int, height: Int): Bitmap {
        val w = max(width, 60)
        val h = max(height, 30)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)

        val pad = h * 0.04f
        val showTitle = h >= 90
        val titleH = if (showTitle) h * 0.17f else 0f
        if (showTitle) {
            text.textAlign = Paint.Align.LEFT
            text.textSize = titleH * 0.85f
            text.color = titleGrey
            c.drawText("MAGIC BUCKETS", pad * 2, titleH * 0.85f, text)
            state.note?.let {
                text.textAlign = Paint.Align.RIGHT
                text.textSize = titleH * 0.6f
                c.drawText(it, w - pad * 2, titleH * 0.8f, text)
            }
            text.textAlign = Paint.Align.CENTER
        }

        val tiles = listOf(
            Tile("LOW", low, Color.WHITE, state.targets.low, state.done.low),
            Tile("HIGH", high, Color.BLACK, state.targets.high, state.done.high),
            Tile("PEAK", peak, Color.WHITE, state.targets.peak, state.done.peak),
        )
        val gap = w * 0.015f
        val top = titleH + pad
        val bottom = h - pad
        val tileW = (w - 2 * pad - 2 * gap) / 3f
        tiles.forEachIndexed { i, t ->
            val left = pad + i * (tileW + gap)
            drawTile(c, t, RectF(left, top, left + tileW, bottom))
        }
        return bmp
    }

    private fun drawTile(c: Canvas, t: Tile, r: RectF) {
        val th = r.height()
        val radius = min(th, r.width()) * 0.14f
        val shape = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }
        val complete = t.done >= t.target && (t.target > 0 || t.done > 0)
        val frac = when {
            complete -> 1f
            t.target <= 0 -> 0f
            else -> (t.done / t.target).toFloat().coerceIn(0f, 1f)
        }
        val fillTop = r.bottom - th * frac

        c.save()
        c.clipPath(shape)
        fill.color = empty
        c.drawRect(r, fill)
        fill.color = t.color
        c.drawRect(r.left, fillTop, r.right, r.bottom, fill)
        c.restore()

        // Text: ink colour over the fill, white over the empty part.
        val cx = r.centerX()
        val big = th * 0.30f
        val small = th * 0.14f
        val draw: (Int) -> Unit = { colour ->
            text.color = colour
            text.textSize = big
            c.drawText(fmt(t.target), cx, r.top + th * 0.33f, text)
            c.drawText(fmt(t.done), cx, r.top + th * 0.92f, text)
            if (!complete) {
                text.textSize = small
                c.drawText(t.label, cx, r.top + th * 0.585f, text)
            }
        }
        c.save(); c.clipRect(r.left, r.top, r.right, fillTop); draw(Color.WHITE); c.restore()
        c.save(); c.clipRect(r.left, fillTop, r.right, r.bottom); draw(t.ink); c.restore()

        if (complete) drawCheck(c, cx, r.top + th * 0.535f, th * 0.115f)
    }

    private fun drawCheck(c: Canvas, cx: Float, cy: Float, rad: Float) {
        fill.style = Paint.Style.FILL
        fill.color = Color.WHITE
        c.drawCircle(cx, cy, rad, fill)
        fill.color = Color.BLACK
        fill.style = Paint.Style.STROKE
        fill.strokeWidth = rad * 0.28f
        fill.strokeCap = Paint.Cap.ROUND
        fill.strokeJoin = Paint.Join.ROUND
        val p = Path().apply {
            moveTo(cx - rad * 0.45f, cy + rad * 0.02f)
            lineTo(cx - rad * 0.12f, cy + rad * 0.35f)
            lineTo(cx + rad * 0.48f, cy - rad * 0.32f)
        }
        c.drawPath(p, fill)
        fill.style = Paint.Style.FILL
    }

    private fun fmt(v: Double) = "%.1f".format(v)
}
