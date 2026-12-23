package com.vm.fileexplorer.feature.tools

import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.ui.components.FileFormatters
import com.vm.fileexplorer.core.ui.components.VmSoftTextField
import com.vm.fileexplorer.core.ui.components.VmSwitch
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import com.vm.fileexplorer.data.local.FtpServersDataStore
import com.vm.fileexplorer.data.local.SavedFtpServer
import com.vm.fileexplorer.data.network.FtpClient
import com.vm.fileexplorer.data.network.FtpEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.vm.fileexplorer.core.ui.theme.VmGlass
import androidx.compose.foundation.shape.RoundedCornerShape
import com.vm.fileexplorer.core.ui.components.SmartAutoScrollTitle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.vm.fileexplorer.core.ui.components.VmDropdownMenu
import com.vm.fileexplorer.core.ui.components.VmDropdownMenuItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FtpClientScreen(
    onBack: () -> Unit
) {
    val colors = LocalVmColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRemotePathMenu by remember { mutableStateOf(false) }
    val ftpHaptics = LocalHapticFeedback.current
    val ftpClient = remember { FtpClient() }
    val serversDataStore = remember { FtpServersDataStore(context.applicationContext) }
    val savedServers by serversDataStore.serversFlow.collectAsState(initial = emptyList())

    var serverLabel by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("21") }
    var username by remember { mutableStateOf("anonymous") }
    var password by remember { mutableStateOf("") }
    var rememberPassword by remember { mutableStateOf(false) }

    var connected by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var currentPath by remember { mutableStateOf("/") }
    var entries by remember { mutableStateOf<List<FtpEntry>>(emptyList()) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<FtpEntry?>(null) }
    var pendingDeleteServer by remember { mutableStateOf<SavedFtpServer?>(null) }

    DisposableEffect(Unit) {
        onDispose { ftpClient.close() }
    }

    fun loadDir(path: String) {
        scope.launch {
            loading = true
            when (val res = ftpClient.listDirectory(path)) {
                is AppResult.Success -> {
                    currentPath = path.ifBlank { "/" }
                    entries = res.data
                }
                is AppResult.Failure -> {
                    snackbarHostState.showSnackbar(res.detail ?: context.getString(R.string.state_error_generic))
                }
            }
            loading = false
        }
    }

    fun connectToServer(targetHost: String, targetPort: Int, targetUser: String, targetPass: String) {
        scope.launch {
            loading = true
            when (val res = ftpClient.connect(targetHost, targetPort, targetUser, targetPass)) {
                is AppResult.Success -> {
                    connected = true
                    loadDir(res.data)
                }
                is AppResult.Failure -> {
                    loading = false
                    snackbarHostState.showSnackbar(res.detail ?: context.getString(R.string.state_error_generic))
                }
            }
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            loading = true
            val fileName = withContext(Dispatchers.IO) {
                var name = "upload.bin"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) name = c.getString(0) ?: name
                }
                name
            }
            val base = if (currentPath.endsWith("/")) currentPath else "$currentPath/"
            val res = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ftpClient.uploadStream("$base$fileName", input)
                } ?: AppResult.Failure(com.vm.fileexplorer.core.common.ErrorReason.IO_ERROR, "Cannot read file")
            }
            when (res) {
                is AppResult.Success -> {
                    snackbarHostState.showSnackbar(context.getString(R.string.ftp_uploaded_msg, fileName))
                    loadDir(currentPath)
                }
                is AppResult.Failure -> {
                    snackbarHostState.showSnackbar(res.detail ?: context.getString(R.string.state_error_generic))
                    loading = false
                }
            }
        }
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.ftp_title),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (connected) {
                            Box {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { showRemotePathMenu = true }
                                ) {
                                    SmartAutoScrollTitle(
                                        text = currentPath,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDropDown,
                                        contentDescription = stringResource(R.string.path_dropdown_cd),
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                VmDropdownMenu(
                                    expanded = showRemotePathMenu,
                                    onDismissRequest = { showRemotePathMenu = false }
                                ) {
                                    VmDropdownMenuItem(
                                        text = { Text(stringResource(R.string.path_menu_copy_remote)) },
                                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                        onClick = {
                                            showRemotePathMenu = false
                                            ftpHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("Remote path", currentPath))
                                            scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.path_copied_msg)) }
                                        }
                                    )
                                    VmDropdownMenuItem(
                                        text = { Text(stringResource(R.string.path_menu_share_path)) },
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                        onClick = {
                                            showRemotePathMenu = false
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, currentPath)
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(intent, context.getString(R.string.path_share_title)))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                actions = {
                    if (connected) {
                        IconButton(onClick = { uploadLauncher.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = stringResource(R.string.ftp_upload_action))
                        }
                        IconButton(onClick = {
                            newFolderName = ""
                            showNewFolderDialog = true
                        }) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = stringResource(R.string.dialog_new_folder_title))
                        }
                        IconButton(onClick = { loadDir(currentPath) }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.action_refresh))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2)
        ) {
            if (!connected) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
                ) {
                    Surface(
                        shape = VmShapes.medium,
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(VmDimens.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(VmDimens.space3)
                        ) {
                            Text(
                                text = stringResource(R.string.ftp_connect_header),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            VmSoftTextField(
                                value = serverLabel,
                                onValueChange = { serverLabel = it },
                                placeholder = stringResource(R.string.ftp_server_name_hint),
                                modifier = Modifier.fillMaxWidth()
                            )
                            VmSoftTextField(
                                value = host,
                                onValueChange = { host = it },
                                placeholder = stringResource(R.string.ftp_host_hint),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)) {
                                VmSoftTextField(
                                    value = username,
                                    onValueChange = { username = it },
                                    placeholder = stringResource(R.string.ftp_user_hint),
                                    modifier = Modifier.weight(1f)
                                )
                                VmSoftTextField(
                                    value = port,
                                    onValueChange = { port = it.filter { ch -> ch.isDigit() } },
                                    placeholder = stringResource(R.string.ftp_port_hint),
                                    modifier = Modifier.width(96.dp)
                                )
                            }
                            VmSoftTextField(
                                value = password,
                                onValueChange = { password = it },
                                placeholder = stringResource(R.string.ftp_pass_hint),
                                isPassword = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.ftp_remember_password),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                                VmSwitch(
                                    checked = rememberPassword,
                                    onCheckedChange = { rememberPassword = it }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(VmDimens.space2)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        scope.launch {
                                            val portInt = port.toIntOrNull()?.coerceIn(1, 65535) ?: 21
                                            val saved = SavedFtpServer(
                                                label = serverLabel,
                                                host = host,
                                                port = portInt,
                                                username = username,
                                                password = if (rememberPassword) password else ""
                                            )
                                            serversDataStore.saveServer(saved)
                                            snackbarHostState.showSnackbar(
                                                context.getString(R.string.ftp_server_saved_msg, saved.displayTitle)
                                            )
                                        }
                                    },
                                    enabled = host.isNotBlank() && !loading,
                                    modifier = Modifier.height(VmDimens.buttonHeight)
                                ) {
                                    Icon(
                                        Icons.Outlined.BookmarkAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.ftp_save_server_action))
                                }
                                Button(
                                    onClick = {
                                        val portInt = port.toIntOrNull()?.coerceIn(1, 65535) ?: 21
                                        connectToServer(host, portInt, username, password)
                                    },
                                    enabled = host.isNotBlank() && !loading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(VmDimens.buttonHeight)
                                ) {
                                    if (loading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.onPrimary
                                        )
                                    } else {
                                        Text(stringResource(R.string.ftp_connect_action))
                                    }
                                }
                            }
                        }
                    }

                    if (savedServers.isNotEmpty()) {
                        Surface(
                            shape = VmShapes.medium,
                            color = colors.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(vertical = VmDimens.space2)) {
                                Text(
                                    text = stringResource(R.string.ftp_saved_servers_header),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(
                                        horizontal = VmDimens.cardPadding,
                                        vertical = VmDimens.space1
                                    )
                                )
                                savedServers.forEachIndexed { idx, server ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = colors.outline.copy(alpha = 0.25f))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !loading) {
                                                serverLabel = server.label
                                                host = server.host
                                                port = server.port.toString()
                                                username = server.username
                                                password = server.password
                                                rememberPassword = server.password.isNotEmpty()
                                                connectToServer(server.host, server.port, server.username, server.password)
                                            }
                                            .padding(horizontal = VmDimens.cardPadding, vertical = VmDimens.space2),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(colors.primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Dns,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(VmDimens.space3))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = server.displayTitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${server.username}@${server.host}:${server.port}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { pendingDeleteServer = server }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.dialog_delete_confirm),
                                                tint = colors.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(VmDimens.space4))
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = VmDimens.space2),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            val trimmed = currentPath.trimEnd('/')
                            val parent = if (trimmed.contains('/')) trimmed.substringBeforeLast('/').ifEmpty { "/" } else "/"
                            loadDir(parent)
                        },
                        enabled = currentPath != "/" && !loading
                    ) {
                        Icon(Icons.Outlined.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ftp_up_action))
                    }
                    TextButton(
                        onClick = {
                            ftpClient.close()
                            connected = false
                            entries = emptyList()
                        }
                    ) {
                        Text(stringResource(R.string.ftp_disconnect_action), color = colors.error)
                    }
                }

                if (loading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.primary)
                    }
                } else {
                    Surface(
                        shape = VmShapes.medium,
                        color = colors.surface,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (entries.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.state_empty_folder), color = colors.textSecondary)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(vertical = VmDimens.space1)
                            ) {
                                items(entries, key = { it.path }) { entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (entry.isDirectory) loadDir(entry.path)
                                            }
                                            .padding(horizontal = VmDimens.space3, vertical = VmDimens.space2),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (entry.isDirectory) colors.primary.copy(alpha = 0.14f)
                                                    else colors.surfaceVariant
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.InsertDriveFile,
                                                contentDescription = null,
                                                tint = if (entry.isDirectory) colors.primary else colors.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(VmDimens.space3))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!entry.isDirectory) {
                                                Text(
                                                    text = FileFormatters.formatBytes(entry.sizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary
                                                )
                                            }
                                        }
                                        if (!entry.isDirectory) {
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                                                        val target = File(dlDir, entry.name)
                                                        when (val res = ftpClient.downloadFile(entry.path, target)) {
                                                            is AppResult.Success -> {
                                                                snackbarHostState.showSnackbar(
                                                                    context.getString(R.string.ftp_downloaded_msg, entry.name)
                                                                )
                                                            }
                                                            is AppResult.Failure -> {
                                                                snackbarHostState.showSnackbar(
                                                                    res.detail ?: context.getString(R.string.state_error_generic)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Outlined.CloudDownload,
                                                    contentDescription = stringResource(R.string.ftp_download_action),
                                                    tint = colors.primary
                                                )
                                            }
                                        }
                                        IconButton(onClick = { pendingDelete = entry }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.dialog_delete_confirm),
                                                tint = colors.error
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = colors.outline.copy(alpha = 0.25f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
        containerColor = VmGlass.surfaceColor(LocalVmColors.current),
        shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.dialog_new_folder_title)) },
            text = {
                VmSoftTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = stringResource(R.string.ftp_folder_name_hint),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = newFolderName.trim()
                        showNewFolderDialog = false
                        if (name.isNotEmpty()) {
                            scope.launch {
                                val base = if (currentPath.endsWith("/")) currentPath else "$currentPath/"
                                when (val res = ftpClient.makeDirectory("$base$name")) {
                                    is AppResult.Success -> loadDir(currentPath)
                                    is AppResult.Failure -> snackbarHostState.showSnackbar(res.detail ?: context.getString(R.string.state_error_generic))
                                }
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
        containerColor = VmGlass.surfaceColor(LocalVmColors.current),
        shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.dialog_delete_title)) },
            text = { Text(stringResource(R.string.ftp_delete_confirm_msg, entry.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        scope.launch {
                            when (val res = ftpClient.deleteEntry(entry)) {
                                is AppResult.Success -> loadDir(currentPath)
                                is AppResult.Failure -> snackbarHostState.showSnackbar(res.detail ?: context.getString(R.string.state_error_generic))
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.dialog_delete_confirm), color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingDeleteServer?.let { server ->
        AlertDialog(
            onDismissRequest = { pendingDeleteServer = null },
        containerColor = VmGlass.surfaceColor(LocalVmColors.current),
        shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.dialog_delete_title)) },
            text = { Text(stringResource(R.string.ftp_delete_server_confirm_msg, server.displayTitle)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = server.id
                        pendingDeleteServer = null
                        scope.launch { serversDataStore.deleteServer(id) }
                    }
                ) {
                    Text(stringResource(R.string.dialog_delete_confirm), color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteServer = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
