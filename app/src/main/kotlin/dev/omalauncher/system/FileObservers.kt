package dev.omalauncher.system

import android.os.Build
import android.os.FileObserver
import java.io.File

internal fun observeDir(
    dir: File,
    mask: Int,
    onEvent: (Int, String?) -> Unit,
): FileObserver =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        object : FileObserver(dir, mask) {
            override fun onEvent(
                event: Int,
                path: String?,
            ) = onEvent(event, path)
        }
    } else {
        @Suppress("DEPRECATION")
        object : FileObserver(dir.path, mask) {
            override fun onEvent(
                event: Int,
                path: String?,
            ) = onEvent(event, path)
        }
    }
