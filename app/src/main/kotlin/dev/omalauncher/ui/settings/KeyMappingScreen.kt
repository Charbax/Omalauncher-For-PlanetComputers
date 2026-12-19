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
import androidx.compose.foundation.lazy.LazyListScope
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
import dev.omalauncher.system.DetectionSource
import dev.omalauncher.system.KeyAction
import dev.omalauncher.system.KeyRow
import dev.omalauncher.system.PlanetKeyEntry
import dev.omalauncher.system.PlanetKeyboardConfig
import dev.omalauncher.system.PlanetKeyboardLayout
import dev.omalauncher.system.PlanetKeyboards
import dev.omalauncher.system.PlanetModel
import dev.omalauncher.system.ShortcutBindings
import dev.omalauncher.system.ShortcutTarget
import dev.omalauncher.theme.Palette
import dev.omalauncher.ui.ActionsRow
import dev.omalauncher.ui.BracketAction
import dev.omalauncher.ui.ClearTextButton
import dev.omalauncher.ui.LocalPanelScrollEnd
import dev.omalauncher.ui.Mono
import dev.omalauncher.ui.OverlayPanel
import dev.omalauncher.ui.ReadingWidth
import dev.omalauncher.ui.TextSize
import dev.omalauncher.ui.card

enum class KeyMappingTab {
    Keyboard,
    Reference,
    Shortcuts,
}

@Composable
fun KeyMappingScreen(
    runtime: Runtime,
    initialTab: KeyMappingTab = KeyMappingTab.Keyboard,
    onDismiss: () -> Unit,
) {
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    val kb = runtime.planetKeyboard
    val store = runtime.shortcuts
    val bindings = store.bindings

    var layoutQuery by remember { mutableStateOf("") }
    var refQuery by remember { mutableStateOf("") }
    var pickingKey by remember { mutableStateOf<Char?>(null) }
    var targets by remember { mutableStateOf<List<ShortcutTarget>>(emptyList()) }
    var shortcutQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        kb.refreshDetection()
        targets = store.loadTargets(runtime)
    }

    val effectiveModel = kb.effectiveModel
    val activeLayout = kb.effectiveLayout
    val allLayouts = remember(effectiveModel) { PlanetKeyboards.layoutsFor(effectiveModel) }
    val filteredLayouts =
        remember(allLayouts, layoutQuery) {
            val needle = layoutQuery.trim().lowercase()
            allLayouts.filter {
                needle.isEmpty() ||
                    it.displayName.lowercase().contains(needle) ||
                    it.code.lowercase().contains(needle) ||
                    it.region.lowercase().contains(needle) ||
                    it.id.lowercase().contains(needle)
            }
        }
    val filteredTargets =
        remember(targets, shortcutQuery) {
            val needle = shortcutQuery.trim().lowercase()
            targets.filter { needle.isEmpty() || it.label.lowercase().contains(needle) || it.subtitle.lowercase().contains(needle) }
        }

    OverlayPanel(stringResource(R.string.key_mapping_title), onDismiss, contentWidth = ReadingWidth, scrollsUnderBars = true) {
        TabStrip(tab) { tab = it }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = LocalPanelScrollEnd.current,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (tab) {
                KeyMappingTab.Keyboard ->
                    keyboardTabItems(
                        kb = kb,
                        effectiveModel = effectiveModel,
                        activeLayout = activeLayout,
                        layouts = filteredLayouts,
                        totalLayouts = allLayouts.size,
                        query = layoutQuery,
                        onQuery = { layoutQuery = it },
                    )
                KeyMappingTab.Reference ->
                    referenceTabItems(
                        model = effectiveModel,
                        layout = activeLayout,
                        query = refQuery,
                        onQuery = { refQuery = it },
                    )
                KeyMappingTab.Shortcuts ->
                    shortcutsTabItems(
                        runtime = runtime,
                        store = store,
                        bindings = bindings,
                        pickingKey = pickingKey,
                        onPickKey = {
                            pickingKey = it
                            shortcutQuery = ""
                        },
                        query = shortcutQuery,
                        onQuery = { shortcutQuery = it },
                        filteredTargets = filteredTargets,
                    )
            }
            item(key = "tail") { Spacer(Modifier.height(6.dp)) }
        }
    }
}

@Composable
private fun TabStrip(
    selected: KeyMappingTab,
    onSelect: (KeyMappingTab) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val tabs =
            listOf(
                KeyMappingTab.Keyboard to R.string.key_mapping_tab_keyboard,
                KeyMappingTab.Reference to R.string.key_mapping_tab_reference,
                KeyMappingTab.Shortcuts to R.string.key_mapping_tab_shortcuts,
            )
        for ((entry, labelRes) in tabs) {
            val active = entry == selected
            Box(
                Modifier
                    .weight(1f)
                    .background(if (active) Palette.accent.copy(alpha = 0.22f) else Palette.surface)
                    .clickable { onSelect(entry) }
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    stringResource(labelRes),
                    style = Mono.copy(color = if (active) Palette.accent else Palette.foreground, fontSize = TextSize.Small),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun sourceLabel(source: DetectionSource): String =
    when (source) {
        DetectionSource.HARDWARE_BUILD -> stringResource(R.string.key_mapping_source_build)
        DetectionSource.INPUT_DEVICE -> stringResource(R.string.key_mapping_source_input)
        DetectionSource.KEY_CHARACTER_MAP -> stringResource(R.string.key_mapping_source_kcm)
        DetectionSource.SYSTEM_LOCALE -> stringResource(R.string.key_mapping_source_locale)
        DetectionSource.DEFAULT_FALLBACK -> stringResource(R.string.key_mapping_source_default)
        DetectionSource.NOT_DETECTED -> stringResource(R.string.key_mapping_source_none)
    }

private fun LazyListScope.keyboardTabItems(
    kb: PlanetKeyboardConfig,
    effectiveModel: PlanetModel,
    activeLayout: PlanetKeyboardLayout,
    layouts: List<PlanetKeyboardLayout>,
    totalLayouts: Int,
    query: String,
    onQuery: (String) -> Unit,
) {
    val det = kb.detected
    val detectedLayout = PlanetKeyboards.layout(det.layout.layoutId, det.model.model)
    val isManual = kb.selectedModel != null || kb.selectedLayoutId != null

    item(key = "detected-card") {
        Column(Modifier.card(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    stringResource(R.string.key_mapping_detected_title),
                    Modifier.weight(1f),
                    style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item),
                )
                BracketAction(stringResource(R.string.key_mapping_rescan), Palette.muted) { kb.refreshDetection() }
            }
            BasicText(
                stringResource(R.string.key_mapping_detected_model, det.model.model.displayName, sourceLabel(det.model.source)),
                style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small),
            )
            BasicText(
                if (det.model.inputDeviceName != null) {
                    stringResource(R.string.key_mapping_detected_input, det.model.inputDeviceName)
                } else {
                    stringResource(R.string.key_mapping_detected_input_none)
                },
                style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
            )
            BasicText(
                stringResource(R.string.key_mapping_detected_layout, detectedLayout.displayName, sourceLabel(det.layout.source)),
                style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small),
            )
            val modeLabel = stringResource(if (isManual) R.string.key_mapping_mode_manual else R.string.key_mapping_mode_auto)
            val activeText =
                if (effectiveModel == PlanetModel.STANDARD) {
                    stringResource(R.string.key_mapping_active_standard, effectiveModel.displayName, modeLabel)
                } else {
                    stringResource(R.string.key_mapping_active_summary, effectiveModel.displayName, activeLayout.displayName, modeLabel)
                }
            BasicText(
                activeText,
                Modifier.padding(top = 2.dp),
                style = Mono.copy(color = Palette.green, fontSize = TextSize.Small),
            )
        }
    }

    item(key = "model-picker") {
        Column(Modifier.card(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(stringResource(R.string.key_mapping_model_title), style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item))
            BasicText(stringResource(R.string.key_mapping_model_note), style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val options: List<Pair<PlanetModel?, String>> =
                    listOf(null to stringResource(R.string.key_mapping_model_auto, det.model.model.displayName)) +
                        PlanetModel.entries.map { it to it.displayName }
                for ((modelOpt, label) in options) {
                    val chosen = kb.selectedModel == modelOpt
                    Box(
                        Modifier
                            .background(if (chosen) Palette.accent.copy(alpha = 0.25f) else Palette.background)
                            .clickable { kb.selectModel(modelOpt) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        BasicText(
                            label,
                            style = Mono.copy(color = if (chosen) Palette.accent else Palette.foreground, fontSize = TextSize.Small),
                        )
                    }
                }
            }
        }
    }

    item(key = "layout-header") {
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText(
                stringResource(R.string.key_mapping_layout_title, totalLayouts),
                style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item),
            )
            BasicText(
                stringResource(R.string.key_mapping_layout_note),
                style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
            )
            SearchField(query, stringResource(R.string.key_mapping_layout_search_hint), onQuery)
        }
    }

    item(key = "layout-auto") {
        val autoSelected = kb.selectedLayoutId == null
        Row(
            Modifier.card(padding = 12.dp, onClick = { kb.selectLayout(null) }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                BasicText(
                    stringResource(R.string.key_mapping_layout_auto, detectedLayout.displayName),
                    style = Mono.copy(color = if (autoSelected) Palette.green else Palette.foreground, fontSize = TextSize.Item),
                )
                BasicText(
                    sourceLabel(det.layout.source),
                    style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
                )
            }
            if (autoSelected) {
                BasicText(stringResource(R.string.key_mapping_badge_active), style = Mono.copy(color = Palette.green, fontSize = TextSize.Small))
            }
        }
    }

    items(layouts, key = { "layout-${it.id}" }) { layout ->
        val manualSelected = kb.selectedLayoutId == layout.id
        val isEffective = activeLayout.id == layout.id
        val isDetected = det.layout.layoutId == layout.id
        Row(
            Modifier.card(padding = 12.dp, onClick = { kb.selectLayout(layout.id) }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .background(if (isEffective) Palette.accent.copy(alpha = 0.25f) else Palette.background)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                BasicText(
                    layout.code,
                    style = Mono.copy(color = if (isEffective) Palette.accent else Palette.foreground, fontSize = TextSize.Small),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                BasicText(
                    layout.displayName,
                    style = Mono.copy(color = if (manualSelected) Palette.green else Palette.foreground, fontSize = TextSize.Item),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub =
                    if (isDetected) {
                        "${layout.region} · ${stringResource(R.string.key_mapping_badge_detected)}"
                    } else {
                        layout.region
                    }
                BasicText(sub, style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (manualSelected) {
                BasicText(stringResource(R.string.key_mapping_badge_active), style = Mono.copy(color = Palette.green, fontSize = TextSize.Small))
            }
        }
    }
}

private fun LazyListScope.referenceTabItems(
    model: PlanetModel,
    layout: PlanetKeyboardLayout,
    query: String,
    onQuery: (String) -> Unit,
) {
    val needle = query.trim()
    val quick =
        layout.quickSymbols().filter { item ->
            needle.isEmpty() ||
                item.symbol.contains(needle, ignoreCase = true) ||
                item.name.contains(needle, ignoreCase = true) ||
                item.chord.contains(needle, ignoreCase = true)
        }
    val matchingEntries = layout.orderedKeys.filter { layout.matchesQuery(it, needle) }

    item(key = "ref-header") {
        Column(Modifier.card(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText(
                stringResource(R.string.key_mapping_ref_header, model.displayName, layout.displayName),
                style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item),
            )
            BasicText(
                stringResource(R.string.key_mapping_ref_nav_summary),
                style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small),
            )
            BasicText(
                stringResource(R.string.key_mapping_ref_launcher_note),
                style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
            )
        }
    }

    item(key = "ref-search") {
        SearchField(query, stringResource(R.string.key_mapping_ref_search_hint), onQuery)
    }

    if (quick.isNotEmpty()) {
        item(key = "ref-quick-symbols") {
            Column(Modifier.card(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(
                    stringResource(R.string.key_mapping_ref_terminal_title),
                    style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (sym in quick) {
                        Row(
                            Modifier
                                .background(Palette.background)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BasicText(sym.symbol, style = Mono.copy(color = Palette.green, fontSize = TextSize.Item))
                            BasicText(sym.chord, style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small))
                        }
                    }
                }
            }
        }
    }

    if (matchingEntries.isEmpty() && quick.isEmpty()) {
        item(key = "ref-empty") {
            BasicText(
                stringResource(R.string.key_mapping_ref_no_matches),
                style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
            )
        }
        return
    }

    val rowSections =
        listOf(
            KeyRow.NUM to R.string.key_mapping_ref_row_num,
            KeyRow.TOP to R.string.key_mapping_ref_row_top,
            KeyRow.HOME to R.string.key_mapping_ref_row_home,
            KeyRow.BOT to R.string.key_mapping_ref_row_bot,
            KeyRow.NAV to R.string.key_mapping_ref_row_nav,
        )

    for ((rowType, titleRes) in rowSections) {
        val entries = matchingEntries.filter { it.row == rowType }
        if (entries.isEmpty()) continue
        item(key = "row-${rowType.name}") {
            ReferenceRowTable(stringResource(titleRes), entries, layout.dualScript)
        }
    }
}

@Composable
private fun ReferenceRowTable(
    title: String,
    entries: List<PlanetKeyEntry>,
    dualScript: String?,
) {
    Column(Modifier.card(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(title, style = Mono.copy(color = Palette.accent, fontSize = TextSize.Item))
        Row(Modifier.fillMaxWidth()) {
            BasicText(stringResource(R.string.key_mapping_ref_col_key), Modifier.weight(0.9f), style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
            BasicText(stringResource(R.string.key_mapping_ref_col_plain), Modifier.weight(0.9f), style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
            BasicText(stringResource(R.string.key_mapping_ref_col_shift), Modifier.weight(0.9f), style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small))
            BasicText(stringResource(R.string.key_mapping_ref_col_fn), Modifier.weight(1.1f), style = Mono.copy(color = Palette.green, fontSize = TextSize.Small))
            BasicText(stringResource(R.string.key_mapping_ref_col_sfn), Modifier.weight(1.2f), style = Mono.copy(color = Palette.accent, fontSize = TextSize.Small))
        }
        for (entry in entries) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.background)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(entry.keyLabel, Modifier.weight(0.9f), style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small), maxLines = 1)
                    BasicText(entry.plain.displayLabel().ifEmpty { "·" }, Modifier.weight(0.9f), style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small), maxLines = 1)
                    BasicText(entry.shift.displayLabel().ifEmpty { "·" }, Modifier.weight(0.9f), style = Mono.copy(color = Palette.foreground, fontSize = TextSize.Small), maxLines = 1)
                    BasicText(
                        entry.fn.displayLabel().ifEmpty { "·" },
                        Modifier.weight(1.1f),
                        style = Mono.copy(color = if (entry.fn is KeyAction.Text || entry.fn is KeyAction.Special) Palette.green else Palette.muted, fontSize = TextSize.Small),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    BasicText(
                        entry.shiftFn.displayLabel().ifEmpty { "·" },
                        Modifier.weight(1.2f),
                        style = Mono.copy(color = if (entry.shiftFn is KeyAction.Text || entry.shiftFn is KeyAction.Special) Palette.accent else Palette.muted, fontSize = TextSize.Small),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (dualScript != null && (entry.group2Plain != KeyAction.None || entry.group2Shift != KeyAction.None)) {
                    BasicText(
                        stringResource(
                            R.string.key_mapping_ref_dual_group,
                            dualScript,
                            entry.group2Plain.displayLabel().ifEmpty { "·" },
                            entry.group2Shift.displayLabel().ifEmpty { "·" },
                        ),
                        style = Mono.copy(color = Palette.muted, fontSize = TextSize.Small),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.shortcutsTabItems(
    runtime: Runtime,
    store: ShortcutBindings,
    bindings: Map<Char, String>,
    pickingKey: Char?,
    onPickKey: (Char?) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    filteredTargets: List<ShortcutTarget>,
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
                            .clickable { onPickKey(if (selected) null else letter) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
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
    if (pickingKey != null) {
        item(key = "pick-target-search") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    stringResource(R.string.shortcuts_pick_target, pickingKey.toString()),
                    style = Mono.copy(color = Palette.green, fontSize = TextSize.Small),
                )
                SearchField(query, stringResource(R.string.bg_sleep_search_hint), onQuery)
            }
        }
        items(filteredTargets, key = { "target-${it.id}" }) { target ->
            Row(
                Modifier.card(padding = 12.dp, onClick = {
                    store.bind(pickingKey, target.id)
                    onPickKey(null)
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
}

@Composable
private fun SearchField(
    query: String,
    hint: String,
    onQuery: (String) -> Unit,
) {
    Row(Modifier.card(padding = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = Mono.copy(fontSize = TextSize.Item),
                cursorBrush = SolidColor(Palette.accent),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        BasicText(
                            hint,
                            style = Mono.copy(color = Palette.muted, fontSize = TextSize.Item),
                        )
                    }
                    inner()
                },
            )
        }
        if (query.isNotEmpty()) ClearTextButton { onQuery("") }
    }
}
