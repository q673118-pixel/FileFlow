package dev.devflow.fileflow.data

import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File

data class FileEntry(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val uri: Uri,
    val file: File? = null,
    val document: DocumentFile? = null
)
