package app.sawari.launcher

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import java.io.File

class Swatch(val label: String, val color: Int)

/** Everything the driver can change, with its default. */
class Prefs(private val context: Context) {
    val store: SharedPreferences = context.getSharedPreferences("sawari", Context.MODE_PRIVATE)

    var driver by text("driver", "Fahim")
    var carName by text("carName", "")
    var paint by number("paint", 0)
    var light by number("light", 0)
    var sky by number("sky", 0)
    var sound by number("sound", SOUND_CHIME_VOICE)
    var welcome by number("welcome", WELCOME_EVERY)
    var goodbye by flag("goodbye", true)
    var miles by flag("miles", false)
    var hour24 by flag("hour24", false)
    var fullScreen by flag("fullScreen", false)

    val carPhoto get() = File(context.filesDir, "car.png")
    val ownSound get() = File(context.filesDir, "welcome_sound")

    /** The app chosen for a dock button, as a flattened component, or null for the default. */
    fun slot(i: Int): String? = store.getString("slot$i", null)
    fun setSlot(i: Int, component: String?) = store.edit().putString("slot$i", component).apply()

    private fun text(key: String, default: String) = Pref({ it.getString(key, default)!! }) { v -> putString(key, v) }
    private fun number(key: String, default: Int) = Pref({ it.getInt(key, default) }) { v -> putInt(key, v) }
    private fun flag(key: String, default: Boolean) = Pref({ it.getBoolean(key, default) }) { v -> putBoolean(key, v) }

    class Pref<T>(val read: (SharedPreferences) -> T, val write: SharedPreferences.Editor.(T) -> Unit) {
        operator fun getValue(p: Prefs, k: Any?): T = read(p.store)
        operator fun setValue(p: Prefs, k: Any?, v: T) = p.store.edit().apply { write(v) }.apply()
    }

    companion object {
        const val SOUND_CHIME_VOICE = 0
        const val SOUND_CHIME = 1
        const val SOUND_VOICE = 2
        const val SOUND_OWN = 3
        const val WELCOME_EVERY = 0
        const val WELCOME_NEVER = 2

        val PAINTS = listOf(
            Swatch("Graphite", Color.rgb(98, 109, 118)),
            Swatch("Pearl white", Color.rgb(196, 203, 208)),
            Swatch("Black", Color.rgb(44, 49, 55)),
            Swatch("Red", Color.rgb(160, 34, 34)),
            Swatch("Blue", Color.rgb(36, 82, 140)),
            Swatch("Green", Color.rgb(34, 88, 68)),
            Swatch("Sand", Color.rgb(166, 143, 108)),
        )
        val LIGHTS = listOf(
            Swatch("Amber", Color.rgb(255, 179, 92)),
            Swatch("Ice", Color.rgb(170, 224, 255)),
            Swatch("Mint", Color.rgb(120, 236, 186)),
            Swatch("Red", Color.rgb(255, 98, 84)),
            Swatch("Violet", Color.rgb(190, 160, 255)),
        )
        val SKIES = listOf("Follows the time", "Dawn", "Day", "Dusk", "Night")
        val SOUNDS = listOf("Chime and voice", "Chime only", "Voice only", "My own sound", "No sound")
        val WELCOMES = listOf("Every start", "After 10 minutes off", "Never")
    }
}
