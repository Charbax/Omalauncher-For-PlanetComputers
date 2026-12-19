package dev.omalauncher.ui.settings

import androidx.compose.runtime.Composable
import dev.omalauncher.Runtime

@Composable
fun ShortcutsScreen(
    runtime: Runtime,
    onDismiss: () -> Unit,
) = KeyMappingScreen(runtime, initialTab = KeyMappingTab.Shortcuts, onDismiss = onDismiss)
