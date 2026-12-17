package dev.omalauncher.system

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import dev.omalauncher.storage.LauncherData

object ImmersiveMode {
    private const val KEY = "immersive_fullscreen"
    private var loaded = false

    var enabled by mutableStateOf(false)
        private set

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        enabled = LauncherData.prefs(context).getBoolean(KEY, false)
    }

    fun set(
        context: Context,
        on: Boolean,
    ) {
        loaded = true
        enabled = on
        LauncherData.prefs(context).edit { putBoolean(KEY, on) }
    }

    fun toggle(context: Context) = set(context, !enabled)

    fun apply(
        activity: Activity,
        statusBarShown: Boolean,
    ) {
        val window = activity.window
        val decor = window.decorView
        val bars = WindowCompat.getInsetsController(window, decor)
        if (enabled) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                @Suppress("DEPRECATION")
                decor.systemUiVisibility =
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN
            }
        } else {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                @Suppress("DEPRECATION")
                decor.systemUiVisibility =
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            }
            bars.show(WindowInsetsCompat.Type.navigationBars())
            val status = WindowInsetsCompat.Type.statusBars()
            if (statusBarShown) {
                bars.show(status)
            } else {
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                bars.hide(status)
            }
        }
    }
}
