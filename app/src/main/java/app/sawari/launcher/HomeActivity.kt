package app.sawari.launcher

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class HomeActivity : Activity(), SawariApp.CarListener {
    private val app get() = sawari
    private val prefs get() = app.prefs
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var root: FrameLayout
    private lateinit var stage: StageView
    private lateinit var widgets: FrameLayout
    private var panel: View? = null
    private var units = Units(1024, 600)
    private var resumed = false
    private var parked = false
    private var welcomedAt = 0L

    private var clock: TextView? = null
    private var date: TextView? = null
    private var greeting: TextView? = null
    private var speed: TextView? = null
    private var speedUnit: TextView? = null
    private var trip: TextView? = null
    private var song: TextView? = null
    private var artist: TextView? = null
    private var art: ImageView? = null
    private var play: ImageView? = null

    private val ticks = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = showTime()
    }
    private val speedCheck = object : Runnable {
        override fun run() { // clears the speed if GPS stops answering
            showDrive()
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        root = FrameLayout(this)
        stage = StageView(this, prefs)
        widgets = FrameLayout(this)
        stage.onWidgets = { widgets.alpha = it; widgets.visibility = if (it > 0) View.VISIBLE else View.INVISIBLE }
        stage.setOnClickListener { if (stage.playing) endScene() }
        stage.isFocusable = false
        root.addView(stage)
        root.addView(widgets)
        setContentView(root)
        root.addOnLayoutChangeListener { _, l, t, r, bottom, ol, ot, or, ob ->
            if (r - l != or - ol || bottom - t != ob - ot) handler.post { build() }
        }
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(ticks, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        MediaHub.listener = ::showMusic
        Drive.listener = ::showDrive
        MediaHub.start(this)
        stage.refresh(hour())
        fullScreen()
        build()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        app.listener = this
        DriveService.start(this)
        handler.post(speedCheck)
        when {
            intent.getBooleanExtra(PREVIEW_WELCOME, false) -> welcome()
            intent.getBooleanExtra(PREVIEW_GOODBYE, false) -> goodbye(preview = true)
            app.takeWelcome() -> welcome()
        }
        intent.removeExtra(PREVIEW_WELCOME)
        intent.removeExtra(PREVIEW_GOODBYE)
    }

    override fun onPause() {
        resumed = false
        app.listener = null
        handler.removeCallbacks(speedCheck)
        super.onPause()
    }

    override fun onStop() {
        unregisterReceiver(ticks)
        MediaHub.listener = null
        Drive.listener = null
        // Android can stop and restart the home screen while it boots; greet again when it returns
        val cutShort = stage.playing && !parked && SystemClock.elapsedRealtime() - welcomedAt < 10_000
        endScene()
        if (cutShort) app.greetAgain()
        super.onStop()
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        intent = i
        closePanel()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { // a home screen has nothing behind it
        if (panel != null) closePanel() else if (stage.playing) endScene()
    }

    override fun onWindowFocusChanged(has: Boolean) {
        super.onWindowFocusChanged(has)
        if (has) fullScreen()
    }

    @Suppress("DEPRECATION")
    private fun fullScreen() {
        window.decorView.systemUiVisibility = if (!prefs.fullScreen) 0 else
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    // Starting and parking

    override fun onCarStarted() {
        if (resumed && app.takeWelcome()) welcome() else if (parked) endScene()
        DriveService.start(this)
    }

    override fun onCarOff() {
        if (resumed && prefs.goodbye) goodbye(preview = false)
        DriveService.stop(this)
    }

    private fun welcome() {
        closePanel()
        parked = false
        welcomedAt = SystemClock.elapsedRealtime()
        app.sounds.welcome()
        stage.welcome(prefs.driver) {}
    }

    private fun goodbye(preview: Boolean) {
        closePanel()
        parked = true
        app.sounds.goodbye()
        val drive = Format.duration(Drive.elapsedMs) +
            if (Drive.meters >= 100) "  ·  " + Format.distance(Drive.meters, prefs.miles) else ""
        stage.goodbye(prefs.driver, "Today's drive  $drive") { if (preview) endScene() }
    }

    private fun endScene() {
        if (!stage.playing) return
        parked = false
        app.sounds.stop()
        stage.home()
    }

    // The screen

    private fun build() {
        val w = root.width
        val h = root.height
        if (w == 0 || h == 0) return
        units = Units(w, h)
        val u = units
        widgets.removeAllViews()
        val wide = u.landscape
        val m = 28f
        val right = u.uw - m

        val big = if (wide) 92f else 84f
        clock = label(big * u.u, INK, Fonts.light).at(m, -8f)
        date = label(22 * u.u, INK_SOFT).at(m + 3, 14 + big * 1.02f)
        speed = label(big * u.u, INK, Fonts.light).at(right, -8f, end = true)
        speedUnit = label(22 * u.u, INK_SOFT).at(right, 14 + big * 1.02f, end = true)
        trip = label(20 * u.u, INK_SOFT).at(right, 44 + big * 1.02f, end = true)

        val hello = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val side = if (wide) Gravity.CENTER_HORIZONTAL else Gravity.START
        greeting = label(24 * u.u, INK, Fonts.medium).apply { ellipsize = TextUtils.TruncateAt.END; gravity = side }
        hello.addView(greeting)
        if (prefs.carName.isNotBlank()) hello.addView(label(20 * u.u, INK_SOFT).apply {
            text = prefs.carName
            gravity = side
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, u(6), 0, 0)
        })
        if (wide) widgets.addView(hello, FrameLayout.LayoutParams(u(u.uw - 620), -2, Gravity.CENTER_HORIZONTAL).apply { topMargin = u(34) })
        else hello.at(m, 190f)

        val rowH = 108f
        val rowY = u.uh - rowH - if (wide) 24 else 28
        val musicW = if (wide) (u.uw * .40f).coerceAtMost(620f) else u.uw - 2 * m
        val musicY = if (wide) rowY else rowY - rowH - 28
        music(u).at(m, musicY, w = musicW, h = rowH)

        val x0 = if (wide) m + musicW + 24 else m
        val each = (right - x0) / 5
        listOf(
            Dock("Maps", Icon.MAPS) { Apps.open(this, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))) },
            Dock("Phone", Icon.PHONE) { Apps.open(this, Intent(Intent.ACTION_DIAL)) },
            Dock("Music", Icon.MUSIC) { openMusic() },
        ).forEachIndexed { i, d -> dock(u, i, d).at(x0 + each * i, rowY, w = each, h = rowH) }
        button(u, "Apps", Icon(Icon.APPS)) { showApps() }.at(x0 + each * 3, rowY, w = each, h = rowH)
        button(u, "Settings", Icon(Icon.SETTINGS)) { openSettings() }.at(x0 + each * 4, rowY, w = each, h = rowH)

        showTime()
        showDrive()
        showMusic()
    }

    private fun <T : View> T.at(x: Float, y: Float, w: Float = 0f, h: Float = 0f, end: Boolean = false): T {
        val u = units
        val p = FrameLayout.LayoutParams(if (w > 0) u(w) else -2, if (h > 0) u(h) else -2, Gravity.TOP or if (end) Gravity.END else Gravity.START)
        p.topMargin = u(y)
        if (end) p.rightMargin = u(u.uw - x) else p.leftMargin = u(x)
        widgets.addView(this, p)
        return this
    }

    private class Dock(val name: String, val icon: String, val open: () -> Boolean)

    private fun dock(u: Units, slot: Int, d: Dock): View {
        val chosen = prefs.slot(slot)?.let(ComponentName::unflattenFromString)
        val info = chosen?.let {
            try { packageManager.getActivityInfo(it, 0) } catch (e: Exception) { null } // uninstalled since
        }
        val name = info?.loadLabel(packageManager)?.toString() ?: d.name
        val icon = info?.loadIcon(packageManager) ?: Icon(d.icon)
        return button(u, name, icon) {
            val opened = if (info != null) Apps.open(this, chosen) else d.open()
            if (!opened) choose(slot, "Choose your ${d.name.lowercase()} app")
        }.apply {
            setOnLongClickListener { choose(slot, "Choose an app for this button"); true }
        }
    }

    private fun button(u: Units, name: String, icon: Drawable, onClick: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        pressable(u(20).toFloat())
        contentDescription = name
        addView(ImageView(context).apply { setImageDrawable(icon) }, LinearLayout.LayoutParams(u(42), u(42)))
        addView(label(19 * u.u).apply {
            text = name
            gravity = Gravity.CENTER
            ellipsize = TextUtils.TruncateAt.END
            setPadding(u(4), u(10), u(4), 0)
        })
        setOnClickListener { onClick() }
    }

    private fun music(u: Units) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        pressable(u(20).toFloat(), 0x14FFFFFF)
        setPadding(u(12), 0, u(8), 0)
        contentDescription = "Now playing"
        art = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0x1FFFFFFF)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, u(12).toFloat())
            }
        }
        addView(art, LinearLayout.LayoutParams(u(84), u(84)))
        val words = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(u(16), 0, u(6), 0) }
        song = label(23 * u.u, INK, Fonts.bold).apply { ellipsize = TextUtils.TruncateAt.END }
        artist = label(19 * u.u, INK_SOFT).apply { ellipsize = TextUtils.TruncateAt.END; setPadding(0, u(7), 0, 0) }
        words.addView(song)
        words.addView(artist)
        addView(words, LinearLayout.LayoutParams(0, -2, 1f))
        fun control(icon: String, name: String, act: () -> Unit) = ImageView(context).apply {
            setImageDrawable(Icon(icon, filled = true))
            setPadding(u(13), u(20), u(13), u(20))
            contentDescription = name
            pressable(u(16).toFloat())
            tag = "control"
            setOnClickListener { act() }
        }.also { this.addView(it, LinearLayout.LayoutParams(u(54), u(76))) }
        control(Icon.PREV, "Previous") { MediaHub.previous() }
        play = control(Icon.PLAY, "Play") { MediaHub.toggle() }
        control(Icon.NEXT, "Next") { MediaHub.next() }
        setOnClickListener {
            if (!MediaHub.allowed(context)) openSettings()
            else if (!openMusic()) choose(MUSIC_SLOT, "Choose your music app")
        }
    }

    private fun hour() = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    private fun showTime() {
        val now = Date()
        clock?.show(SimpleDateFormat(if (prefs.hour24) "HH:mm" else "h:mm", Locale.US).format(now))
        date?.show(SimpleDateFormat("EEEE d MMMM", Locale.US).format(now))
        greeting?.show(listOf(Format.greeting(hour()), prefs.driver).filter { it.isNotBlank() }.joinToString(" "))
        stage.setHour(hour())
        showDrive()
    }

    private fun showDrive() {
        val s = Drive.speed
        stage.pace = (s ?: 0f) * 3.6f / 140f
        val name = if (prefs.miles) "mph" else "km/h"
        if (!Drive.allowed(this)) {
            speed?.show("–")
            speedUnit?.show("Speed is off")
            trip?.show("Allow GPS in Settings")
            return
        }
        speed?.show(if (s == null) "–" else Format.speed(s, prefs.miles).toString())
        speedUnit?.show(if (s == null) "Waiting for GPS" else name)
        trip?.show("Trip ${Format.distance(Drive.meters, prefs.miles)}  ·  ${Format.duration(Drive.elapsedMs)}")
    }

    /** Skips the redraw when nothing changed; this runs every second on slow hardware. */
    private fun TextView.show(s: String) {
        if (text.toString() != s) text = s
    }

    private fun showMusic() {
        val allowed = MediaHub.allowed(this)
        song?.text = if (!allowed) "Music controls are off" else MediaHub.title ?: "Nothing playing"
        artist?.text = if (!allowed) "Tap to turn them on" else MediaHub.artist ?: if (MediaHub.title == null) "Tap to open music" else ""
        val picture = if (allowed) MediaHub.art else null
        art?.apply {
            val pad = if (picture == null) units(24) else 0
            setPadding(pad, pad, pad, pad)
            if (picture != null) setImageBitmap(picture) else setImageDrawable(Icon(Icon.MUSIC, color = Prefs.LIGHTS[prefs.light].color))
        }
        play?.apply {
            setImageDrawable(Icon(if (MediaHub.playing) Icon.PAUSE else Icon.PLAY, filled = true))
            contentDescription = if (MediaHub.playing) "Pause" else "Play"
            val row = parent as LinearLayout
            for (i in 0 until row.childCount) row.getChildAt(i).let {
                if (it.tag == "control") it.visibility = if (MediaHub.active) View.VISIBLE else View.GONE
            }
        }
    }

    private fun openMusic(): Boolean {
        prefs.slot(MUSIC_SLOT)?.let(ComponentName::unflattenFromString)?.let { if (Apps.open(this, it)) return true }
        MediaHub.app?.let(packageManager::getLaunchIntentForPackage)?.let { if (Apps.open(this, it)) return true }
        return Apps.open(this, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC))
    }

    private fun openSettings() = startActivity(Intent(this, SettingsActivity::class.java))

    private fun showApps() = openPanel("Apps") {
        if (Apps.open(this, it.component)) closePanel()
        else Toast.makeText(this, "${it.name} could not be opened", Toast.LENGTH_SHORT).show()
    }

    private fun choose(slot: Int, heading: String) = openPanel(heading) {
        prefs.setSlot(slot, it.component.flattenToString())
        closePanel()
        build()
    }

    private fun openPanel(heading: String, onPick: (AppEntry) -> Unit) {
        closePanel()
        panel = AppsPanel(this, units, heading, ::closePanel, onPick).also { root.addView(it) }
        widgets.visibility = View.INVISIBLE // keeps a rotary knob inside the panel
    }

    private fun closePanel() {
        val p = panel ?: return
        root.removeView(p)
        panel = null
        widgets.visibility = View.VISIBLE
    }

    companion object {
        const val PREVIEW_WELCOME = "previewWelcome"
        const val PREVIEW_GOODBYE = "previewGoodbye"
        const val MUSIC_SLOT = 2
    }
}
