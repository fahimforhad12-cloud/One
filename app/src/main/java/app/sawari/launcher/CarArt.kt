package app.sawari.launcher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import java.io.File
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The drawn sedan, facing right, in a 1010 x 284 box with its tyres on the bottom edge. */
object CarArt {
    const val W = 1010f
    const val H = 284f
    private const val LAMP_X = 948f
    private const val LAMP_Y = 160f

    private val under = svgPath("M 120 150 L 900 150 L 896 262 L 124 262 Z")
    private val body = svgPath("M 20 178 C 14 160 16 138 24 122 C 28 112 36 106 50 104 C 92 98 132 95 176 93 C 236 58 304 28 384 18 C 462 9 536 12 590 28 C 650 48 706 78 752 108 C 838 114 914 128 962 152 C 984 164 992 184 993 204 C 994 226 990 240 976 246 L 884 254 C 886 196 852 160 808 160 C 764 160 728 196 730 256 L 292 256 C 294 196 258 160 214 160 C 170 160 134 196 136 252 L 52 246 C 32 242 24 226 22 208 Z")
    private val frame = svgPath("M 206 93 C 262 58 322 34 388 27 C 458 19 530 21 582 36 C 634 53 682 78 722 106 C 560 96 380 93 206 93 Z")
    private val glass = svgPath("M 246 88 C 270 72 296 59 318 50 L 340 90 Z M 330 46 C 366 34 404 28 446 27 L 452 92 L 352 90 Z M 462 27 C 506 25 548 28 580 40 C 612 51 640 66 664 82 L 668 100 L 470 93 Z")
    private val glint = svgPath("M 372 33 L 412 29 L 384 91 L 352 90 Z M 520 27 L 566 35 L 536 95 L 486 93 Z")
    private val rim = svgPath("M 30 116 C 60 100 120 97 176 94 C 236 59 304 29 384 19 C 462 10 536 13 590 29 C 650 49 706 79 752 109 C 838 115 914 129 960 152")
    private val shine = svgPath("M 30 128 C 240 112 620 112 890 142 C 620 124 240 124 28 142 Z")
    private val shade = svgPath("M 300 214 C 440 200 600 200 724 214 L 728 226 C 600 212 440 212 296 226 Z")
    private val seams = svgPath("M 344 92 C 318 118 306 142 304 170 C 304 200 306 226 312 244 M 460 94 C 466 146 464 200 458 246 M 668 101 C 684 140 688 200 676 246 M 760 110 C 740 116 720 122 706 134")
    private val handles = svgPath("M 398 131 L 432 130 M 604 131 L 638 132")
    private val sill = svgPath("M 296 244 L 726 244 L 729 257 L 293 257 Z")
    private val mirror = svgPath("M 640 90 C 644 80 668 79 676 88 C 681 97 678 106 666 107 L 650 107 C 641 105 638 98 640 90 Z")
    private val lamp = svgPath("M 884 142 C 924 142 960 154 982 178 C 950 176 910 164 884 142 Z")
    private val tail = svgPath("M 22 128 C 27 116 34 110 50 109 L 104 105 C 92 122 62 136 19 141 Z")
    private val grille = svgPath("M 936 212 L 992 206 C 992 224 988 236 976 242 L 926 244 Z")
    private val beam = svgPath("M 962 158 L 1460 190 L 1460 284 L 1130 284 L 968 176 Z")

    fun draw(c: Canvas, paint: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun fill(path: Path, color: Int) {
            p.style = Paint.Style.FILL
            p.color = color
            c.drawPath(path, p)
        }
        fun line(path: Path, color: Int, w: Float) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = w
            p.strokeCap = Paint.Cap.ROUND
            p.color = color
            c.drawPath(path, p)
        }
        fill(under, 0xFF07090B.toInt())
        p.shader = LinearGradient(
            0f, 14f, 0f, 256f,
            intArrayOf(
                mix(paint, Color.WHITE, .55f), mix(paint, Color.WHITE, .28f), paint,
                mix(paint, Color.BLACK, .35f), mix(paint, Color.BLACK, .56f), mix(paint, Color.BLACK, .78f),
            ),
            floatArrayOf(0f, .34f, .47f, .56f, .8f, 1f), Shader.TileMode.CLAMP,
        )
        fill(body, Color.BLACK)
        p.shader = null
        fill(frame, 0xFF0B0F12.toInt())
        p.shader = LinearGradient(0f, 28f, 0f, 100f, 0xFF2C3A45.toInt(), 0xFF0A0F13.toInt(), Shader.TileMode.CLAMP)
        fill(glass, Color.BLACK)
        p.shader = null
        fill(glint, 0x1AFFFFFF)
        line(rim, 0x8CFFFFFF.toInt(), 2.5f)
        fill(shine, 0x29FFFFFF)
        fill(shade, 0x38000000)
        line(seams, 0x80000000.toInt(), 2f)
        line(handles, 0xBFDFE6EA.toInt(), 4.5f)
        fill(sill, 0xFF0A0D0F.toInt())
        fill(mirror, mix(paint, Color.WHITE, .12f))
        fill(lamp, 0xFFFFF6DF.toInt())
        fill(tail, 0xFFE8322C.toInt())
        fill(grille, 0xFF080B0D.toInt())
        wheel(c, p, 214f)
        wheel(c, p, 808f)
    }

    private fun wheel(c: Canvas, p: Paint, x: Float) {
        val y = 224f
        fun disc(r: Float, color: Int) {
            p.style = Paint.Style.FILL
            p.color = color
            c.drawCircle(x, y, r, p)
        }
        disc(60f, 0xFF0A0C0E.toInt())
        disc(48f, 0xFF171C20.toInt())
        p.style = Paint.Style.STROKE
        p.color = 0xFFAEB8BF.toInt()
        p.strokeWidth = 3f
        c.drawCircle(x, y, 47f, p)
        p.strokeWidth = 5f
        for (i in 0 until 5) for (side in intArrayOf(-1, 1)) {
            val a = Math.toRadians(-90.0 + 72 * i)
            val b = a + side * .13
            c.drawLine(
                x + 13 * cos(a).toFloat(), y + 13 * sin(a).toFloat(),
                x + 45 * cos(b).toFloat(), y + 45 * sin(b).toFloat(), p,
            )
        }
        disc(10f, 0xFFCFD6DB.toInt())
    }

    /** Headlight glow and beam, in the same coordinates as [draw]. */
    fun lights(c: Canvas, strength: Float) {
        if (strength <= 0) return
        val warm = 0xFFFFF1D0.toInt()
        val red = 0xFFFF3B30.toInt()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            LAMP_X, 0f, LAMP_X + 510, 0f,
            alpha(warm, .30f * strength), alpha(warm, 0f), Shader.TileMode.CLAMP,
        )
        c.drawPath(beam, p)
        p.shader = RadialGradient(
            LAMP_X, LAMP_Y, 120f,
            intArrayOf(alpha(warm, .9f * strength), alpha(warm, .25f * strength), alpha(warm, 0f)),
            floatArrayOf(0f, .3f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawCircle(LAMP_X, LAMP_Y, 120f, p)
        p.shader = RadialGradient(40f, 126f, 90f, alpha(red, .42f * strength), alpha(red, 0f), Shader.TileMode.CLAMP)
        c.drawCircle(40f, 126f, 90f, p)
    }
}

/** The driver's own picture: trimmed when cut out, soft-edged when it has a background. */
object CarPhoto {
    /** Decodes at a size that is safe for a head unit's small memory. */
    fun load(file: File): Bitmap? {
        if (!file.exists()) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        o.inJustDecodeBounds = false
        o.inSampleSize = 1
        while (maxOf(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= MAX) o.inSampleSize *= 2
        return BitmapFactory.decodeFile(file.path, o)
    }

    fun prepare(src: Bitmap): Bitmap {
        val s = min(1f, MAX / maxOf(src.width, src.height).toFloat())
        val b = Bitmap.createBitmap(
            maxOf(1, (src.width * s).toInt()), maxOf(1, (src.height * s).toInt()), Bitmap.Config.ARGB_8888,
        )
        val c = Canvas(b)
        c.drawBitmap(src, Matrix().apply { setScale(s, s) }, Paint(Paint.FILTER_BITMAP_FLAG))
        return trim(b) ?: b.also { feather(c, b.width.toFloat(), b.height.toFloat()) }
    }

    /** Crops empty margins, or returns null when the top corners are not transparent. */
    private fun trim(b: Bitmap): Bitmap? {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        fun seen(i: Int) = px[i] ushr 24 > 24
        if (seen(0) || seen(w - 1)) return null
        var left = w
        var top = h
        var right = -1
        var bottom = -1
        for (y in 0 until h) for (x in 0 until w) if (seen(y * w + x)) {
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            bottom = y
        }
        return if (right < left) null else Bitmap.createBitmap(b, left, top, right - left + 1, bottom - top + 1)
    }

    private fun feather(c: Canvas, w: Float, h: Float) {
        val p = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        val colors = intArrayOf(0, Color.BLACK, Color.BLACK, 0)
        p.shader = LinearGradient(0f, 0f, w, 0f, colors, floatArrayOf(0f, .14f, .86f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = LinearGradient(0f, 0f, 0f, h, colors, floatArrayOf(0f, .2f, .9f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
    }

    private const val MAX = 1600
}
