package dev.devflow.fileflow.ui

import android.net.Uri
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import dev.devflow.fileflow.data.FileEntry
import dev.devflow.fileflow.data.StorageRepository
import dev.devflow.fileflow.ui.components.EmptyState
import dev.devflow.fileflow.ui.components.FileActionsDialog
import dev.devflow.fileflow.ui.components.FileRow
import dev.devflow.fileflow.ui.components.SummaryCard
import dev.devflow.fileflow.ui.theme.FileFlowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab { FILES, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileFlowApp(
    hasAllFilesAccess: Boolean,
    treeUri: Uri?,
    onRequestAllFilesAccess: () -> Unit,
    onChooseFolder: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("fileflow", 0) }
    val scope = rememberCoroutineScope()
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
    var tab by remember { mutableStateOf(AppTab.FILES) }
    var search by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf(emptyList<FileEntry>()) }
    var selected by remember { mutableStateOf<FileEntry?>(null) }
    var createDialog by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    val rootFile = remember { Environment.getExternalStorageDirectory() }
    val fileStack = remember(hasAllFilesAccess) { mutableStateListOf(rootFile) }
    val docStack = remember(treeUri) {
        mutableStateListOf<DocumentFile>().apply {
            treeUri?.let { uri -> DocumentFile.fromTreeUri(context, uri)?.let(::add) }
        }
    }
    val currentFile = if (hasAllFilesAccess) fileStack.lastOrNull() else null
    val currentDocument = if (!hasAllFilesAccess) docStack.lastOrNull() else null
    val currentLabel = currentFile?.name?.takeIf { it.isNotBlank() }
        ?: currentDocument?.name
        ?: "Внутреннее хранилище"

    LaunchedEffect(currentFile, currentDocument, reload, hasAllFilesAccess) {
        entries = withContext(Dispatchers.IO) {
            when {
                currentFile != null -> StorageRepository.list(currentFile)
                currentDocument != null -> StorageRepository.list(currentDocument)
                else -> emptyList()
            }
        }
    }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); message = null }
    }

    val canGoBack = if (hasAllFilesAccess) fileStack.size > 1 else docStack.size > 1
    fun goBack() {
        if (hasAllFilesAccess && fileStack.size > 1) fileStack.removeAt(fileStack.lastIndex)
        else if (!hasAllFilesAccess && docStack.size > 1) docStack.removeAt(docStack.lastIndex)
    }
    BackHandler(enabled = tab == AppTab.FILES && canGoBack) { goBack() }

    val visible = entries.filter { it.name.contains(search, ignoreCase = true) }

    FileFlowTheme(darkTheme = dark) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                if (tab == AppTab.FILES && (currentFile != null || currentDocument != null)) {
                    FloatingActionButton(
                        onClick = { folderName = ""; createDialog = true },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) { Icon(Icons.Rounded.Add, "Создать папку") }
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == AppTab.FILES,
                        onClick = { tab = AppTab.FILES },
                        icon = { Icon(Icons.Rounded.Folder, null) },
                        label = { Text("Файлы") }
                    )
                    NavigationBarItem(
                        selected = tab == AppTab.SETTINGS,
                        onClick = { tab = AppTab.SETTINGS },
                        icon = { Icon(Icons.Rounded.Settings, null) },
                        label = { Text("Настройки") }
                    )
                }
            }
        ) { insets ->
            Column(
                Modifier.fillMaxSize().padding(insets).padding(horizontal = 18.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("FileFlow", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (tab == AppTab.FILES) currentLabel else "Настройки приложения",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.padding(end = 5.dp).size(46.dp)
                    ) {
                        IconButton(onClick = { dark = !dark; prefs.edit().putBoolean("dark", dark).apply() }) {
                            Icon(if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "Тема")
                        }
                    }
                }

                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn(spring()) togetherWith fadeOut(spring()) },
                    label = "main_tab"
                ) { page ->
                    if (page == AppTab.FILES) {
                        FilesPage(
                            entries = visible,
                            totalEntries = entries.size,
                            folderCount = entries.count { it.isDirectory },
                            fileCount = entries.count { !it.isDirectory },
                            search = search,
                            onSearchChange = { search = it },
                            hasAllFilesAccess = hasAllFilesAccess,
                            hasSafFolder = currentDocument != null,
                            onRequestAccess = onRequestAllFilesAccess,
                            onChooseFolder = onChooseFolder,
                            onOpen = { entry ->
                                if (entry.isDirectory) {
                                    if (hasAllFilesAccess) entry.file?.let(fileStack::add)
                                    else entry.document?.let(docStack::add)
                                } else {
                                    if (!StorageRepository.open(context, entry)) message = "Не удалось открыть файл"
                                }
                            },
                            onMore = { selected = it }
                        )
                    } else {
                        SettingsPage(
                            dark = dark,
                            hasAllFilesAccess = hasAllFilesAccess,
                            hasSafFolder = currentDocument != null,
                            onThemeChange = {
                                dark = it
                                prefs.edit().putBoolean("dark", it).apply()
                            },
                            onRequestAccess = onRequestAllFilesAccess,
                            onChooseFolder = onChooseFolder
                        )
                    }
                }
            }
        }
    }

    if (createDialog) {
        AlertDialog(
            onDismissRequest = { createDialog = false },
            title = { Text("Новая папка") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Название папки") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = folderName.trim()
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            StorageRepository.createDirectory(currentFile, currentDocument, name)
                        }
                        message = if (ok) "Папка создана" else "Не удалось создать папку"
                        if (ok) reload++
                    }
                    createDialog = false
                }, enabled = folderName.isNotBlank()) { Text("Создать") }
            },
            dismissButton = { TextButton(onClick = { createDialog = false }) { Text("Отмена") } }
        )
    }

    selected?.let { entry ->
        FileActionsDialog(
            entry = entry,
            onDismiss = { selected = null },
            onRename = { newName ->
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { StorageRepository.rename(entry, newName.trim()) }
                    message = if (ok) "Переименовано" else "Не удалось переименовать"
                    if (ok) reload++
                    selected = null
                }
            },
            onDelete = {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { StorageRepository.delete(entry) }
                    message = if (ok) "Удалено" else "Не удалось удалить"
                    if (ok) reload++
                    selected = null
                }
            }
        )
    }
}

@Composable
private fun FilesPage(
    entries: List<FileEntry>,
    totalEntries: Int,
    folderCount: Int,
    fileCount: Int,
    search: String,
    onSearchChange: (String) -> Unit,
    hasAllFilesAccess: Boolean,
    hasSafFolder: Boolean,
    onRequestAccess: () -> Unit,
    onChooseFolder: () -> Unit,
    onOpen: (FileEntry) -> Unit,
    onMore: (FileEntry) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Поиск файлов и папок") },
            leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
            singleLine = true,
            shape = RoundedCornerShape(20.dp)
        )
        if (hasAllFilesAccess || hasSafFolder) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard("Папки", folderCount.toString(), Icons.Rounded.Folder, Modifier.weight(1f))
                SummaryCard("Файлы", fileCount.toString(), Icons.Rounded.FolderOpen, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Содержимое", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("$totalEntries элементов", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            if (entries.isEmpty()) {
                EmptyState("Папка пуста", "Здесь пока нет файлов или папок.", "Обновить") { onSearchChange("") }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 92.dp)
                ) {
                    items(entries, key = { it.uri.toString() }) { entry ->
                        androidx.compose.animation.AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + androidx.compose.animation.expandVertically()
                        ) {
                            FileRow(entry, onOpen = { onOpen(entry) }, onMore = { onMore(entry) })
                        }
                    }
                }
            }
        } else {
            EmptyState(
                title = "Открой всё хранилище",
                description = "Разреши FileFlow управлять файлами или выбери отдельную папку вручную.",
                actionLabel = "Разрешить доступ"
            ) { onRequestAccess() }
            Button(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Text("Выбрать отдельную папку")
            }
        }
    }
}

@Composable
private fun SettingsPage(
    dark: Boolean,
    hasAllFilesAccess: Boolean,
    hasSafFolder: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onRequestAccess: () -> Unit,
    onChooseFolder: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Тёмная тема", fontWeight = FontWeight.SemiBold)
                    Text("Системная палитра FileFlow", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = dark, onCheckedChange = onThemeChange)
            }
        }
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Доступ к хранилищу", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        hasAllFilesAccess -> "Полный доступ к общему хранилищу разрешён."
                        hasSafFolder -> "Работает ограниченный доступ к выбранной папке."
                        else -> "Доступ ещё не предоставлен."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                if (!hasAllFilesAccess) {
                    Button(onClick = onRequestAccess, modifier = Modifier.fillMaxWidth()) {
                        Text("Управление всеми файлами")
                    }
                    TextButton(onClick = onChooseFolder) { Text("Выбрать папку вручную") }
                }
            }
        }
    }
}
