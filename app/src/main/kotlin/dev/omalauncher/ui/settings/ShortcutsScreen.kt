package dev.omalauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import dev.omalauncher.system.ShortcutBindings
import dev.omalauncher.system.ShortcutTarget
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
fun ShortcutsScreen(
    runtime: Runtime,
    onDismiss: () -> Unit,
) {
    val store = runtime.shortcuts
    val bindings = store.bindings
    var pickingKey by remember { mutableStateOf<Char?>(null) }
    var targets by remember { mutableStateOf<List<ShortcutTarget>>(emptyList()) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        targets = store.loadTargets(runtime)
    }

    val filtered =
        remember(targets, query) {
            val needle = query.trim().lowercase()
            targets.filter { needle.isEmpty() || it.label.lowercase().contains(needle) || it.subtitle.lowercase().contains(needle) }
        }

    OverlayPanel(stringResource(R.string.shortcuts_title), onDismiss, contentWidth = ReadingWidth, scrollsUnderBars = true) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = LocalPanelScrollEnd.current,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "intro") {
                Column(Modifier.card(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(stringResource(R.string.shortcuts_builtin_title), style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item))
                    BasicText(stringResource(R.string.shortcuts_builtin_list), style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
                }
            }
            item(key = "custom-header") {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        stringResource(R.string.shortcuts_custom_title),
                        Modifier.weight(1f),
                        style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item),
                    )
                    BracketAction(stringResource(R.string.shortcuts_reset), Palette.muted, onClick = store::resetDefaults)
                }
            }
            if (bindings.isEmpty()) {
                item(key = "empty") {
                    BasicText(stringResource(R.string.shortcuts_empty), style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
                }
            } else {
                items(bindings.entries.toList(), key = { "bind-${it.key}" }) { (letter, targetId) ->
                    ActionsRow(
                        Modifier.card(padding = 12.dp),
                        actions = {
                            BracketAction(stringResource(R.string.shortcuts_remove), Palette.red) { store.remove(letter) }
                        },
                    ) {
                        Column {
                            BasicText(
                                stringResource(R.string.shortcuts_combo, letter.toString()),
                                style = Mono.copy(color = Palette.green, fontSize = TextSize.Item),
                            )
                            BasicText(
                                store.describe(targetId, runtime),
                                style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            item(key = "add-key-header") {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicText(
                        stringResource(R.string.shortcuts_pick_key),
                        style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (letter in ShortcutBindings.ALLOWED_KEYS) {
                            val selected = pickingKey == letter
                            val used = letter in bindings
                            Box(
                                Modifier
                                    .background(if (selected) Palette.accent.copy(alpha = 0.25f) else Palette.surface)
                                    .clickable {
                                        pickingKey = if (selected) null else letter
                                        query = ""
                                    }.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                BasicText(
                                    letter.toString(),
                                    style =
                                        Mono.copy(
                                            color =
                                                when {
                                                    selected -> Palette.accent
                                                    used -> Palette.green
                                                    else -> Palette.foreground
                                                },
                                            fontSize = TextSize.Item,
                                        ),
                                )
                            }
                        }
                    }
                }
            }
            val activeKey = pickingKey
            if (activeKey != null) {
                item(key = "pick-target-search") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicText(
                            stringResource(R.string.shortcuts_pick_target, activeKey.toString()),
                            style = Mono.copy(color = Palette.green, fontSize = TextSize.Small),
                        )
                        Row(Modifier.card(padding = 10.dp), verticalAlignment = Alignment.CenterVertically) {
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
                }
                items(filtered, key = { "target-${it.id}" }) { target ->
                    Row(
                        Modifier.card(padding = 12.dp, onClick = {
                            store.bind(activeKey, target.id)
                            pickingKey = null
                            query = ""
                        }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            BasicText(target.label, style = Mono.copy(fontSize = TextSize.Item), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicText(target.subtitle, style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BasicText(stringResource(R.string.shortcuts_bind), style = Mono.copy(color = Palette.accent, fontSize = TextSize.Small))
                    }
                }
            }
            item(key = "tail") { Spacer(Modifier.height(6.dp)) }
        }
    }
}
