package dev.devflow.fileflow

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    private var selectedTree by mutableStateOf<Uri?>(null)
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            selectedTree = uri
            getSharedPreferences("fileflow", MODE_PRIVATE).edit().putString("tree", uri.toString()).apply()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedTree = getSharedPreferences("fileflow", MODE_PRIVATE).getString("tree", null)?.let(Uri::parse)
        setContent { FileFlowApp(selectedTree) { folderPicker.launch(selectedTree) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileFlowApp(treeUri: Uri?, chooseFolder: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("fileflow", 0) }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
    var current by remember(treeUri) { mutableStateOf(treeUri?.let { DocumentFile.fromTreeUri(context, it) }) }
    var files by remember { mutableStateOf(emptyList<DocumentFile>()) }
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DocumentFile?>(null) }
    var createDialog by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("Новая папка") }
    var toast by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(current, reload) {
        files = withContext(Dispatchers.IO) {
            current?.listFiles()?.sortedWith(compareBy<DocumentFile> { !it.isDirectory }.thenBy { it.name?.lowercase().orEmpty() }) ?: emptyList()
        }
    }
    LaunchedEffect(toast) { toast?.let { snackbar.showSnackbar(it); toast = null } }
    val visible = files.filter { it.name.orEmpty().contains(search, ignoreCase = true) }
    val light = lightColorScheme(
        primary = Color(0xFF6750A4), primaryContainer = Color(0xFFEADDFF), onPrimaryContainer = Color(0xFF21005D),
        background = Color(0xFFF7F2FA), surface = Color(0xFFFFFBFE), surfaceVariant = Color(0xFFE7E0EC)
    )
    val night = darkColorScheme(
        primary = Color(0xFFD0BCFF), primaryContainer = Color(0xFF4F378B), onPrimaryContainer = Color(0xFFEADDFF),
        background = Color(0xFF111016), surface = Color(0xFF19161F), surfaceVariant = Color(0xFF302B38)
    )

    MaterialTheme(colorScheme = if (dark) night else light) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("FileFlow", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Text(current?.name ?: "Файлы без лишнего", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    actions = {
                        Surface(onClick = { dark = !dark; prefs.edit().putBoolean("dark", dark).apply() },
                            shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "Тема")
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = chooseFolder) { Icon(Icons.Rounded.FolderOpen, "Выбрать папку") }
                    }
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                if (current != null) FloatingActionButton(onClick = { createDialog = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, "Создать папку")
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = current == null, onClick = { current = null },
                        icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Главная") })
                    NavigationBarItem(selected = current != null, onClick = chooseFolder,
                        icon = { Icon(Icons.Rounded.Folder, null) }, label = { Text("Файлы") })
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(padding).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Поиск в этой папке") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { if (search.isNotEmpty()) IconButton(onClick = { search = "" }) { Icon(Icons.Rounded.Close, "Очистить") } },
                    shape = RoundedCornerShape(22.dp), singleLine = true
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryCard("Папки", files.count { it.isDirectory }.toString(), Icons.Rounded.Folder, Modifier.weight(1f))
                    SummaryCard("Файлы", files.count { it.isFile }.toString(), Icons.Rounded.Description, Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
                if (current == null) {
                    EmptyState(chooseFolder)
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Содержимое", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text("${visible.size} элементов", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    AnimatedContent(visible, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "files") { list ->
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
                            items(list, key = { it.uri.toString() }) { file ->
                                FileRow(file, onClick = {
                                    if (file.isDirectory) current = file else runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(file.uri, context.contentResolver.getType(file.uri) ?: "*/*")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(intent)
                                    }.onFailure { selected = file }
                                }, onMore = { selected = file })
                            }
                        }
                    }
                }
            }
        }
        if (createDialog) AlertDialog(
            onDismissRequest = { createDialog = false }, title = { Text("Новая папка") },
            text = { OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Название") }, singleLine = true) },
            confirmButton = { TextButton(onClick = {
                val name = folderName.trim()
                if (name.isNotEmpty()) scope.launch {
                    val created = withContext(Dispatchers.IO) { current?.createDirectory(name) }
                    toast = if (created != null) "Папка создана" else "Не удалось создать папку"
                    reload++
                }
                createDialog = false
            }) { Text("Создать") } },
            dismissButton = { TextButton(onClick = { createDialog = false }) { Text("Отмена") } }
        )
        selected?.let { file ->
            FileActionsDialog(file, { selected = null }) { result -> selected = null; toast = result; reload++ }
        }
    }
}

@Composable
private fun SummaryCard(title: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(value, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyState(chooseFolder: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(92.dp).clip(RoundedCornerShape(30.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.height(18.dp))
        Text("Файлы в порядке", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text("Выбери папку, чтобы начать работу с файлами.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        Button(onClick = chooseFolder, shape = RoundedCornerShape(16.dp)) { Text("Выбрать папку") }
    }
}

@Composable
private fun FileRow(file: DocumentFile, onClick: () -> Unit, onMore: () -> Unit) {
    val extension = file.name.orEmpty().substringAfterLast('.', "").lowercase()
    val icon = when {
        file.isDirectory -> Icons.Rounded.Folder
        extension in listOf("jpg", "jpeg", "png", "webp", "gif") -> Icons.Rounded.Image
        extension in listOf("mp3", "wav", "ogg", "m4a") -> Icons.Rounded.AudioFile
        extension in listOf("mp4", "mkv", "webm") -> Icons.Rounded.VideoFile
        else -> Icons.Rounded.InsertDriveFile
    }
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(file.name ?: "Без имени", maxLines = 1, fontWeight = FontWeight.Medium)
                Text(if (file.isDirectory) "Папка" else "${formatSize(file.length())} · ${DateFormat.getDateInstance().format(Date(file.lastModified()))}",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreVert, "Действия") }
        }
    }
}

@Composable
private fun FileActionsDialog(file: DocumentFile, dismiss: () -> Unit, changed: (String) -> Unit) {
    var renaming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(file.name.orEmpty()) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(file.name ?: "Сведения о файле") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (file.isDirectory) "Папка" else "Файл · ${formatSize(file.length())}")
                Text("Изменён: ${DateFormat.getDateTimeInstance().format(Date(file.lastModified()))}", style = MaterialTheme.typography.bodySmall)
                if (renaming) OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Новое имя") }, singleLine = true)
            }
        },
        confirmButton = {
            if (renaming) TextButton(onClick = { changed(if (name.isNotBlank() && file.renameTo(name.trim())) "Переименовано" else "Не удалось переименовать") }) { Text("Сохранить") }
            else TextButton(onClick = { renaming = true }) { Text("Переименовать") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { changed(if (file.delete()) "Удалено" else "Не удалось удалить") }) { Text("Удалить") }
                TextButton(onClick = dismiss) { Text("Закрыть") }
            }
        }
    )
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
}
