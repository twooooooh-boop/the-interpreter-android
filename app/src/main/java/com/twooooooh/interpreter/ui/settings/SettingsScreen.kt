package com.twooooooh.interpreter.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.Info
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.twooooooh.interpreter.domain.CipherLanguage
import com.twooooooh.interpreter.domain.KeymapImport
import com.twooooooh.interpreter.domain.KeymapRules
import com.twooooooh.interpreter.domain.KeymapState
import com.twooooooh.interpreter.domain.Letters
import com.twooooooh.interpreter.ui.AppTopBar
import com.twooooooh.interpreter.ui.IconAction
import com.twooooooh.interpreter.ui.KeyChip
import com.twooooooh.interpreter.ui.LanguageSwitcher
import com.twooooooh.interpreter.ui.MenuItem
import com.twooooooh.interpreter.ui.OverflowMenu
import com.twooooooh.interpreter.ui.SegmentedControl
import com.twooooooh.interpreter.ui.theme.Space
import com.twooooooh.interpreter.ui.theme.KeyTextStyle
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(),
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val keymap by viewModel.keymap.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showExportPicker by remember { mutableStateOf(false) }
    var exportSelection by remember { mutableStateOf<Set<CipherLanguage>>(emptySet()) }
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = viewModel.writeExport(uri, exportSelection)
                snackbar.showSnackbar(if (ok) "Backed up ${exportSelection.size} map(s)" else "Backup failed")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                when (val result = viewModel.readImport(uri)) {
                    is KeymapImport.Success -> viewModel.offerImport(result)
                    is KeymapImport.Failure -> snackbar.showSnackbar(result.message)
                }
            }
        }
    }

    val letters = if (viewModel.showUpper) Letters.UPPER else Letters.LOWER

    Column(modifier = modifier.fillMaxSize()) {
        AppTopBar("Key settings") {
            IconAction(Icons.Default.Info, "Help", onClick = { showHelp = true })
            OverflowMenu(
                listOf(
                    MenuItem("Backup…") {
                        exportSelection = CipherLanguage.entries.toSet()
                        showExportPicker = true
                    },
                    MenuItem("Restore…") { importLauncher.launch(arrayOf("application/json", "text/json")) },
                    MenuItem("Reset ${language.displayName}", enabled = keymap.isCustom(language)) { confirmReset = true },
                ),
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            LanguageSwitcher(selected = language, onSelect = viewModel::selectLanguage)
            Row(verticalAlignment = Alignment.CenterVertically) {
                SegmentedControl(
                    options = listOf("a – z", "A – Z"),
                    selectedIndex = if (viewModel.showUpper) 1 else 0,
                    onSelect = { viewModel.showUpperCase(it == 1) },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (keymap.isCustom(language)) "CUSTOM" else "DEFAULT",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (keymap.isCustom(language)) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Space.m),
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(Space.l),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            gridItems(letters, key = { it }) { letter ->
                LetterCell(
                    letter = letter,
                    keys = keymap.keysFor(language, letter),
                    onClick = { viewModel.openEditor(letter) },
                )
            }
        }
    }

    val editing = viewModel.editingLetter
    if (editing != null) {
        KeyEditorSheet(
            language = language,
            letter = editing,
            keys = keymap.keysFor(language, editing),
            keymap = keymap,
            viewModel = viewModel,
        )
    }

    if (showExportPicker) {
        MapPickerDialog(
            title = "Backup maps",
            confirmLabel = "Backup",
            options = CipherLanguage.entries.map {
                MapOption(it, if (keymap.isCustom(it)) "edited by you" else "built-in keys")
            },
            onConfirm = { chosen ->
                exportSelection = chosen
                showExportPicker = false
                exportLauncher.launch("interpreter-backup-" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date()) + ".json")
            },
            onDismiss = { showExportPicker = false },
        )
    }

    viewModel.pendingImport?.let { pending ->
        MapPickerDialog(
            title = "Restore maps",
            confirmLabel = "Restore",
            options = CipherLanguage.entries.map {
                MapOption(
                    language = it,
                    subtitle = if (it in pending.maps) "in this file" else "not in this file",
                    enabled = it in pending.maps,
                )
            },
            footer = (listOf("Ticked maps replace the current keys of that language.") + pending.warnings)
                .joinToString("\n"),
            onConfirm = { chosen -> viewModel.applyImport(chosen) },
            onDismiss = viewModel::dismissImport,
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset ${language.displayName}?") },
            text = { Text("All your key changes for ${language.displayName} will be removed and the built-in keys come back.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetLanguage()
                    confirmReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("How keys work") },
            text = {
                Text(
                    "Tap a letter to choose its keys.\n\n" +
                        "• A letter can have several keys; its first (green) key is used when encoding.\n" +
                        "• One key can be given to several letters. Decoding then shows the first meaning and " +
                        "lists the others faded.\n" +
                        "• Backup / Restore (⋮ menu) save your maps as a .json file.",
                )
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("Got it") } },
        )
    }
}

@Composable
private fun LetterCell(letter: Char, keys: List<String>, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = Space.m, vertical = Space.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Text(
                text = letter.toString(),
                style = KeyTextStyle.copy(fontSize = 20.sp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(22.dp),
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (keys.isEmpty()) {
                    Text(
                        text = "no key",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                keys.forEachIndexed { index, key -> KeyChip(text = key, primary = index == 0) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeyEditorSheet(
    language: CipherLanguage,
    letter: Char,
    keys: List<String>,
    keymap: KeymapState,
    viewModel: SettingsViewModel,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newKey by remember(letter) { mutableStateOf("") }
    var pendingRemove by remember(letter) { mutableStateOf<Int?>(null) }    // index of the key waiting for a yes/no
    var confirmClearAll by remember(letter) { mutableStateOf(false) }
    val message = viewModel.message

    fun submit() {
        if (viewModel.addKey(newKey)) newKey = ""
    }

    ModalBottomSheet(
        onDismissRequest = viewModel::closeEditor,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Keys for", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(language.displayName, style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = letter.toString(),
                    style = KeyTextStyle.copy(fontSize = 40.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            OutlinedTextField(
                value = newKey,
                onValueChange = { newKey = viewModel.sanitize(it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("New key (max ${KeymapRules.MAX_KEY_CHARS} characters)") },
                textStyle = KeyTextStyle,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailingIcon = {
                    TextButton(onClick = { submit() }, enabled = newKey.isNotEmpty()) { Text("Add") }
                },
            )

            Text(
                text = message?.text
                    ?: "A key can stand for several letters: decoding shows the first letter, the others faded. Up to ${KeymapRules.MAX_KEYS} keys per letter.",
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    message == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    message.isError -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.tertiary
                },
            )

            if (keys.isEmpty()) {
                Text(
                    text = "No keys — this letter will not decode.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            keys.forEachIndexed { index, key ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val alsoMeans = keymap.lettersOf(language, key).filter { it != letter }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = key,
                                style = KeyTextStyle.copy(fontSize = 20.sp),
                                color = if (index == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                            )
                            if (alsoMeans.isNotEmpty()) {
                                Text(
                                    text = "also stands for " + alsoMeans.joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (index == 0) {
                            Text(
                                text = "PRIMARY",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        } else {
                            TextButton(onClick = { viewModel.makePrimary(index) }) { Text("Make primary") }
                        }
                        IconButton(onClick = { pendingRemove = index }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete key",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { confirmClearAll = true },
                    enabled = keys.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) { Text("Clear all") }
                Button(onClick = viewModel::closeEditor, modifier = Modifier.weight(1f)) { Text("Done") }
            }
        }
    }

    pendingRemove?.let { index ->
        val key = keys.getOrNull(index)
        if (key == null) {
            pendingRemove = null
        } else {
            AlertDialog(
                onDismissRequest = { pendingRemove = null },
                title = { Text("Remove this key?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(key, style = KeyTextStyle.copy(fontSize = 28.sp))
                        Text("It will stop standing for $letter in ${language.displayName}.")
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.removeKey(index)
                        pendingRemove = null
                    }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { pendingRemove = null }) { Text("Cancel") } },
            )
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Remove all keys?") },
            text = { Text("All ${keys.size} keys of $letter in ${language.displayName} will be removed, and $letter will not decode until you add one.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearLetter()
                    confirmClearAll = false
                }) { Text("Remove all", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClearAll = false }) { Text("Cancel") } },
        )
    }
}

private data class MapOption(
    val language: CipherLanguage,
    val subtitle: String,
    val enabled: Boolean = true,
)

/** Dialog with one tick box per map; [onConfirm] gets the ticked ones. */
@Composable
private fun MapPickerDialog(
    title: String,
    confirmLabel: String,
    options: List<MapOption>,
    onConfirm: (Set<CipherLanguage>) -> Unit,
    onDismiss: () -> Unit,
    footer: String? = null,
) {
    var selected by remember { mutableStateOf(options.filter { it.enabled }.map { it.language }.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (option in options) {
                    val checked = option.language in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = option.enabled) {
                                selected = if (checked) selected - option.language else selected + option.language
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                selected = if (it) selected + option.language else selected - option.language
                            },
                            enabled = option.enabled,
                        )
                        Column {
                            Text(option.language.displayName, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                option.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (footer != null) {
                    Text(
                        text = footer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }, enabled = selected.isNotEmpty()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
