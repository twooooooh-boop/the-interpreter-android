package com.twooooooh.interpreter.ui.saves

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.twooooooh.interpreter.InterpreterApp
import com.twooooooh.interpreter.data.SaveEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Browses the folder the user picked for saved sessions. */
class SavesViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as InterpreterApp).saves

    val folderUri: StateFlow<String?> = repo.folderUri

    /** Folders we walked into, from the saves root down to the current folder. */
    private val stack = mutableStateListOf<SaveEntry>()

    /** Listings we already read, so walking into a folder you saw before shows it instantly. */
    private val cache = HashMap<String, List<SaveEntry>>()
    private var rootUri: Uri? = null
    private var rootFolder: String? = null
    private var generation = 0
    private var raw: List<SaveEntry> = emptyList()

    /** What the list shows: pinned folders, then the other folders (newest first), then files. */
    var entries by mutableStateOf<List<SaveEntry>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var pickedFolderName by mutableStateOf<String?>(null)
        private set
    var openedName by mutableStateOf<String?>(null)
        private set
    var openedText by mutableStateOf("")
        private set

    /** Keys of the highlighted rows (hold a row to start selecting). */
    var selected by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Pinned folders as paths from the saves root. */
    var pinnedKeys by mutableStateOf(repo.pinned.value)
        private set

    /** One-shot text for the snackbar. */
    var message by mutableStateOf<String?>(null)
        private set

    val atRoot: Boolean get() = stack.isEmpty()
    val selecting: Boolean get() = selected.isNotEmpty()
    val currentName: String get() = stack.lastOrNull()?.name ?: "Saves"

    init {
        viewModelScope.launch {
            repo.pinned.collect {
                pinnedKeys = it
                entries = sorted(raw)
            }
        }
    }

    // ---- pins ---------------------------------------------------------------------------------

    private fun pathPrefix(): String = stack.joinToString("") { it.name + "/" }

    private fun pinKey(entry: SaveEntry): String = pathPrefix() + entry.name

    fun isPinned(entry: SaveEntry): Boolean = entry.isDirectory && pinKey(entry) in pinnedKeys

    private fun sorted(list: List<SaveEntry>): List<SaveEntry> {
        val prefix = pathPrefix()
        val folders = list.filter { it.isDirectory }
        val pinnedFolders = folders.filter { prefix + it.name in pinnedKeys }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
        val otherFolders = folders.filter { prefix + it.name !in pinnedKeys }
            .sortedByDescending { it.modified }
        val files = list.filter { !it.isDirectory }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
        return pinnedFolders + otherFolders + files
    }

    private fun publish(list: List<SaveEntry>) {
        raw = list
        entries = sorted(list)
        val keys = list.map { it.key }.toSet()
        if (selected.isNotEmpty()) selected = selected.filter { it in keys }.toSet()
    }

    /** True when every folder in the selection is pinned already (the button then unpins). */
    fun selectionAllPinned(): Boolean {
        val folders = selectedEntries().filter { it.isDirectory }
        return folders.isNotEmpty() && folders.all { isPinned(it) }
    }

    fun selectionHasFolder(): Boolean = selectedEntries().any { it.isDirectory }

    fun togglePinSelected() {
        val folders = selectedEntries().filter { it.isDirectory }
        if (folders.isEmpty()) return
        val keys = folders.map { pinKey(it) }.toSet()
        val unpin = keys.all { it in pinnedKeys }
        repo.setPinned(if (unpin) pinnedKeys - keys else pinnedKeys + keys)
        message = if (unpin) "Unpinned" else "Pinned"
        selected = emptySet()
    }

    // ---- browsing -----------------------------------------------------------------------------

    fun setFolder(uri: Uri) {
        repo.setFolder(uri)
        refresh()
    }

    private class Refreshed(val root: Uri?, val listing: List<SaveEntry>?, val folderName: String?)

    fun refresh() {
        val gen = ++generation
        val folder = repo.folderUri.value
        if (folder != rootFolder) {
            // another saves folder was picked: forget everything about the old one
            rootFolder = folder
            rootUri = null
            cache.clear()
            stack.clear()
            publish(emptyList())
        }
        val target = stack.lastOrNull()
        if (entries.isEmpty()) loading = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val root = rootUri ?: repo.root()?.uri
                val dir = target?.uri ?: root
                Refreshed(root, dir?.let { repo.list(it) }, repo.pickedFolderName())
            }
            if (gen != generation) return@launch        // the user already went somewhere else
            pickedFolderName = result.folderName
            rootUri = result.root
            val listing = result.listing
            if (result.root == null) {
                stack.clear()
                publish(emptyList())
            } else if (listing == null) {
                if (stack.isNotEmpty()) {               // the folder vanished: go up one level
                    stack.removeAt(stack.lastIndex)
                    publish(cache[(stack.lastOrNull()?.uri ?: result.root).toString()] ?: emptyList())
                    refresh()
                    return@launch
                }
                publish(emptyList())
            } else {
                cache[(target?.uri ?: result.root).toString()] = listing
                publish(listing)
            }
            loading = false
        }
    }

    fun open(entry: SaveEntry) {
        if (selecting) {
            toggleSelect(entry)
            return
        }
        if (entry.isDirectory) {
            stack.add(entry)
            val cached = cache[entry.key]
            publish(cached ?: emptyList())
            loading = cached == null
            refresh()
        } else {
            viewModelScope.launch {
                val text = withContext(Dispatchers.IO) { repo.readText(entry.uri) }
                openedText = text
                openedName = entry.name
            }
        }
    }

    fun closeFile() {
        openedName = null
        openedText = ""
    }

    /** Goes one folder up. @return false when already at the top. */
    fun up(): Boolean {
        if (stack.isEmpty()) return false
        stack.removeAt(stack.lastIndex)
        selected = emptySet()
        val parent = stack.lastOrNull()?.uri ?: rootUri
        val cached = parent?.let { cache[it.toString()] }
        publish(cached ?: emptyList())
        loading = cached == null
        refresh()
        return true
    }

    // ---- selecting ----------------------------------------------------------------------------

    fun toggleSelect(entry: SaveEntry) {
        selected = if (entry.key in selected) selected - entry.key else selected + entry.key
    }

    fun clearSelection() {
        selected = emptySet()
    }

    fun selectAll() {
        selected = entries.map { it.key }.toSet()
    }

    fun selectedEntries(): List<SaveEntry> = entries.filter { it.key in selected }

    // ---- rename / delete ------------------------------------------------------------------------

    /** @return why [text] cannot be the new name of [entry], or null when it is fine. */
    fun nameProblem(entry: SaveEntry, text: String): String? {
        val name = text.trim()
        return when {
            name.isEmpty() -> "The name can't be empty"
            name.contains('/') || name.contains('\\') -> "The name can't contain / or \\"
            entries.any { it.key != entry.key && it.name.equals(name, ignoreCase = true) } ->
                "That name is already used here"
            else -> null
        }
    }

    fun rename(entry: SaveEntry, text: String) {
        val name = text.trim()
        if (name == entry.name || nameProblem(entry, name) != null) return
        val prefix = pathPrefix()
        viewModelScope.launch {
            val renamed = withContext(Dispatchers.IO) { repo.rename(entry.uri, name) }
            if (renamed == null) {
                message = "Could not rename"
            } else {
                // a pinned folder keeps its pin (and so do pinned folders inside it)
                val oldKey = prefix + entry.name
                val newKey = prefix + name
                val moved = pinnedKeys.map {
                    when {
                        it == oldKey -> newKey
                        it.startsWith("$oldKey/") -> newKey + it.substring(oldKey.length)
                        else -> it
                    }
                }.toSet()
                if (moved != pinnedKeys) repo.setPinned(moved)
                cache.clear()
                message = "Renamed"
            }
            selected = emptySet()
            refresh()
        }
    }

    fun deleteSelected() {
        val victims = selectedEntries()
        if (victims.isEmpty()) return
        val prefix = pathPrefix()
        viewModelScope.launch {
            val failed = withContext(Dispatchers.IO) { victims.count { !repo.delete(it.uri) } }
            val gone = victims.filter { it.isDirectory }.map { prefix + it.name }
            if (gone.isNotEmpty()) {
                val kept = pinnedKeys.filterNot { key -> gone.any { key == it || key.startsWith("$it/") } }.toSet()
                if (kept != pinnedKeys) repo.setPinned(kept)
            }
            cache.clear()
            val victimKeys = victims.map { it.key }.toSet()
            selected = emptySet()
            publish(raw.filter { it.key !in victimKeys })
            message = if (failed == 0) "Deleted ${victims.size}" else "Could not delete $failed of ${victims.size}"
            refresh()
        }
    }

    fun consumeMessage() {
        message = null
    }
}
