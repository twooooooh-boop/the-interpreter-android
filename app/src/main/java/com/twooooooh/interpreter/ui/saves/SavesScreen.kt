package com.twooooooh.interpreter.ui.saves

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.twooooooh.interpreter.data.SaveEntry
import com.twooooooh.interpreter.ui.AppTopBar
import com.twooooooh.interpreter.ui.IconAction
import com.twooooooh.interpreter.ui.theme.CipherTextStyle
import com.twooooooh.interpreter.ui.theme.Space

/** Pinned folders are painted gold, with dark text on top. */
private val Gold = Color(0xFFF2C14E)
private val OnGold = Color(0xFF241A00)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SavesScreen(
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: SavesViewModel = viewModel(),
) {
    val folder by viewModel.folderUri.collectAsStateWithLifecycle()
    LaunchedEffect(folder) { viewModel.refresh() }

    // back: first leave selecting, then walk up the folders
    BackHandler(enabled = !viewModel.atRoot) { viewModel.up() }
    BackHandler(enabled = viewModel.selecting) { viewModel.clearSelection() }

    val message = viewModel.message
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            viewModel.consumeMessage()
        }
    }

    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<SaveEntry?>(null) }
    val clipboard = LocalClipboardManager.current
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setFolder(uri)
    }

    val selecting = viewModel.selecting
    val selectedCount = viewModel.selected.size

    Column(modifier = modifier.fillMaxSize()) {
        if (selecting) {
            AppTopBar(
                title = "$selectedCount selected",
                navigation = { IconAction(Icons.Default.Close, "Cancel selection", onClick = { viewModel.clearSelection() }) },
            ) {
                if (selectedCount == 1) {
                    IconAction(
                        Icons.Default.Edit,
                        "Rename",
                        onClick = { renaming = viewModel.selectedEntries().firstOrNull() },
                    )
                }
                if (viewModel.selectionHasFolder()) {
                    val unpin = viewModel.selectionAllPinned()
                    IconAction(
                        if (unpin) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        if (unpin) "Unpin" else "Pin",
                        onClick = { viewModel.togglePinSelected() },
                    )
                }
                IconAction(Icons.Default.SelectAll, "Select all", onClick = { viewModel.selectAll() })
                IconAction(
                    Icons.Default.Delete,
                    "Delete",
                    onClick = { confirmDelete = true },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        } else {
            val backButton: (@Composable () -> Unit)? = if (viewModel.atRoot) {
                null
            } else {
                { IconAction(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = { viewModel.up() }) }
            }
            AppTopBar(
                title = if (viewModel.atRoot) "Saves" else viewModel.currentName,
                navigation = backButton,
            ) {
                if (viewModel.atRoot && folder != null) {
                    IconAction(Icons.Default.FolderOpen, "Change folder", onClick = { folderLauncher.launch(null) })
                }
            }
        }

        if (folder == null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = Space.xl),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = "Choose where saved sessions go",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = Space.m),
                )
                Text(
                    text = "They are kept in a “The Interpreter” folder inside the folder you pick.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Space.xs, bottom = Space.l),
                )
                Button(onClick = { folderLauncher.launch(null) }) { Text("Choose folder") }
            }
        } else {
            if (viewModel.atRoot && !selecting) {
                Text(
                    text = "In ${viewModel.pickedFolderName ?: "chosen folder"} / The Interpreter",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.l, vertical = Space.xs),
                )
            }
            if (viewModel.entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (viewModel.loading) "Loading…" else "Nothing saved yet.\nUse the save icon on the Interpreter tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(Space.l),
                    verticalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    items(
                        items = viewModel.entries,
                        key = { it.key },
                        contentType = { if (it.isDirectory) 0 else 1 },
                    ) { entry ->
                        SaveRow(
                            entry = entry,
                            pinned = viewModel.isPinned(entry),
                            selected = entry.key in viewModel.selected,
                            onClick = { viewModel.open(entry) },
                            onLongClick = { viewModel.toggleSelect(entry) },
                            // only the move is animated (when a pin reorders the list), not the fade of a folder change
                            modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        val victims = viewModel.selectedEntries()
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (victims.size == 1) "Delete 1 item?" else "Delete ${victims.size} items?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    victims.take(5).forEach {
                        Text(
                            text = (if (it.isDirectory) "Folder: " else "") + it.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (victims.size > 5) Text("…and ${victims.size - 5} more")
                    if (victims.any { it.isDirectory }) {
                        Text(
                            text = "Folders are deleted with everything inside them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSelected()
                    confirmDelete = false
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    renaming?.let { entry ->
        RenameDialog(
            entry = entry,
            problem = { viewModel.nameProblem(entry, it) },
            onConfirm = {
                viewModel.rename(entry, it)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
    }

    viewModel.openedName?.let { name ->
        AlertDialog(
            onDismissRequest = viewModel::closeFile,
            title = { Text(name, style = MaterialTheme.typography.titleMedium) },
            text = {
                Box(
                    Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SelectionContainer {
                        Text(viewModel.openedText, style = CipherTextStyle.copy(fontSize = 16.sp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::closeFile) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = { clipboard.setText(AnnotatedString(viewModel.openedText)) }) { Text("Copy") }
            },
        )
    }
}

@Composable
private fun RenameDialog(
    entry: SaveEntry,
    problem: (String) -> String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(entry.key) { mutableStateOf(entry.name) }
    val changed = text.trim() != entry.name
    val error = problem(text)
    val ready = changed && error == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (entry.isDirectory) "Rename folder" else "Rename file") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = changed && error != null,
                supportingText = { if (changed && error != null) Text(error) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (ready) onConfirm(text) }),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }, enabled = ready) { Text("Rename") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SaveRow(
    entry: SaveEntry,
    pinned: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val container = when {
        pinned -> Gold
        selected -> colors.primaryContainer
        else -> colors.surfaceContainerLow
    }
    val titleColor = if (pinned) OnGold else colors.onSurface
    val subtitleColor = if (pinned) OnGold.copy(alpha = 0.75f) else colors.onSurfaceVariant
    val iconColor = if (pinned) OnGold else colors.primary
    val border = when {
        selected -> BorderStroke(2.dp, colors.primary)
        pinned -> BorderStroke(1.dp, OnGold.copy(alpha = 0.25f))
        else -> BorderStroke(1.dp, colors.outlineVariant)
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        border = border,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = Space.m, top = Space.m, bottom = Space.m, end = Space.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Icon(
                imageVector = when {
                    selected -> Icons.Default.CheckCircle
                    entry.isDirectory -> Icons.Default.Folder
                    else -> Icons.Default.Description
                },
                contentDescription = if (selected) "Selected" else null,
                tint = if (selected) colors.primary else iconColor,
                modifier = Modifier.size(24.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor,
                )
            }
            if (pinned) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = "Pinned",
                    tint = OnGold,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
