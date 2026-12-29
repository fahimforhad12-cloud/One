package app.sawari.launcher

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.io.File
import kotlin.concurrent.thread

class SettingsActivity : Activity() {
    private val prefs get() = sawari.prefs
    private lateinit var scroll: ScrollView
    private var units = Units(1024, 600)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        scroll = ScrollView(this).apply { setBackgroundColor(0xFF0B1118.toInt()) }
        setContentView(scroll)
        scroll.addOnLayoutChangeListener { _, l, t, r, bottom, ol, ot, or, ob ->
            if (r - l != or - ol || bottom - t != ob - ot) scroll.post { build() }
        }
    }

    override fun onResume() {
        super.onResume()
        build()
    }

    private fun build() {
        if (scroll.width == 0) return
        units = Units(scroll.width, scroll.height)
        val u = units
        val y = scroll.scrollY
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(u(28), u(16), u(28), u(40))
        }

        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(ImageView(this).apply {
            setImageDrawable(Icon(Icon.BACK))
            setPadding(u(18), u(18), u(18), u(18))
            contentDescription = "Back"
            pressable(u(18).toFloat())
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(u(72), u(72)))
        head.addView(label(32 * u.u, INK, Fonts.bold).apply { text = "Settings" })
        list.addView(head)

        list.section("Set up this unit")
        list.row("Home screen", if (isHome()) "Sawari" else "Tap to choose Sawari") {
            if (!Apps.open(this, Intent(Settings.ACTION_HOME_SETTINGS))) {
                Apps.open(this, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
            }
        }
        list.row("Speed and trip", if (Drive.allowed(this)) "On" else "Tap to allow GPS") {
            if (!Drive.allowed(this)) askLocation() else appDetails()
        }
        list.row("Music controls", if (MediaHub.allowed(this)) "On" else "Tap, then turn on Sawari") {
            if (!Apps.open(this, Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))) {
                toast("This unit hides that screen. Look for “Notification access” in Android settings.")
            }
        }

        list.section("You and your car")
        list.row("Your name", prefs.driver.ifBlank { "None" }) { ask("Your name", prefs.driver) { prefs.driver = it } }
        list.row("Car name", prefs.carName.ifBlank { "None" }) { ask("Car name", prefs.carName) { prefs.carName = it } }
        list.row("Car picture", if (prefs.carPhoto.exists()) "Your picture" else "Drawn car") {
            if (prefs.carPhoto.exists()) pick("Car picture", listOf("Choose another picture", "Use the drawn car"), -1) {
                if (it == 0) pickFile("image/*", PICK_PHOTO) else prefs.carPhoto.delete()
            } else pickFile("image/*", PICK_PHOTO)
        }
        if (!prefs.carPhoto.exists()) list.row("Car colour", Prefs.PAINTS[prefs.paint].label, Prefs.PAINTS[prefs.paint].color) {
            pick("Car colour", Prefs.PAINTS.map { it.label }, prefs.paint) { prefs.paint = it }
        }

        list.section("Look")
        list.row("Light colour", Prefs.LIGHTS[prefs.light].label, Prefs.LIGHTS[prefs.light].color) {
            pick("Light colour", Prefs.LIGHTS.map { it.label }, prefs.light) { prefs.light = it }
        }
        list.row("Sky", Prefs.SKIES[prefs.sky]) { pick("Sky", Prefs.SKIES, prefs.sky) { prefs.sky = it } }
        list.row("Clock", if (prefs.hour24) "24-hour" else "12-hour") { prefs.hour24 = !prefs.hour24; build() }
        list.row("Units", if (prefs.miles) "Miles" else "Kilometres") { prefs.miles = !prefs.miles; build() }
        list.row("Hide Android's bars", if (prefs.fullScreen) "Yes" else "No") { prefs.fullScreen = !prefs.fullScreen; build() }

        list.section("Welcome and goodbye")
        list.row("Welcome", Prefs.WELCOMES[prefs.welcome]) {
            pick("Play the welcome", Prefs.WELCOMES, prefs.welcome) { prefs.welcome = it }
        }
        list.row("Sound", Prefs.SOUNDS[prefs.sound]) {
            pick("Sound", Prefs.SOUNDS, prefs.sound) {
                if (it == Prefs.SOUND_OWN) pickFile("audio/*", PICK_SOUND) else prefs.sound = it
            }
        }
        list.row("Goodbye when you park", if (prefs.goodbye) "On" else "Off") { prefs.goodbye = !prefs.goodbye; build() }
        list.row("See the welcome", "Play") { preview(HomeActivity.PREVIEW_WELCOME) }
        list.row("See the goodbye", "Play") { preview(HomeActivity.PREVIEW_GOODBYE) }

        list.addView(label(19 * u.u, INK_SOFT).apply {
            maxLines = 4
            setPadding(u(16), u(28), u(16), 0)
            setLineSpacing(0f, 1.2f)
            text = "Hold Maps, Phone or Music on the home screen to put a different app there."
        })

        scroll.removeAllViews()
        // Long lines are hard to read at a glance on a wide unit
        val wide = FrameLayout(this)
        wide.addView(list, FrameLayout.LayoutParams(minOf(scroll.width, u(900)), -2, Gravity.CENTER_HORIZONTAL))
        scroll.addView(wide)
        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun LinearLayout.section(name: String) = addView(label(22 * units.u, Prefs.LIGHTS[prefs.light].color, Fonts.bold).apply {
        text = name
        setPadding(units(16), units(30), 0, units(8))
    })

    private fun LinearLayout.row(name: String, value: String, swatch: Int? = null, act: () -> Unit) {
        val u = units
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(u(16), 0, u(16), 0)
            pressable(u(14).toFloat())
            setOnClickListener { act() }
        }
        row.addView(label(24 * u.u).apply { text = name }, LinearLayout.LayoutParams(0, -2, 1f))
        if (swatch != null) row.addView(View(context).apply {
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = u(6).toFloat(); setColor(swatch) }
        }, LinearLayout.LayoutParams(u(26), u(26)).apply { rightMargin = u(12) })
        row.addView(label(22 * u.u, INK_SOFT).apply { text = value; ellipsize = android.text.TextUtils.TruncateAt.END; maxWidth = u(420) })
        addView(row, LinearLayout.LayoutParams(-1, u(68)))
    }

    private fun pick(title: String, options: List<String>, current: Int, set: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(options.toTypedArray(), current) { d, i -> set(i); d.dismiss(); build() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun ask(title: String, now: String, set: (String) -> Unit) {
        val field = EditText(this).apply {
            setText(now)
            setSelection(now.length)
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(24))
        }
        val box = FrameLayout(this).apply { setPadding(units(24), units(8), units(24), 0); addView(field) }
        AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton("Save") { _, _ -> set(field.text.toString().trim()); build() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun preview(which: String) = startActivity(Intent(this, HomeActivity::class.java).putExtra(which, true))

    private fun isHome() = packageManager
        .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName == packageName

    private fun askLocation() {
        // After a "don't ask again" Android stays silent, so send the driver to its own settings
        val permission = Manifest.permission.ACCESS_FINE_LOCATION
        if (prefs.store.getBoolean(ASKED, false) && !shouldShowRequestPermissionRationale(permission)) return appDetails()
        prefs.store.edit().putBoolean(ASKED, true).apply()
        requestPermissions(arrayOf(permission, Manifest.permission.ACCESS_COARSE_LOCATION), 1)
    }

    private fun appDetails() {
        Apps.open(this, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun pickFile(type: String, code: Int) = try {
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE), code)
    } catch (e: android.content.ActivityNotFoundException) {
        toast("Install a file manager on this unit first, then try again.")
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (result != RESULT_OK) return
        thread {
            val ok = try {
                if (code == PICK_PHOTO) savePhoto(uri) else saveSound(uri)
            } catch (e: Exception) { // unreadable, or the USB stick was pulled out
                false
            } catch (e: OutOfMemoryError) {
                false
            }
            runOnUiThread {
                if (ok && code == PICK_SOUND) prefs.sound = Prefs.SOUND_OWN
                if (!ok) toast("That file could not be read. Try another one.")
                if (!isDestroyed) build()
            }
        }
    }

    /** Files go through a temporary copy so a failed read never replaces what was working. */
    private fun copy(uri: Uri): File {
        val temp = File(cacheDir, "incoming")
        contentResolver.openInputStream(uri)!!.use { i -> temp.outputStream().use { i.copyTo(it) } }
        return temp
    }

    private fun savePhoto(uri: Uri): Boolean {
        val temp = copy(uri)
        val picture = CarPhoto.load(temp) ?: return false
        temp.outputStream().use { CarPhoto.prepare(picture).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        return temp.renameTo(prefs.carPhoto)
    }

    private fun saveSound(uri: Uri): Boolean {
        val temp = copy(uri)
        val player = android.media.MediaPlayer()
        try {
            player.setDataSource(temp.path)
            player.prepare() // throws if this unit cannot play it
        } finally {
            player.release()
        }
        return temp.renameTo(prefs.ownSound)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private companion object {
        const val PICK_PHOTO = 1
        const val PICK_SOUND = 2
        const val ASKED = "askedLocation"
    }
}
