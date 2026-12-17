package dev.omalauncher.ui.settings

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.omalauncher.R
import dev.omalauncher.Runtime
import dev.omalauncher.system.NearbyWifi
import dev.omalauncher.system.WifiGuard
import dev.omalauncher.ui.ActionsRow
import dev.omalauncher.ui.BracketAction
import dev.omalauncher.ui.LocalPanelScrollEnd
import dev.omalauncher.ui.Mono
import dev.omalauncher.ui.OverlayPanel
import dev.omalauncher.theme.Palette
import dev.omalauncher.ui.ReadingWidth
import dev.omalauncher.ui.TextSize
import dev.omalauncher.ui.card

@Composable
fun WifiGuardScreen(
    runtime: Runtime,
    onDismiss: () -> Unit,
) {
    val guard = runtime.wifiGuard
    val context = LocalContext.current
    var pinningSsid by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val requestLocation =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            guard.refreshNow(triggerScan = true)
        }

    fun openAndroidWifiSettings() {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    LaunchedEffect(Unit) {
        guard.refreshNow(triggerScan = true)
    }

    OverlayPanel(stringResource(R.string.wifi_guard_screen_title), onDismiss, contentWidth = ReadingWidth, scrollsUnderBars = true) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = LocalPanelScrollEnd.current,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "master") {
                SwitchRow(
                    title = stringResource(R.string.wifi_guard_title),
                    status =
                        if (guard.enabled) {
                            stringResource(R.string.wifi_guard_on_detail, guard.recoveryCount, guard.radioResetCount)
                        } else {
                            stringResource(R.string.wifi_guard_off)
                        },
                    on = guard.enabled,
                    turnOn = { guard.updateEnabled(true) },
                    turnOff = { guard.updateEnabled(false) },
                )
            }

            item(key = "live-status") {
                val st = guard.status
                val band =
                    when {
                        !st.connected -> ""
                        WifiGuard.is24Ghz(st.freqMhz) -> "2.4 GHz"
                        WifiGuard.is5Ghz(st.freqMhz) -> "5 GHz"
                        else -> "${st.freqMhz} MHz"
                    }
                val detail =
                    when {
                        !st.wifiEnabled -> stringResource(R.string.wifi_guard_status_off)
                        st.connected ->
                            stringResource(
                                R.string.wifi_guard_status_connected,
                                st.ssid ?: "Wi-Fi",
                                band,
                                st.freqMhz,
                                st.rssi,
                            )
                        else -> stringResource(R.string.wifi_guard_status_disconnected)
                    }
                val accentColor =
                    when {
                        st.connected && WifiGuard.is24Ghz(st.freqMhz) -> Palette.accent
                        st.connected && WifiGuard.is5Ghz(st.freqMhz) -> Palette.red
                        else -> Palette.muted
                    }
                Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText(stringResource(R.string.wifi_guard_status_title), style = Mono.copy(fontSize = TextSize.Item))
                    BasicText(detail, style = Mono.copy(color = accentColor, fontSize = TextSize.Small))
                    if (st.connected && !st.bssid.isNullOrBlank()) {
                        BasicText(
                            stringResource(R.string.wifi_guard_bssid_label, st.bssid),
                            style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BracketAction(
                            label = stringResource(R.string.wifi_guard_recover_now),
                            color = if (guard.busy) Palette.muted else Palette.accent,
                            onClick = { if (!guard.busy) guard.recoverNow(forceRadioReset = false) },
                        )
                        BracketAction(
                            label = stringResource(R.string.wifi_guard_reset_radio),
                            color = if (guard.busy) Palette.muted else Palette.red,
                            onClick = { if (!guard.busy) guard.recoverNow(forceRadioReset = true) },
                        )
                    }
                }
            }

            if (!guard.hasLocationPermission) {
                item(key = "location-perm") {
                    ActionsRow(
                        Modifier.card(),
                        actions = {
                            BracketAction(
                                label = stringResource(R.string.wifi_guard_grant_location),
                                color = Palette.accent,
                                onClick = { requestLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                            )
                        },
                    ) {
                        Column {
                            BasicText(stringResource(R.string.wifi_guard_location_title), style = Mono.copy(fontSize = TextSize.Item))
                            BasicText(stringResource(R.string.wifi_guard_location_note), style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
                        }
                    }
                }
            }

            guard.lastNotice?.let { notice ->
                item(key = "notice") {
                    Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicText(notice, style = Mono.copy(color = if (guard.needsForgetSsid != null) Palette.red else Palette.accent, fontSize = TextSize.Small))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (guard.needsForgetSsid != null) {
                                BracketAction(
                                    label = stringResource(R.string.wifi_guard_open_settings),
                                    color = Palette.accent,
                                    onClick = { openAndroidWifiSettings() },
                                )
                            }
                            BracketAction(
                                label = stringResource(R.string.wifi_guard_dismiss),
                                color = Palette.muted,
                                onClick = { guard.clearNotice() },
                            )
                        }
                    }
                }
            }

            if (guard.pinned.isNotEmpty()) {
                item(key = "pinned-header") {
                    BasicText(
                        stringResource(R.string.wifi_guard_pinned_title, guard.pinned.size),
                        style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(guard.pinned, key = { "pinned:${it.ssid}" }) { entry ->
                    ActionsRow(
                        Modifier.card(),
                        actions = {
                            BracketAction(
                                label = stringResource(R.string.wifi_guard_unpin),
                                color = Palette.red,
                                onClick = { if (!guard.busy) guard.unpin(entry.ssid) },
                            )
                        },
                    ) {
                        Column {
                            BasicText(entry.ssid, style = Mono.copy(fontSize = TextSize.Item), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicText(
                                stringResource(R.string.wifi_guard_pinned_bssid, entry.bssid),
                                style = Mono.copy(color = Palette.accent, fontSize = TextSize.Small),
                            )
                        }
                    }
                }
            }

            item(key = "nearby-header") {
                ActionsRow(
                    Modifier.padding(top = 6.dp),
                    actions = {
                        BracketAction(
                            label = stringResource(if (guard.busy) R.string.wifi_guard_scanning else R.string.wifi_guard_scan),
                            color = if (guard.busy) Palette.muted else Palette.accent,
                            onClick = { if (!guard.busy) guard.refreshNow(triggerScan = true) },
                        )
                    },
                ) {
                    Column {
                        BasicText(stringResource(R.string.wifi_guard_nearby_title), style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item))
                        BasicText(stringResource(R.string.wifi_guard_nearby_note), style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
                    }
                }
            }

            if (guard.nearby.isEmpty()) {
                item(key = "nearby-empty") {
                    BasicText(
                        stringResource(
                            if (guard.hasLocationPermission) R.string.wifi_guard_no_networks else R.string.wifi_guard_location_note,
                        ),
                        style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(guard.nearby, key = { "nearby:${it.ssid}" }) { net ->
                    NearbyWifiRow(
                        net = net,
                        expanded = pinningSsid == net.ssid,
                        password = password,
                        showPassword = showPassword,
                        busy = guard.busy,
                        onToggleExpand = {
                            if (pinningSsid == net.ssid) {
                                pinningSsid = null
                            } else {
                                pinningSsid = net.ssid
                                password = ""
                                showPassword = false
                            }
                        },
                        onPasswordChange = { password = it },
                        onToggleShowPassword = { showPassword = !showPassword },
                        onOpenWifiSettings = { openAndroidWifiSettings() },
                        onPin = {
                            val bssid = net.best24Bssid ?: return@NearbyWifiRow
                            guard.pin24Ghz(net.ssid, password, bssid, net.isOpen)
                            pinningSsid = null
                            password = ""
                        },
                        onUnpin = { guard.unpin(net.ssid) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NearbyWifiRow(
    net: NearbyWifi,
    expanded: Boolean,
    password: String,
    showPassword: Boolean,
    busy: Boolean,
    onToggleExpand: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleShowPassword: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onPin: () -> Unit,
    onUnpin: () -> Unit,
) {
    val badges =
        buildList {
            if (net.best24Bssid != null) add("2.4 GHz · ${net.best24FreqMhz} MHz · ${net.best24Rssi} dBm") else add("5 GHz only")
            if (net.has5Ghz && net.best24Bssid != null) add("dual-band")
            if (net.pinned != null) add("locked 2.4 GHz")
            else if (net.ownedBySystemSettings) add("saved in Android")
        }.joinToString(" · ")

    Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionsRow(
            actions = {
                when {
                    net.pinned != null ->
                        BracketAction(
                            label = stringResource(R.string.wifi_guard_unpin),
                            color = Palette.red,
                            onClick = { if (!busy) onUnpin() },
                        )
                    net.best24Bssid != null ->
                        BracketAction(
                            label = stringResource(if (expanded) R.string.wifi_guard_cancel else R.string.wifi_guard_pin_24),
                            color = if (expanded) Palette.muted else Palette.accent,
                            onClick = { if (!busy) onToggleExpand() },
                        )
                }
            },
        ) {
            Column {
                BasicText(net.ssid, style = Mono.copy(fontSize = TextSize.Item), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(
                    badges,
                    style = Mono.copy(color = if (net.pinned != null) Palette.accent else Palette.muted, fontSize = TextSize.Small),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (expanded && net.best24Bssid != null) {
            if (net.ownedBySystemSettings) {
                BasicText(
                    stringResource(R.string.wifi_guard_forget_hint, net.ssid),
                    style = Mono.copy(color = Palette.red, fontSize = TextSize.Small),
                )
                BracketAction(
                    label = stringResource(R.string.wifi_guard_open_settings),
                    color = Palette.accent,
                    onClick = onOpenWifiSettings,
                )
            }
            if (!net.isOpen) {
                Row(
                    Modifier.fillMaxWidth().card(padding = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.weight(1f)) {
                        BasicTextField(
                            value = password,
                            onValueChange = onPasswordChange,
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            textStyle = Mono.copy(fontSize = TextSize.Item),
                            cursorBrush = SolidColor(Palette.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (password.isEmpty()) {
                            BasicText(
                                stringResource(R.string.wifi_guard_password_hint),
                                style = Mono.copy(color = Palette.muted, fontSize = TextSize.Item),
                            )
                        }
                    }
                    BracketAction(
                        label = stringResource(if (showPassword) R.string.wifi_guard_hide else R.string.wifi_guard_show),
                        color = Palette.muted,
                        onClick = onToggleShowPassword,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val canSubmit = !busy && (net.isOpen || password.length >= 8)
                BracketAction(
                    label = stringResource(R.string.wifi_guard_lock_confirm),
                    color = if (canSubmit) Palette.accent else Palette.muted,
                    onClick = { if (canSubmit) onPin() },
                )
            }
        }
    }
}
