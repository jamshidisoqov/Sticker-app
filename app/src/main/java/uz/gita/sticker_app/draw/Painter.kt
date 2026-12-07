package uz.gita.sticker_app.draw

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Draws papers and strokes. Shared by the live canvas, thumbnails and the exported PNG. */
object Painter {
    fun paperColor(p: Paper) = when (p) {
        Paper.Dark -> Color.rgb(24, 24, 30)
        Paper.Cream -> Color.rgb(250, 244, 230)
        else -> Color.WHITE
    }

    fun paper(c: Canvas, p: Paper, photo: Bitmap?, w: Float, h: Float) {
        c.drawColor(paperColor(p))
        if (p == Paper.Photo && photo != null) {
            // Centre-crop the photo to fill the canvas.
            val s = maxOf(w / photo.width, h / photo.height)
            val dw = photo.width * s; val dh = photo.height * s
            c.drawBitmap(photo, null, RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 37, 99, 235); strokeWidth = w / 900f }
        val step = w / 18f
        when (p) {
            Paper.Grid -> {
                var x = step; while (x < w) { c.drawLine(x, 0f, x, h, line); x += step }
                var y = step; while (y < h) { c.drawLine(0f, y, w, y, line); y += step }
            }
            Paper.Dots -> {
                line.color = Color.argb(70, 31, 41, 55)
                var y = step; while (y < h) { var x = step; while (x < w) { c.drawCircle(x, y, w / 400f, line); x += step }; y += step }
            }
            Paper.Lined -> {
                var y = step * 2; while (y < h) { c.drawLine(0f, y, w, y, line); y += step }
                c.drawLine(step * 2, 0f, step * 2, h, Paint(line).apply { color = Color.argb(90, 239, 68, 68) })
            }
            else -> {}
        }
    }

    /** Strokes go on their own transparent layer so the eraser reveals the paper underneath. */
    fun strokes(c: Canvas, strokes: List<Stroke>, scale: Float) {
        strokes.forEach { stroke(c, it, scale) }
    }

    fun stroke(c: Canvas, s: Stroke, scale: Float) {
        if (s.xs.isEmpty()) return
        val cx = Drawing.W / 2; val cy = Drawing.H / 2
        val copies = s.symmetry.coerceAtLeast(1)
        for (k in 0 until copies) {
            c.save()
            c.scale(scale, scale)
            if (copies == 2) { if (k == 1) c.scale(-1f, 1f, cx, cy) } else c.rotate(360f / copies * k, cx, cy)
            single(c, s)
            c.restore()
        }
    }

    private fun base(s: Stroke) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        color = s.color; strokeWidth = s.width
    }

    private fun path(s: Stroke): Path = Path().apply {
        moveTo(s.xs[0], s.ys[0])
        if (s.xs.size == 1) { lineTo(s.xs[0] + 0.1f, s.ys[0]); return@apply }
        // Smooth with midpoints for a natural ink line.
        for (i in 1 until s.xs.size) {
            val mx = (s.xs[i - 1] + s.xs[i]) / 2; val my = (s.ys[i - 1] + s.ys[i]) / 2
            quadTo(s.xs[i - 1], s.ys[i - 1], mx, my)
        }
        lineTo(s.xs.last(), s.ys.last())
    }

    private fun single(c: Canvas, s: Stroke) {
        when (s.tool) {
            Tool.Pen -> c.drawPath(path(s), base(s))
            Tool.Marker -> c.drawPath(path(s), base(s).apply { alpha = 110; strokeCap = Paint.Cap.SQUARE })
            Tool.Neon -> {
                c.drawPath(path(s), base(s).apply { maskFilter = BlurMaskFilter(s.width * 1.2f, BlurMaskFilter.Blur.NORMAL); strokeWidth = s.width * 1.6f })
                c.drawPath(path(s), base(s).apply { color = Color.WHITE; strokeWidth = s.width * 0.45f })
            }
            Tool.Eraser -> c.drawPath(path(s), base(s).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
            Tool.Spray -> {
                val r = Random(s.seed)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = s.color }
                val dots = (s.width / 2).toInt().coerceIn(6, 40)
                for (i in s.xs.indices) repeat(dots) {
                    val a = r.nextFloat() * 6.2832f; val d = r.nextFloat() * s.width * 1.2f
                    c.drawCircle(s.xs[i] + cos(a) * d, s.ys[i] + sin(a) * d, s.width / 30f + 1f, p)
                }
            }
            else -> shape(c, s)
        }
    }

    private fun shape(c: Canvas, s: Stroke) {
        val x0 = s.xs.first(); val y0 = s.ys.first(); val x1 = s.xs.last(); val y1 = s.ys.last()
        val p = base(s)
        when (s.tool) {
            Tool.Line -> c.drawLine(x0, y0, x1, y1, p)
            Tool.Arrow -> {
                c.drawLine(x0, y0, x1, y1, p)
                val a = atan2(y1 - y0, x1 - x0); val l = s.width * 4 + 24
                c.drawLine(x1, y1, x1 - l * cos(a - 0.5f), y1 - l * sin(a - 0.5f), p)
                c.drawLine(x1, y1, x1 - l * cos(a + 0.5f), y1 - l * sin(a + 0.5f), p)
            }
            Tool.Rect -> c.drawRoundRect(RectF(minOf(x0, x1), minOf(y0, y1), maxOf(x0, x1), maxOf(y0, y1)), s.width, s.width, p)
            Tool.Oval -> c.drawOval(RectF(minOf(x0, x1), minOf(y0, y1), maxOf(x0, x1), maxOf(y0, y1)), p)
            else -> {}
        }
    }

    /** Full picture at [w] pixels wide: paper plus strokes. */
    fun render(d: Drawing, photo: Bitmap?, w: Int): Bitmap {
        val h = (w * Drawing.H / Drawing.W).toInt()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        paper(c, d.paper, photo, w.toFloat(), h.toFloat())
        val ink = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        strokes(Canvas(ink), d.strokes, w / Drawing.W)
        c.drawBitmap(ink, null, Rect(0, 0, w, h), null)
        ink.recycle()
        return out
    }
}
