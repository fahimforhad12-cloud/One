package app.sawari.launcher

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The sky, the road and the car, and the welcome and goodbye that play on them. */
class StageView(context: Context, private val prefs: Prefs) : View(context) {
    /** Speed as a share of the line's full length. */
    var pace = 0f
        set(v) {
            if (v != field) invalidate()
            field = v
        }

    /** Called each frame of a scene with how visible the widgets should be. */
    var onWidgets: (Float) -> Unit = {}

    private enum class Scene { HOME, WELCOME, GOODBYE }

    private var scene = Scene.HOME
    private var t = 0f // seconds into the scene
    private var animator: ValueAnimator? = null
    private var headline = ""
    private var subline = ""

    private var skyIndex = 4
    private var units = Units(1, 1)
    private var backdrop: Bitmap? = null
    private var car: Bitmap? = null
    private var photo: Bitmap? = null
    private val carBox = RectF()
    private var horizon = 0f
    private var line: LinearGradient? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val type = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    val playing get() = scene != Scene.HOME

    /** Re-reads settings and redraws the still parts. */
    fun refresh(hour: Int) {
        skyIndex = if (prefs.sky == 0) Format.sky(hour) else prefs.sky
        photo = CarPhoto.load(prefs.carPhoto)
        render()
    }

    fun setHour(hour: Int) {
        if (prefs.sky != 0 || Format.sky(hour) == skyIndex) return
        skyIndex = Format.sky(hour)
        render()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = render()

    private fun render() {
        if (width == 0 || height == 0) return
        units = Units(width, height)
        val u = units.u
        horizon = height * if (units.landscape) .70f else .56f
        val maxW = min(units.uw * if (units.landscape) .60f else .86f, 700f) * u
        val maxH = horizon - (if (units.landscape) 150 else 250) * u
        val pic = photo
        val ratio = if (pic != null) pic.width / pic.height.toFloat() else CarArt.W / CarArt.H
        val cw = min(maxW, maxH * ratio)
        val ch = cw / ratio
        val bottom = horizon + 5 * u
        carBox.set((width - cw) / 2, bottom - ch, (width + cw) / 2, bottom)

        car = Bitmap.createBitmap(cw.toInt().coerceAtLeast(1), ch.toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
            val c = Canvas(it)
            if (pic != null) {
                c.drawBitmap(pic, null, RectF(0f, 0f, cw, ch), paint)
            } else {
                c.scale(cw / CarArt.W, cw / CarArt.W)
                CarArt.draw(c, Prefs.PAINTS[prefs.paint].color)
            }
        }
        backdrop = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { drawBackground(Canvas(it)) }
        line = null
        invalidate()
    }

    private fun drawBackground(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val u = units.u
        val (top, mid, low) = SKIES[skyIndex - 1]
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, horizon, intArrayOf(top, mid, low), floatArrayOf(0f, .62f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, horizon, p)
        p.shader = null
        if (skyIndex == 4) {
            val r = Random(7)
            repeat(90) {
                p.color = alpha(Color.WHITE, .15f + r.nextFloat() * .5f)
                c.drawCircle(r.nextFloat() * w, r.nextFloat() * horizon * .6f, (.5f + r.nextFloat() * .7f) * u, p)
            }
        }
        // Two ranges of hills, the nearer one darker
        for (layer in 0..1) {
            val hills = Path().apply { moveTo(0f, horizon) }
            var x = 0f
            while (x <= w + 8 * u) {
                val k = x / u
                val y = if (layer == 0) 46 + 20 * sin(k / 97f + 1) + 11 * sin(k / 41f)
                else 20 + 12 * sin(k / 71f + 4) + 6 * sin(k / 29f + 2)
                hills.lineTo(x, horizon - y * u)
                x += 6 * u
            }
            hills.lineTo(w + 8 * u, horizon)
            hills.close()
            p.color = mix(low, 0xFF0A1016.toInt(), if (layer == 0) .42f else .68f)
            c.drawPath(hills, p)
        }
        p.shader = LinearGradient(0f, horizon, 0f, h, mix(0xFF0B1016.toInt(), low, .10f), 0xFF07090C.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, horizon, w, h, p)
        p.shader = null
        reflection(c)
    }

    private fun reflection(c: Canvas) {
        val source = car ?: return
        val depth = min(34 * units.u, source.height.toFloat())
        val strip = Bitmap.createBitmap(source.width, depth.toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val sc = Canvas(strip)
        sc.drawBitmap(source, Matrix().apply { setScale(1f, -1f); postTranslate(0f, source.height.toFloat()) }, paint)
        sc.drawRect(0f, 0f, strip.width.toFloat(), depth, Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = LinearGradient(0f, 0f, 0f, depth, alpha(Color.BLACK, .30f), 0, Shader.TileMode.CLAMP)
        })
        c.drawBitmap(strip, carBox.left, carBox.bottom, null)
    }

    fun welcome(name: String, onEnd: () -> Unit) = play(Scene.WELCOME, "Welcome", name, WELCOME_S, onEnd)

    fun goodbye(name: String, drive: String, onEnd: () -> Unit) =
        play(Scene.GOODBYE, if (name.isBlank()) "Goodbye" else "Goodbye $name", drive, GOODBYE_S, onEnd)

    private fun play(s: Scene, head: String, sub: String, seconds: Float, onEnd: () -> Unit) {
        animator?.cancel()
        scene = s
        headline = head
        subline = sub
        step(0f)
        animator = ValueAnimator.ofFloat(0f, seconds).apply {
            duration = (seconds * 1000).toLong()
            interpolator = LinearInterpolator()
            addUpdateListener { step(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                var cancelled = false
                override fun onAnimationCancel(a: Animator) { cancelled = true }
                override fun onAnimationEnd(a: Animator) {
                    if (cancelled) return
                    if (s == Scene.WELCOME) home()
                    onEnd()
                }
            })
            start()
        }
    }

    /** Back to the plain home screen; also skips a scene in progress. */
    fun home() {
        animator?.cancel()
        animator = null
        scene = Scene.HOME
        onWidgets(1f)
        invalidate()
    }

    private fun step(seconds: Float) {
        t = seconds
        onWidgets(
            when (scene) {
                Scene.WELCOME -> ramp(WELCOME_S - .8f, WELCOME_S)
                Scene.GOODBYE -> 1 - ramp(0f, .5f)
                Scene.HOME -> 1f
            }
        )
        invalidate()
    }

    private fun ramp(from: Float, to: Float): Float {
        val x = ((t - from) / (to - from)).coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }

    override fun onDraw(c: Canvas) {
        val bg = backdrop ?: return
        val body = car ?: return
        var dark = 0f // how much of the scene is hidden in black
        var carDark = 0f
        var lights = 1f
        var reach = .30f + .70f * pace.coerceIn(0f, 1f)
        var text = 0f
        when (scene) {
            Scene.HOME -> {}
            Scene.WELCOME -> {
                reach = .30f + .70f * ramp(0f, 1.1f) * (1 - ramp(WELCOME_S - 1f, WELCOME_S))
                if (t < .8f) reach = ramp(0f, .8f)
                lights = if (t < 1.02f) ramp(.9f, 1f) * .8f else if (t < 1.14f) .25f else ramp(1.14f, 1.3f)
                carDark = 1 - ramp(1.2f, 2.3f)
                dark = 1 - ramp(1.6f, 3f)
                text = ramp(1.9f, 2.6f) * (1 - ramp(WELCOME_S - 1.1f, WELCOME_S - .6f))
            }
            Scene.GOODBYE -> {
                text = ramp(.4f, 1f) * (1 - ramp(5f, 6f))
                // Two blinks, like locking the doors
                val blink = t in 3f..3.2f || t in 3.45f..3.65f
                lights = if (blink) 0f else 1 - ramp(4.2f, 4.9f)
                dark = ramp(.2f, 1.4f) * .55f + ramp(4.4f, 6.2f) * .45f
                carDark = ramp(4.6f, 6.2f)
                reach *= 1 - ramp(4.8f, 6f)
            }
        }

        c.drawColor(Color.BLACK)
        paint.alpha = ((1 - dark) * 255).toInt()
        c.drawBitmap(bg, 0f, 0f, paint)
        horizonLine(c, reach, 1 - if (scene == Scene.GOODBYE) carDark else 0f)
        paint.alpha = ((1 - carDark) * 255).toInt()
        c.drawBitmap(body, carBox.left, carBox.top, paint)
        paint.alpha = 255
        if (photo == null) {
            c.save()
            c.translate(carBox.left, carBox.top)
            val s = carBox.width() / CarArt.W
            c.scale(s, s)
            CarArt.lights(c, lights)
            c.restore()
        }
        if (text > 0) words(c, text)
    }

    /** The line the car stands on. Its bright part spreads as the car goes faster. */
    private fun horizonLine(c: Canvas, reach: Float, strength: Float) {
        val color = Prefs.LIGHTS[prefs.light].color
        val u = units.u
        val half = width / 2f
        paint.color = alpha(color, .22f * strength)
        if (scene != Scene.WELCOME) c.drawRect(0f, horizon, width.toFloat(), horizon + 1.5f * u, paint)
        val shader = line ?: LinearGradient(
            -half, 0f, half, 0f, intArrayOf(alpha(color, 0f), color, color, alpha(color, 0f)),
            floatArrayOf(0f, .3f, .7f, 1f), Shader.TileMode.CLAMP,
        ).also { line = it }
        paint.color = Color.BLACK
        paint.shader = shader
        c.save()
        c.translate(half, 0f)
        c.scale(reach.coerceAtLeast(.001f), 1f)
        paint.alpha = (45 * strength).toInt()
        c.drawRect(-half, horizon - 5 * u, half, horizon + 8 * u, paint)
        paint.alpha = (255 * strength).toInt()
        c.drawRect(-half, horizon, half, horizon + 3 * u, paint)
        c.restore()
        paint.shader = null
        paint.alpha = 255
    }

    private fun words(c: Canvas, a: Float) {
        val u = units.u
        val x = width / 2f
        val room = width - 56 * u
        val top = if (units.landscape) 34 * u else 110 * u
        val small = 30 * u
        val large = 84 * u
        val welcome = scene == Scene.WELCOME
        fun put(s: String, size: Float, y: Float, bold: Boolean) {
            type.typeface = if (bold) Fonts.bold else Fonts.medium
            type.textSize = size
            type.color = alpha(if (bold) INK else INK_SOFT, a)
            val wide = type.measureText(s)
            if (wide > room) type.textSize = size * room / wide
            c.drawText(s, x, y, type)
        }
        if (welcome) {
            put(headline, small, top + small * .8f, false)
            put(subline, large, top + small + 72 * u, true)
        } else {
            put(headline, 56 * u, top + 48 * u, true)
            put(subline, small * .9f, top + 92 * u, false)
        }
    }

    companion object {
        const val WELCOME_S = 5.4f
        const val GOODBYE_S = 6.4f
        private fun rgb(v: Long) = v.toInt()
        private val SKIES = listOf(
            Triple(rgb(0xFF17233F), rgb(0xFF5F5474), rgb(0xFFE69A62)), // dawn
            Triple(rgb(0xFF0F3650), rgb(0xFF2F718F), rgb(0xFF9CC4C8)), // day
            Triple(rgb(0xFF15172F), rgb(0xFF513553), rgb(0xFFD9683F)), // dusk
            Triple(rgb(0xFF050A11), rgb(0xFF0D2032), rgb(0xFF24506A)), // night
        )
    }
}
