package com.disciplineisland.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable

/** Growth stages for the "生长图画" picture mode: day 1 seed, 7 sprout, 14 tree, 21 forest. */
object Growth {
    const val SEED = 0
    const val SPROUT = 1
    const val TREE = 2
    const val FOREST = 3

    fun stageForDays(days: Int): Int = when {
        days >= 21 -> FOREST
        days >= 14 -> TREE
        days >= 7 -> SPROUT
        else -> SEED
    }

    fun stageLabel(stage: Int): String = when (stage) {
        SPROUT -> "发芽"
        TREE -> "小树"
        FOREST -> "成林"
        else -> "种子"
    }
}

/** Vector artwork drawn with Canvas so the same code serves the overlay and the Compose previews. */
object IslandArt {
    private fun ink(ink: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(ink), Color.green(ink), Color.blue(ink))

    fun drawPattern(canvas: Canvas, w: Float, h: Float, pattern: Int, ink: Int, density: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (pattern) {
            0 -> { // 斜纹
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2.6f * density
                p.color = ink(ink, 24)
                val step = 15f * density
                var x = -h
                while (x < w) {
                    canvas.drawLine(x, h, x + h, 0f, p)
                    x += step
                }
            }
            1 -> { // 波点
                p.style = Paint.Style.FILL
                p.color = ink(ink, 34)
                val step = 18f * density
                var y = step / 2f
                var row = 0
                while (y < h + step) {
                    var x = step / 2f + if (row % 2 == 0) 0f else step / 2f
                    while (x < w + step) {
                        canvas.drawCircle(x, y, 2.1f * density, p)
                        x += step
                    }
                    y += step * 0.86f
                    row++
                }
            }
            2 -> { // 格纹
                p.style = Paint.Style.STROKE
                p.strokeWidth = 6f * density
                p.color = ink(ink, 13)
                val wide = 44f * density
                var x = 0f
                while (x < w + wide) { canvas.drawLine(x, 0f, x, h, p); x += wide }
                var y = 0f
                while (y < h + wide) { canvas.drawLine(0f, y, w, y, p); y += wide }
                p.strokeWidth = 1.3f * density
                p.color = ink(ink, 26)
                val step = 22f * density
                x = 0f
                while (x < w + step) { canvas.drawLine(x, 0f, x, h, p); x += step }
                y = 0f
                while (y < h + step) { canvas.drawLine(0f, y, w, y, p); y += step }
            }
            3 -> { // 纸纹
                p.style = Paint.Style.STROKE
                p.strokeWidth = 1f * density
                p.color = ink(ink, 18)
                val rnd = java.util.Random(7L)
                val count = ((w * h) / (density * density * 260f)).toInt().coerceIn(24, 160)
                repeat(count) {
                    val x = rnd.nextFloat() * w
                    val y = rnd.nextFloat() * h
                    val len = (4f + rnd.nextFloat() * 7f) * density
                    canvas.drawLine(x, y, x + len, y + (rnd.nextFloat() - 0.5f) * 1.6f * density, p)
                }
            }
            else -> { // 星空
                val rnd = java.util.Random(11L)
                p.style = Paint.Style.FILL
                val count = ((w * h) / (density * density * 900f)).toInt().coerceIn(14, 70)
                repeat(count) {
                    val x = rnd.nextFloat() * w
                    val y = rnd.nextFloat() * h
                    val r = (0.7f + rnd.nextFloat() * 1.4f) * density
                    p.color = ink(ink, 50 + rnd.nextInt(95))
                    canvas.drawCircle(x, y, r, p)
                }
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = 1.2f * density
                repeat(3) {
                    val x = (0.15f + rnd.nextFloat() * 0.7f) * w
                    val y = (0.12f + rnd.nextFloat() * 0.6f) * h
                    val len = (3.5f + rnd.nextFloat() * 2.5f) * density
                    p.color = ink(ink, 150)
                    canvas.drawLine(x - len, y, x + len, y, p)
                    canvas.drawLine(x, y - len, x, y + len, p)
                }
            }
        }
    }

    fun drawGrowth(canvas: Canvas, bounds: RectF, stage: Int, density: Float) {
        val w = bounds.width()
        val h = bounds.height()
        if (w <= 1f || h <= 1f) return
        val s = minOf(w, h) / 100f
        val save = canvas.save()
        canvas.translate(
            bounds.left + (w - 100f * s) / 2f,
            bounds.top + (h - 100f * s) / 2f
        )
        canvas.scale(s, s)

        val green = 0xFF3FA36B.toInt()
        val greenLight = 0xFF6BC98C.toInt()
        val greenDark = 0xFF2C8555.toInt()
        val trunk = 0xFFA9714B.toInt()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Ground line
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 3f
        p.color = Color.argb(90, 110, 124, 114)
        canvas.drawLine(14f, 86f, 86f, 86f, p)

        when (stage) {
            Growth.SEED -> {
                p.style = Paint.Style.FILL
                p.color = 0xFFB98A5E.toInt()
                canvas.drawOval(RectF(41f, 75f, 59f, 86f), p)
                p.color = 0xFFDDB385.toInt()
                canvas.drawOval(RectF(45f, 77f, 53f, 82f), p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2.4f
                p.color = greenLight
                val tip = Path().apply {
                    moveTo(50f, 75f)
                    quadTo(50f, 69f, 54f, 65f)
                }
                canvas.drawPath(tip, p)
            }
            Growth.SPROUT -> {
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.strokeWidth = 3.8f
                p.color = greenDark
                val stem = Path().apply {
                    moveTo(50f, 86f)
                    cubicTo(50f, 74f, 48f, 63f, 50f, 51f)
                }
                canvas.drawPath(stem, p)
                leaf(canvas, 48f, 60f, -38f, 13f, 7f, green)
                leaf(canvas, 52f, 53f, 36f, 14f, 7.5f, greenLight)
            }
            Growth.TREE -> {
                tree(canvas, 50f, 86f, 0.86f, greenDark, green, trunk)
                p.style = Paint.Style.FILL
                p.color = greenLight
                canvas.drawCircle(44f, 33f, 7f, p)
            }
            else -> {
                val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = 0xFFF4B860.toInt()
                }
                canvas.drawCircle(82f, 20f, 9f, sun)
                tree(canvas, 28f, 86f, 0.62f, greenDark, green, trunk)
                tree(canvas, 74f, 86f, 0.56f, greenDark, greenLight, trunk)
                tree(canvas, 50f, 86f, 0.82f, greenDark, green, trunk)
                p.style = Paint.Style.FILL
                p.color = Color.argb(160, 255, 220, 120)
                canvas.drawCircle(20f, 28f, 1.8f, p)
                canvas.drawCircle(66f, 13f, 1.5f, p)
                canvas.drawCircle(36f, 16f, 1.3f, p)
            }
        }
        canvas.restoreToCount(save)
    }

    private fun leaf(canvas: Canvas, x: Float, y: Float, angle: Float, rx: Float, ry: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        val save = canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angle)
        canvas.drawOval(RectF(-rx, -ry, rx, ry), p)
        canvas.restoreToCount(save)
    }

    /** A stylised tree whose trunk base sits at (cx, baseY) in the 100x100 artwork space. */
    private fun tree(
        canvas: Canvas,
        cx: Float,
        baseY: Float,
        scale: Float,
        canopyOuter: Int,
        canopyInner: Int,
        trunkColor: Int
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val save = canvas.save()
        canvas.translate(cx, baseY)
        canvas.scale(scale, scale)

        p.color = trunkColor
        canvas.drawRoundRect(RectF(-5.5f, -36f, 5.5f, 0f), 4f, 4f, p)

        p.color = canopyOuter
        canvas.drawCircle(0f, -48f, 25f, p)
        canvas.drawCircle(-16f, -38f, 15f, p)
        canvas.drawCircle(16f, -38f, 15f, p)

        p.color = canopyInner
        canvas.drawCircle(0f, -52f, 20f, p)
        canvas.drawCircle(-14f, -42f, 12f, p)
        canvas.drawCircle(14f, -42f, 12f, p)

        p.color = Color.argb(170, 190, 235, 195)
        canvas.drawCircle(-7f, -60f, 7f, p)
        canvas.restoreToCount(save)
    }
}

private fun withAlpha(color: Int, alpha: Float): Int =
    Color.argb((alpha.coerceIn(0f, 1f) * 255f).toInt(), Color.red(color), Color.green(color), Color.blue(color))

/** Full rounded background for the card / capsule forms: color + optional picture + scrim. */
class IslandBackgroundDrawable(
    private val bgColor: Int,
    private val bgAlpha: Float,
    private val cornerPx: Float,
    private val mode: String,
    private val pattern: Int,
    private val stage: Int,
    private val photo: Bitmap?,
    private val scrim: Float,
    private val ink: Int,
    private val density: Float
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rectF = RectF()
    private val artRect = RectF()
    private val photoRect = RectF()

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        rectF.set(0f, 0f, w, h)
        path.reset()
        path.addRoundRect(rectF, cornerPx, cornerPx, Path.Direction.CW)

        paint.style = Paint.Style.FILL
        paint.color = withAlpha(bgColor, bgAlpha)
        canvas.drawPath(path, paint)

        val dark = scrim.coerceIn(0f, 0.85f)
        when (mode) {
            IslandPrefs.PICTURE_PATTERN -> {
                canvas.save()
                canvas.clipPath(path)
                IslandArt.drawPattern(canvas, w, h, pattern, ink, density)
                canvas.restore()
            }
            IslandPrefs.PICTURE_PHOTO -> {
                val bmp = photo ?: return
                canvas.save()
                canvas.clipPath(path)
                drawCenterCrop(canvas, bmp, rectF, photoRect, paint)
                paint.color = Color.argb((dark * 255f).toInt(), 0, 0, 0)
                canvas.drawRect(rectF, paint)
                canvas.restore()
            }
            IslandPrefs.PICTURE_GROWTH -> {
                val artSize = (h * 0.94f).coerceAtMost(w * 1.15f)
                artRect.set(
                    w - artSize - 8f * density,
                    h - artSize - 2f * density,
                    w - 8f * density,
                    h - 2f * density
                )
                canvas.save()
                canvas.clipPath(path)
                canvas.saveLayerAlpha(artRect, 112)
                IslandArt.drawGrowth(canvas, artRect, stage, density)
                canvas.restore()
                paint.color = Color.argb((dark * 255f).toInt(), 0, 0, 0)
                canvas.drawRect(rectF, paint)
                canvas.restore()
            }
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** Standalone artwork tile used by the sticker form (illustration / photo / pattern tile). */
class IslandArtDrawable(
    private val bgColor: Int,
    private val bgAlpha: Float,
    private val mode: String,
    private val pattern: Int,
    private val stage: Int,
    private val photo: Bitmap?,
    private val ink: Int,
    private val density: Float
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rectF = RectF()
    private val photoRect = RectF()

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val radius = 11f * density
        rectF.set(0f, 0f, w, h)

        when (mode) {
            IslandPrefs.PICTURE_PHOTO -> {
                val bmp = photo ?: return
                path.reset()
                path.addRoundRect(rectF, radius, radius, Path.Direction.CW)
                canvas.save()
                canvas.clipPath(path)
                drawCenterCrop(canvas, bmp, rectF, photoRect, paint)
                canvas.restore()
            }
            IslandPrefs.PICTURE_PATTERN -> {
                path.reset()
                path.addRoundRect(rectF, radius, radius, Path.Direction.CW)
                paint.style = Paint.Style.FILL
                paint.color = withAlpha(bgColor, bgAlpha.coerceAtLeast(0.35f))
                canvas.drawPath(path, paint)
                canvas.save()
                canvas.clipPath(path)
                IslandArt.drawPattern(canvas, w, h, pattern, ink, density)
                canvas.restore()
            }
            else -> IslandArt.drawGrowth(canvas, rectF, stage, density)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, target: RectF, out: RectF, paint: Paint) {
    val bw = bmp.width.toFloat()
    val bh = bmp.height.toFloat()
    if (bw <= 0f || bh <= 0f) return
    val scale = maxOf(target.width() / bw, target.height() / bh)
    val dw = bw * scale
    val dh = bh * scale
    val left = target.left + (target.width() - dw) / 2f
    val top = target.top + (target.height() - dh) / 2f
    out.set(left, top, left + dw, top + dh)
    canvas.drawBitmap(bmp, null, out, paint)
}
