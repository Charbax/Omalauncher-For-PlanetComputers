package dev.omalauncher.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import dev.omalauncher.theme.Palette
import androidx.compose.ui.unit.dp
import dev.omalauncher.R
import dev.omalauncher.system.StayAwake

@Composable
fun StayAwakeOverlay(
    stayAwake: StayAwake,
    activity: Activity,
) {
    val keepOn = stayAwake.keepScreenOn
    val blackout = stayAwake.blackout

    LaunchedEffect(keepOn) {
        if (keepOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(blackout) {
        val attrs = activity.window.attributes
        attrs.screenBrightness =
            if (blackout) {
                0.01f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        activity.window.attributes = attrs
    }

    DisposableEffect(activity) {
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val attrs = activity.window.attributes
            if (attrs.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                activity.window.attributes = attrs
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (blackout) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { stayAwake.wakeFromBlackout() },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BasicText(
                        stringResource(R.string.awake_blackout_title),
                        style = Mono.copy(color = Color(0xFF444444), fontSize = TextSize.Small),
                    )
                    BasicText(
                        stringResource(R.string.awake_blackout_hint),
                        style = Mono.copy(color = Color(0xFF2B2B2B), fontSize = TextSize.Small),
                    )
                }
            }
        }

        val message = stayAwake.toastText
        val accentColor =
            when (stayAwake.toastKind) {
                StayAwake.ToastKind.Awake -> Palette.green
                StayAwake.ToastKind.DisplayOff -> Palette.accent
                StayAwake.ToastKind.Neutral -> Palette.muted
            }

        AnimatedVisibility(
            visible = message != null && !blackout,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 12.dp),
        ) {
            if (message != null) {
                val shape = RoundedCornerShape(8.dp)
                Row(
                    Modifier
                        .background(Palette.background.copy(alpha = 0.94f), shape)
                        .border(1.dp, accentColor, shape)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BasicText(
                        text =
                            when (stayAwake.toastKind) {
                                StayAwake.ToastKind.Awake -> "●"
                                StayAwake.ToastKind.DisplayOff -> "◐"
                                StayAwake.ToastKind.Neutral -> "○"
                            },
                        style = Mono.copy(color = accentColor, fontSize = TextSize.Small),
                    )
                    BasicText(
                        text = message,
                        style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small),
                    )
                }
            }
        }
    }
}
