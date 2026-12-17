package dev.omalauncher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.omalauncher.R
import dev.omalauncher.Runtime
import dev.omalauncher.system.SleepableApp
import dev.omalauncher.ui.ActionsRow
import dev.omalauncher.ui.BracketAction
import dev.omalauncher.ui.ClearTextButton
import dev.omalauncher.ui.LocalPanelScrollEnd
import dev.omalauncher.ui.Mono
import dev.omalauncher.ui.OverlayPanel
import dev.omalauncher.theme.Palette
import dev.omalauncher.ui.ReadingWidth
import dev.omalauncher.ui.TextSize
import dev.omalauncher.ui.card

@Composable
fun BackgroundSleepScreen(
    runtime: Runtime,
    onDismiss: () -> Unit,
) {
    val sleeper = runtime.backgroundSleeper
    var apps by remember { mutableStateOf<List<SleepableApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = sleeper.loadApps()
        loading = false
    }

    val excluded = sleeper.excludedPackages
    val filtered =
        remember(apps, excluded, query) {
            val needle = query.trim().lowercase()
            apps
                .filter { needle.isEmpty() || it.label.lowercase().contains(needle) || it.packageName.lowercase().contains(needle) }
                .sortedWith(compareByDescending<SleepableApp> { it.packageName in excluded }.thenBy { it.label.lowercase() })
        }

    OverlayPanel(stringResource(R.string.bg_sleep_title), onDismiss, contentWidth = ReadingWidth, scrollsUnderBars = true) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = LocalPanelScrollEnd.current,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "master") {
                SwitchRow(
                    title = stringResource(R.string.bg_sleep_master),
                    status =
                        stringResource(
                            if (sleeper.enabled) R.string.bg_sleep_master_on else R.string.bg_sleep_master_off,
                        ),
                    on = sleeper.enabled,
                    turnOn = { sleeper.updateEnabled(true) },
                    turnOff = { sleeper.updateEnabled(false) },
                )
            }
            item(key = "autorun") {
                SwitchRow(
                    title = stringResource(R.string.bg_sleep_autorun),
                    status =
                        stringResource(
                            if (sleeper.autoRunOnLaunch) R.string.bg_sleep_autorun_on else R.string.bg_sleep_autorun_off,
                        ),
                    on = sleeper.autoRunOnLaunch,
                    turnOn = { sleeper.updateAutoRunOnLaunch(true) },
                    turnOff = { sleeper.updateAutoRunOnLaunch(false) },
                )
            }
            item(key = "run-now") {
                val statusText =
                    when {
                        sleeper.running -> stringResource(R.string.bg_sleep_running)
                        sleeper.lastRunAt > 0L ->
                            stringResource(R.string.bg_sleep_last_result, sleeper.lastSleptCount, sleeper.lastFreedMb)
                        else -> stringResource(R.string.bg_sleep_never_ran)
                    }
                ActionsRow(
                    Modifier.card(),
                    actions = {
                        BracketAction(
                            label = stringResource(if (sleeper.running) R.string.bg_sleep_running else R.string.bg_sleep_run_now),
                            color = if (sleeper.running) Palette.muted else Palette.accent,
                            onClick = { if (!sleeper.running) sleeper.sleepNow() },
                        )
                    },
                ) {
                    Column {
                        BasicText(stringResource(R.string.bg_sleep_manual), style = Mono.copy(fontSize = TextSize.Item))
                        BasicText(statusText, style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
                    }
                }
            }
            if (runtime.wifiGuard.supported) {
                item(key = "wifi-guard") {
                    val guard = runtime.wifiGuard
                    SwitchRow(
                        title = stringResource(R.string.wifi_guard_title),
                        status =
                            if (guard.enabled) {
                                stringResource(R.string.wifi_guard_on, guard.recoveryCount)
                            } else {
                                stringResource(R.string.wifi_guard_off)
                            },
                        on = guard.enabled,
                        turnOn = { guard.updateEnabled(true) },
                        turnOff = { guard.updateEnabled(false) },
                    )
                }
            }
            item(key = "excluded-header") {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(
                        stringResource(R.string.bg_sleep_excluded_title, excluded.size),
                        style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item),
                    )
                    BasicText(
                        stringResource(R.string.bg_sleep_excluded_note),
                        style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
                    )
                }
            }
            item(key = "search") {
                Row(
                    Modifier.card(padding = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = Mono.copy(fontSize = TextSize.Item),
                            cursorBrush = SolidColor(Palette.accent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (query.isEmpty()) {
                                    BasicText(
                                        stringResource(R.string.bg_sleep_search_hint),
                                        style = Mono.copy(color = Palette.muted, fontSize = TextSize.Item),
                                    )
                                }
                                inner()
                            },
                        )
                    }
                    if (query.isNotEmpty()) ClearTextButton { query = "" }
                }
            }
            if (loading) {
                item(key = "loading") {
                    BasicText(
                        stringResource(R.string.settings_checking),
                        style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
                    )
                }
            } else if (filtered.isEmpty()) {
                item(key = "empty") {
                    BasicText(
                        stringResource(R.string.bg_sleep_no_matches),
                        style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
                    )
                }
            } else {
                items(filtered, key = { it.packageName }) { app ->
                    val keptAwake = app.packageName in excluded
                    Row(
                        Modifier.card(padding = 12.dp, onClick = { sleeper.toggleExcluded(app.packageName) }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            BasicText(
                                app.label,
                                style = Mono.copy(color = if (keptAwake) Palette.green else Palette.foreground, fontSize = TextSize.Item),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            BasicText(
                                app.packageName,
                                style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicText(
                            stringResource(if (keptAwake) R.string.bg_sleep_keep_awake else R.string.bg_sleep_will_sleep),
                            style = Mono.copy(color = if (keptAwake) Palette.green else Palette.muted, fontSize = TextSize.Small),
                        )
                    }
                }
            }
            item(key = "tail-space") { Spacer(Modifier.height(4.dp)) }
        }
    }
}
