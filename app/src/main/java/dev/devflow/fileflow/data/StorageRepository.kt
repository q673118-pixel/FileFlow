package dev.devflow.fileflow.data

import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File

object StorageRepository {
    fun list(directory: File): List<FileEntry> =
        directory.listFiles().orEmpty()
            .map { file ->
                FileEntry(
                    name = file.name,
                    isDirectory = file.isDirectory,
                    size = if (file.isFile) file.length() else 0L,
                    lastModified = file.lastModified(),
                    uri = android.net.Uri.fromFile(file),
                    file = file
                )
            }
            .sortedWith(compareBy<FileEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })

    fun list(directory: DocumentFile): List<FileEntry> =
        directory.listFiles()
            .map { document ->
                FileEntry(
                    name = document.name ?: "Без имени",
                    isDirectory = document.isDirectory,
                    size = if (document.isFile) document.length() else 0L,
                    lastModified = document.lastModified(),
                    uri = document.uri,
                    document = document
                )
            }
            .sortedWith(compareBy<FileEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })

    fun createDirectory(fileDirectory: File?, documentDirectory: DocumentFile?, name: String): Boolean {
        if (name.isBlank() || name == "." || name == ".." || name.contains('/')) return false
        return when {
            fileDirectory != null -> runCatching { File(fileDirectory, name).mkdir() }.getOrDefault(false)
            documentDirectory != null -> documentDirectory.createDirectory(name) != null
            else -> false
        }
    }

    fun rename(entry: FileEntry, newName: String): Boolean {
        if (newName.isBlank() || newName == "." || newName == ".." || newName.contains('/')) return false
        return when {
            entry.file != null -> runCatching {
                val parent = entry.file.parentFile ?: return false
                entry.file.renameTo(File(parent, newName))
            }.getOrDefault(false)
            entry.document != null -> entry.document.renameTo(newName)
            else -> false
        }
    }

    fun delete(entry: FileEntry): Boolean = when {
        entry.file != null -> runCatching {
            if (entry.file.isDirectory) entry.file.deleteRecursively() else entry.file.delete()
        }.getOrDefault(false)
        entry.document != null -> entry.document.delete()
        else -> false
    }

    fun open(context: Context, entry: FileEntry): Boolean = runCatching {
        val uri = entry.file?.let {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
        } ?: entry.uri

        val extension = entry.name.substringAfterLast('.', "").lowercase()
        val mime = context.contentResolver.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "*/*"

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
