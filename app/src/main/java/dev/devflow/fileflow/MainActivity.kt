package dev.devflow.fileflow

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.devflow.fileflow.ui.FileFlowApp

class MainActivity : ComponentActivity() {
    private var hasAllFilesAccess by mutableStateOf(false)
    private var selectedTree by mutableStateOf<Uri?>(null)

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            selectedTree = uri
            getSharedPreferences("fileflow", MODE_PRIVATE).edit()
                .putString("tree", uri.toString()).apply()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hasAllFilesAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            Environment.isExternalStorageManager()
        selectedTree = getSharedPreferences("fileflow", MODE_PRIVATE)
            .getString("tree", null)?.let(Uri::parse)

        setContent {
            FileFlowApp(
                hasAllFilesAccess = hasAllFilesAccess,
                treeUri = selectedTree,
                onRequestAllFilesAccess = ::requestAllFilesAccess,
                onChooseFolder = { folderPicker.launch(null) }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        hasAllFilesAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            Environment.isExternalStorageManager()
    }

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val intent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}
