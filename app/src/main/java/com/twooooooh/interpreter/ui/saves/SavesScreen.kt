package com.twooooooh.interpreter.ui.saves

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.twooooooh.interpreter.ui.AppTopBar
import com.twooooooh.interpreter.ui.IconAction
import com.twooooooh.interpreter.ui.theme.CipherTextStyle
import com.twooooooh.interpreter.ui.theme.Space
import java.text.DateFormat
import java.util.Date

@Composable
fun SavesScreen(
    modifier: Modifier = Modifier,
    viewModel: SavesViewModel = viewModel(),
) {
    val folder by viewModel.folderUri.collectAsStateWithLifecycle()
    LaunchedEffect(folder) { viewModel.refresh() }
    BackHandler(enabled = !viewModel.atRoot) { viewModel.up() }

    var pendingDelete by remember { mutableStateOf<DocumentFile?>(null) }
    val clipboard = LocalClipboardManager.current
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setFolder(uri)
    }

    val backButton: (@Composable () -> Unit)? = if (viewModel.atRoot) {
        null
    } else {
        { IconAction(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = { viewModel.up() }) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        AppTopBar(
            title = if (viewModel.atRoot) "Saves" else viewModel.currentName,
            navigation = backButton,
        ) {
            if (viewModel.atRoot && folder != null) {
                IconAction(Icons.Default.FolderOpen, "Change folder", onClick = { folderLauncher.launch(null) })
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
            if (viewModel.atRoot) {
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
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.l),
                    verticalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    items(viewModel.entries, key = { it.uri.toString() }) { file ->
                        SaveRow(
                            file = file,
                            onOpen = { viewModel.open(file) },
                            onDelete = { pendingDelete = file },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete?") },
            text = { Text(file.name ?: "") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(file)
                    pendingDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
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
private fun SaveRow(file: DocumentFile, onOpen: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onOpen)
                .padding(start = Space.m, top = Space.xs, bottom = Space.xs, end = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Icon(
                imageVector = if (file.isDirectory) Icons.Default.Folder else Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = file.name ?: "?",
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = describe(file),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconAction(
                Icons.Default.Delete,
                "Delete",
                onClick = onDelete,
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private fun describe(file: DocumentFile): String {
    val modified = file.lastModified()
    val date = if (modified > 0) DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(modified)) else ""
    val size = if (file.isFile) "${file.length()} bytes" else "folder"
    return listOf(size, date).filter { it.isNotEmpty() }.joinToString(" · ")
}
