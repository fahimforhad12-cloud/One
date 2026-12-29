package app.sawari.launcher

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import kotlin.math.min

/**
 * Head units report unreliable densities, so sizes are in units of the screen itself:
 * a 1024x600 landscape (or 600x1024 portrait) screen is 1024x600 units.
 */
class Units(val w: Int, val h: Int) {
    val landscape = w >= h
    val u = if (landscape) min(w / 1024f, h / 600f) else min(w / 600f, h / 1024f)
    val uw = w / u
    val uh = h / u
    operator fun invoke(v: Float) = (v * u).toInt()
    operator fun invoke(v: Int) = (v * u).toInt()
}

object Fonts {
    lateinit var light: Typeface
    lateinit var medium: Typeface
    lateinit var bold: Typeface

    fun load(c: Context) {
        light = Typeface.createFromAsset(c.assets, "saira_light.ttf")
        medium = Typeface.createFromAsset(c.assets, "saira_medium.ttf")
        bold = Typeface.createFromAsset(c.assets, "saira_semibold.ttf")
    }
}

const val INK = 0xFFF4F6F7.toInt()
const val INK_SOFT = 0xFFC3CDD4.toInt()

fun mix(a: Int, b: Int, t: Float) = Color.rgb(
    (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
    (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
    (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
)

fun alpha(c: Int, a: Float) = (c and 0xFFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

fun Context.label(px: Float, color: Int = INK, face: Typeface = Fonts.medium) = TextView(this).apply {
    setTextSize(TypedValue.COMPLEX_UNIT_PX, px)
    setTextColor(color)
    typeface = face
    includeFontPadding = false
    maxLines = 1
}

/** Touch and rotary-knob feedback. */
fun View.pressable(radius: Float, fill: Int = Color.TRANSPARENT) {
    val shape = GradientDrawable().apply { cornerRadius = radius; setColor(fill) }
    val mask = GradientDrawable().apply { cornerRadius = radius; setColor(Color.WHITE) }
    background = RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), shape, mask)
    isClickable = true
    isFocusable = true
}

/** Parses the absolute M, L, H, V, C and Z commands used by the drawings in this app. */
fun svgPath(d: String): Path {
    val p = Path()
    val tokens = Regex("[MLHVCZ]|-?\\d*\\.?\\d+").findAll(d).map { it.value }.toList()
    var i = 0
    var cmd = 'M'
    var x = 0f
    var y = 0f
    fun n() = tokens[i++].toFloat()
    while (i < tokens.size) {
        if (tokens[i][0].isLetter()) cmd = tokens[i++][0]
        when (cmd) {
            'M' -> { x = n(); y = n(); p.moveTo(x, y); cmd = 'L' }
            'L' -> { x = n(); y = n(); p.lineTo(x, y) }
            'H' -> { x = n(); p.lineTo(x, y) }
            'V' -> { y = n(); p.lineTo(x, y) }
            'C' -> {
                val a = n(); val b = n(); val c = n(); val e = n()
                x = n(); y = n()
                p.cubicTo(a, b, c, e, x, y)
            }
            'Z' -> p.close()
        }
    }
    return p
}

/** A 24x24 line icon. */
class Icon(d: String, filled: Boolean = false, color: Int = INK) : Drawable() {
    private val path = svgPath(d)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = if (filled) Paint.Style.FILL else Paint.Style.STROKE
        strokeWidth = 1.7f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun draw(c: Canvas) {
        val s = min(bounds.width(), bounds.height()) / 24f
        c.save()
        c.translate(bounds.exactCenterX() - 12 * s, bounds.exactCenterY() - 12 * s)
        c.scale(s, s)
        c.drawPath(path, paint)
        c.restore()
    }

    override fun setAlpha(a: Int) { paint.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { paint.colorFilter = f }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    companion object {
        const val MAPS = "M12 3 L19.5 20 L12 16.5 L4.5 20 Z"
        const val PHONE = "M6 3.5 L9.5 3.5 L11 8.5 L8.7 10.2 C9.8 12.4 11.6 14.2 13.8 15.3 L15.5 13 L20.5 14.5 L20.5 18 C20.5 19.5 19.4 20.5 18 20.5 C10 20 4 14 3.5 6 C3.5 4.6 4.5 3.5 6 3.5 Z"
        const val MUSIC = "M9 17.5 V5.5 L19 3.5 V15.5 M9 17.5 C9 19 7.7 20 6.2 20 C4.8 20 4 19.2 4 18 C4 16.6 5.4 15.6 6.8 15.6 C8 15.6 9 16.3 9 17.5 Z M19 15.5 C19 17 17.7 18 16.2 18 C14.8 18 14 17.2 14 16 C14 14.6 15.4 13.6 16.8 13.6 C18 13.6 19 14.3 19 15.5 Z"
        const val APPS = "M4 4 H10 V10 H4 Z M14 4 H20 V10 H14 Z M4 14 H10 V20 H4 Z M14 14 H20 V20 H14 Z"
        const val SETTINGS = "M4 7 H12 M18 7 H20 M4 17 H6 M12 17 H20 M15 4.5 C16.4 4.5 17.5 5.6 17.5 7 C17.5 8.4 16.4 9.5 15 9.5 C13.6 9.5 12.5 8.4 12.5 7 C12.5 5.6 13.6 4.5 15 4.5 Z M9 14.5 C10.4 14.5 11.5 15.6 11.5 17 C11.5 18.4 10.4 19.5 9 19.5 C7.6 19.5 6.5 18.4 6.5 17 C6.5 15.6 7.6 14.5 9 14.5 Z"
        const val PLAY = "M7 4 L20 12 L7 20 Z"
        const val PAUSE = "M6 4 H10 V20 H6 Z M14 4 H18 V20 H14 Z"
        const val NEXT = "M4 5 L14 12 L4 19 Z M16 5 H19 V19 H16 Z"
        const val PREV = "M20 5 L10 12 L20 19 Z M5 5 H8 V19 H5 Z"
        const val BACK = "M15 5 L8 12 L15 19"
    }
}
