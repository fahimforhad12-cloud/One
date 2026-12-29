package app.sawari.launcher

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import kotlin.concurrent.thread

class AppEntry(val name: String, val component: ComponentName, val icon: Drawable)

object Apps {
    fun load(c: Context): List<AppEntry> {
        val pm = c.packageManager
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != c.packageName }
            .map { AppEntry(it.loadLabel(pm).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name), it.loadIcon(pm)) }
            .sortedBy { it.name.lowercase() }
    }

    fun open(c: Context, name: ComponentName): Boolean = open(
        c, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    )

    fun open(c: Context, i: Intent): Boolean = try {
        c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) { // uninstalled, disabled, or not open to other apps
        false
    }
}

/** Full-screen grid of every app, also used to choose an app for a dock button. */
@SuppressLint("ViewConstructor")
class AppsPanel(context: Context, u: Units, heading: String, onBack: () -> Unit, onPick: (AppEntry) -> Unit) :
    LinearLayout(context) {
    private var closed = false

    init {
        orientation = VERTICAL
        setBackgroundColor(0xFF0B1118.toInt())
        isClickable = true
        val head = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(ImageView(context).apply {
            setImageDrawable(Icon(Icon.BACK))
            setPadding(u(18), u(18), u(18), u(18))
            contentDescription = "Back"
            pressable(u(18).toFloat())
            setOnClickListener { onBack() }
        }, LayoutParams(u(72), u(72)))
        head.addView(context.label(30 * u.u, INK, Fonts.bold).apply { text = heading })
        addView(head, LayoutParams(-1, u(72)).apply { setMargins(u(12), u(12), u(12), u(4)) })

        val grid = GridView(context).apply {
            numColumns = (u.uw / 150).toInt()
            setPadding(u(20), 0, u(20), u(20))
            clipToPadding = false
            verticalSpacing = u(8)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
        }
        val body = FrameLayout(context)
        body.addView(grid)
        val note = context.label(22 * u.u, INK_SOFT).apply { text = "Loading your apps…" }
        body.addView(note, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        addView(body, LayoutParams(-1, 0, 1f))

        thread {
            val apps = Apps.load(context)
            Handler(Looper.getMainLooper()).post {
                if (closed) return@post
                if (apps.isEmpty()) note.text = "No apps installed yet" else body.removeView(note)
                grid.adapter = Tiles(u, apps)
                grid.setOnItemClickListener { _, _, i, _ -> onPick(apps[i]) }
                grid.requestFocus()
            }
        }
    }

    override fun onDetachedFromWindow() {
        closed = true
        super.onDetachedFromWindow()
    }

    private class Tiles(val u: Units, val apps: List<AppEntry>) : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(i: Int) = apps[i]
        override fun getItemId(i: Int) = i.toLong()

        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val v = old as? LinearLayout ?: LinearLayout(parent.context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                layoutParams = ViewGroup.LayoutParams(-1, u(132))
                addView(ImageView(context), LayoutParams(u(68), u(68)))
                addView(context.label(19 * u.u).apply {
                    gravity = Gravity.CENTER
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(u(6), u(10), u(6), 0)
                }, LayoutParams(-1, -2))
            }
            (v.getChildAt(0) as ImageView).setImageDrawable(apps[i].icon)
            (v.getChildAt(1) as android.widget.TextView).text = apps[i].name
            return v
        }
    }
}
