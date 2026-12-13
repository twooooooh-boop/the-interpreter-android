package com.twooooooh.interpreter.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.documentfile.provider.DocumentFile
import com.twooooooh.interpreter.domain.SessionPlan
import java.text.DateFormat
import java.util.Date

/** One row of the saves list, read in a single query so the UI never has to ask the file provider again. */
class SaveEntry(
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean,
    val modified: Long,
    val subtitle: String,
) {
    /** Stable id for lists, selection and caches. */
    val key: String = uri.toString()
}

/**
 * Saved sessions go into a folder the USER picks (Storage Access Framework), not into app data.
 * Inside the picked folder a sub-folder "The Interpreter" is used, so nothing else in that folder
 * is ever listed or deleted by the app.
 */
class SavesRepository(
    private val context: Context,
    private val preferences: PreferencesRepository,
) {
    /** Tree URI of the picked folder (null until the user picks one). */
    val folderUri = preferences.saveFolder

    /** Remembers the picked folder and keeps read/write access to it across restarts. */
    fun setFolder(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        val old = preferences.saveFolder.value
        if (old != uri.toString()) preferences.setPinnedFolders(emptySet())
        if (old != null && old != uri.toString()) {
            runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(old), flags) }
        }
        preferences.setSaveFolder(uri.toString())
    }

    /** The "The Interpreter" folder inside the picked folder, or null if no usable folder is picked. */
    fun root(): DocumentFile? {
        val text = preferences.saveFolder.value ?: return null
        val picked = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(text)) }.getOrNull() ?: return null
        if (!picked.exists() || !picked.canWrite()) return null
        return picked.findFile(ROOT_NAME)?.takeIf { it.isDirectory } ?: picked.createDirectory(ROOT_NAME)
    }

    /** Display name of the picked folder, for the UI. */
    fun pickedFolderName(): String? {
        val text = preferences.saveFolder.value ?: return null
        return runCatching { DocumentFile.fromTreeUri(context, Uri.parse(text))?.name }.getOrNull()
    }

    /** Writes the plan into a new folder under [root]. @return the created folder name, or null on failure. */
    fun write(root: DocumentFile, plan: SessionPlan): String? {
        var name = plan.folderName
        var n = 2
        while (root.findFile(name) != null) name = "${plan.folderName}_${n++}"
        val dir = root.createDirectory(name) ?: return null
        for (file in plan.files) {
            val doc = dir.createFile("text/plain", file.name) ?: return null
            val ok = runCatching {
                context.contentResolver.openOutputStream(doc.uri, "wt")?.use { it.write(file.content.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            if (!ok) return null
        }
        return name
    }

    /** Pinned folders (relative paths from the saves root) and how to change them. */
    val pinned = preferences.pinnedFolders

    fun setPinned(value: Set<String>) = preferences.setPinnedFolders(value)

    /**
     * Lists a folder with ONE query (name, type, date, size of every child together). Asking a
     * DocumentFile for each property separately is one slow provider call per property per file.
     * Unsorted. @return null when the folder cannot be read.
     */
    fun list(dir: Uri): List<SaveEntry>? {
        val children = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(dir, DocumentsContract.getDocumentId(dir))
        }.getOrNull() ?: return null
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        val out = ArrayList<SaveEntry>()
        val columns = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_SIZE,
        )
        val ok = runCatching {
            context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val isDir = cursor.getString(2) == Document.MIME_TYPE_DIR
                    val modified = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                    val size = if (cursor.isNull(4)) 0L else cursor.getLong(4)
                    val kind = if (isDir) "folder" else "$size bytes"
                    val date = if (modified > 0) format.format(Date(modified)) else ""
                    out.add(
                        SaveEntry(
                            uri = DocumentsContract.buildDocumentUriUsingTree(dir, id),
                            name = name,
                            isDirectory = isDir,
                            modified = modified,
                            subtitle = listOf(kind, date).filter { it.isNotEmpty() }.joinToString(" · "),
                        ),
                    )
                }
                true
            } ?: false
        }.getOrDefault(false)
        return if (ok) out else null
    }

    fun readText(uri: Uri): String = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
    }.getOrDefault("")

    /** @return the renamed item's new uri, or null if the provider refused. */
    fun rename(uri: Uri, newName: String): Uri? =
        runCatching { DocumentsContract.renameDocument(context.contentResolver, uri, newName) }.getOrNull()

    fun delete(uri: Uri): Boolean =
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)

    companion object {
        const val ROOT_NAME = "The Interpreter"
    }
}
