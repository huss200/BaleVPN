package ai.bale.proxy

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/**
 * Common parent for every Activity in the app. Provides the action-bar overflow
 * menu (About / TCP debug / View app logs) and the session-once floating
 * bilingual welcome banner + Instagram helper.
 */
abstract class BaseActivity : AppCompatActivity() {

    protected companion object {
        const val MENU_ABOUT     = 1001
        const val MENU_TCP_DEBUG = 1002
        const val MENU_APP_LOGS  = 1003
        const val DEV_NAME       = "Hussein Ali"
        const val DEV_IG_HANDLE  = "pt2b"
        const val DEV_IG_URL     = "https://instagram.com/pt2b"
        const val ABOUT_REPO     = "https://github.com/huss200/BaleVPN"
        const val ABOUT_LATEST   = "https://github.com/huss200/BaleVPN/releases/latest"
        @Volatile
        private var welcomeShown = false
    }

    override fun onResume() {
        super.onResume()
        if (!welcomeShown) {
            welcomeShown = true
            window.decorView.post {
                if (!isFinishing && !isDestroyed) {
                    showWelcomeBanner()
                }
            }
        }
    }

    private fun showWelcomeBanner() {
        val root = findViewById<ViewGroup>(android.R.id.content) ?: return
        val dp = resources.displayMetrics.density

        val banner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val hPad = (16 * dp).toInt()
            val vPad = (12 * dp).toInt()
            setPadding(hPad, vPad, hPad, vPad)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE1E293B"))
                cornerRadius = 16 * dp
                setStroke((1 * dp).toInt().coerceAtLeast(1), Color.parseColor("#6638BDF8"))
            }
            elevation = 8 * dp
            isClickable = true
            isFocusable = true
        }

        banner.addView(TextView(this).apply {
            text = "مرحباً بك في Bale VPN • تطوير: $DEV_NAME (@$DEV_IG_HANDLE)"
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        banner.addView(TextView(this).apply {
            text = "Welcome to Bale VPN • By $DEV_NAME (@$DEV_IG_HANDLE)"
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            setPadding(0, (3 * dp).toInt(), 0, 0)
        })

        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL,
        ).apply {
            val side = (16 * dp).toInt()
            val top = (12 * dp).toInt()
            setMargins(side, top, side, 0)
        }

        root.addView(banner, lp)
        banner.alpha = 0f
        banner.translationY = -24 * dp
        banner.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(260L)
            .start()

        var dismissed = false
        val dismiss = {
            if (!dismissed) {
                dismissed = true
                banner.animate()
                    .alpha(0f)
                    .translationY(-24 * dp)
                    .setDuration(280L)
                    .withEndAction { (banner.parent as? ViewGroup)?.removeView(banner) }
                    .start()
            }
        }

        banner.setOnClickListener {
            dismiss()
            openInstagram()
        }
        Handler(Looper.getMainLooper()).postDelayed({ dismiss() }, 3200L)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, MENU_ABOUT,     0, "About")
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        menu.add(0, MENU_TCP_DEBUG, 0, tcpDebugTitle())
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        menu.add(0, MENU_APP_LOGS,  0, "View app logs")
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        // Refresh the TCP-debug item's title every time the menu is opened so it
        // reflects the current toggle state without us having to invalidate it
        // from random places that flip the flag.
        menu.findItem(MENU_TCP_DEBUG)?.title = tcpDebugTitle()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        MENU_ABOUT -> { showAboutDialog(); true }
        MENU_TCP_DEBUG -> {
            BaleServerService.debug = !BaleServerService.debug
            invalidateOptionsMenu()
            Toast.makeText(this,
                "TCP debug ${if (BaleServerService.debug) "ON" else "OFF"}",
                Toast.LENGTH_SHORT).show()
            true
        }
        MENU_APP_LOGS -> { showAppLogsDialog(); true }
        else -> super.onOptionsItemSelected(item)
    }

    private fun tcpDebugTitle(): String =
        "TCP debug " + if (BaleServerService.debug) "ON" else "OFF"

    // ── About ────────────────────────────────────────────────────────────────

    private fun showAboutDialog() {
        val dp  = resources.displayMetrics.density
        val pad = (24 * dp).toInt()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, (8 * dp).toInt())
            gravity = Gravity.CENTER_HORIZONTAL
        }

        layout.addView(TextView(this).apply {
            text     = "مرحباً بك في تطبيق Bale VPN\nتطوير: $DEV_NAME"
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            gravity  = Gravity.CENTER_HORIZONTAL
            setPadding(0, 0, 0, (6 * dp).toInt())
        })
        layout.addView(TextView(this).apply {
            text     = "Welcome to Bale VPN\nDeveloped by $DEV_NAME"
            textSize = 14f
            alpha    = 0.85f
            gravity  = Gravity.CENTER_HORIZONTAL
            setPadding(0, 0, 0, (16 * dp).toInt())
        })
        layout.addView(TextView(this).apply {
            text     = "Instagram / إنستغرام:"
            textSize = 13f
            gravity  = Gravity.CENTER_HORIZONTAL
            setPadding(0, 0, 0, (4 * dp).toInt())
        })
        layout.addView(TextView(this).apply {
            text       = "@$DEV_IG_HANDLE"
            textSize   = 15f
            typeface   = Typeface.MONOSPACE
            gravity    = Gravity.CENTER_HORIZONTAL
            paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            setTextColor(ContextCompat.getColor(context, android.R.color.holo_blue_dark))
            setOnClickListener { openInstagram() }
        })
        layout.addView(TextView(this).apply {
            text     = "GitHub Repository / مستودع المشروع:"
            textSize = 13f
            gravity  = Gravity.CENTER_HORIZONTAL
            setPadding(0, (16 * dp).toInt(), 0, (4 * dp).toInt())
        })
        layout.addView(TextView(this).apply {
            text       = ABOUT_REPO
            textSize   = 13f
            typeface   = Typeface.MONOSPACE
            gravity    = Gravity.CENTER_HORIZONTAL
            paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            setTextColor(ContextCompat.getColor(context, android.R.color.holo_blue_dark))
            setOnClickListener { openUrl(ABOUT_REPO) }
        })
        layout.addView(TextView(this).apply {
            text     = "Latest APK / أحدث الإصدارات:"
            textSize = 13f
            gravity  = Gravity.CENTER_HORIZONTAL
            setPadding(0, (16 * dp).toInt(), 0, (4 * dp).toInt())
        })
        layout.addView(TextView(this).apply {
            text       = ABOUT_LATEST
            textSize   = 13f
            typeface   = Typeface.MONOSPACE
            gravity    = Gravity.CENTER_HORIZONTAL
            paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            setTextColor(ContextCompat.getColor(context, android.R.color.holo_blue_dark))
            setOnClickListener { openUrl(ABOUT_LATEST) }
        })
        layout.addView(TextView(this).apply {
            text     = "Version ${appVersion()}"
            textSize = 12f
            alpha    = 0.6f
            gravity  = Gravity.CENTER_HORIZONTAL
            setPadding(0, (20 * dp).toInt(), 0, 0)
        })

        AlertDialog.Builder(this)
            .setTitle("About ${getString(R.string.app_name)}")
            .setView(layout)
            .setPositiveButton("Close", null)
            .show()
    }

    // ── App logs ─────────────────────────────────────────────────────────────

    private fun showAppLogsDialog() {
        val logs = readLogs()
        val dp   = resources.displayMetrics.density
        val pad  = (12 * dp).toInt()

        val tv = TextView(this).apply {
            text     = logs
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setTextIsSelectable(true)
            setPadding(pad, pad, pad, pad)
        }
        val scroll = ScrollView(this).apply {
            addView(tv)
            // Auto-scroll to bottom (most recent entries) once laid out.
            post { fullScroll(ScrollView.FOCUS_DOWN) }
        }

        AlertDialog.Builder(this)
            .setTitle("App logs")
            .setView(scroll)
            .setPositiveButton("Copy") { _, _ ->
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("BaleProxy logs", logs))
                Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    /** Read the last ~500 lines of logcat for this process, filtered to only
     *  the tags we use. Without the tag filter, the dialog is dominated by
     *  framework UI noise (TextView, InsetsController, ActivityThread,
     *  WindowOnBackDispatcher, ImeTracker, etc.) that's irrelevant to the
     *  app's behaviour. The trailing `*:S` silences every other tag. */
    private fun readLogs(): String =
        try {
            Runtime.getRuntime()
                .exec(arrayOf(
                    "logcat", "-d", "-t", "500",
                    "BaleProxy:V", "BaleVPN:V", "ContactsActivity:V", "UserCache:V",
                    "nat:V", "tcp-session:V", "udp-session:V", "socks5:V",
                    "*:S"
                ))
                .inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            "Failed to read logs: ${e.message}"
        }

    // ── Helpers (used by the About dialog and shareable with subclasses) ─────

    protected fun appVersion(): String =
        try {
            val info = packageManager.getPackageInfo(packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                info.longVersionCode
            else
                @Suppress("DEPRECATION") info.versionCode.toLong()
            "${info.versionName} ($code)"
        } catch (_: Exception) { "unknown" }

    protected fun sendEmail(address: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address")).apply {
            putExtra(Intent.EXTRA_SUBJECT, "${getString(R.string.app_name)} feedback")
        }
        try { startActivity(intent) }
        catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No email app installed; address: $address", Toast.LENGTH_LONG).show()
        }
    }

    protected fun openInstagram() {
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse("http://instagram.com/_u/$DEV_IG_HANDLE"))
            .setPackage("com.instagram.android")
        try {
            startActivity(appIntent)
        } catch (_: ActivityNotFoundException) {
            openUrl(DEV_IG_URL)
        }
    }

    protected fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No browser installed; URL: $url", Toast.LENGTH_LONG).show()
        }
    }
}
