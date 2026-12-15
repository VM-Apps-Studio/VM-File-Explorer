package com.vm.fileexplorer.feature.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColorTokens
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.core.ui.theme.VmShapes
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiShareScreen(
    rootPath: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColorTokens.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val copiedMsg = stringResource(R.string.wifi_share_url_copied)

    val server = remember(rootPath) { WifiShareServer(File(rootPath)) }
    var isRunning by remember(rootPath) { mutableStateOf(false) }
    var localIp by remember { mutableStateOf(WifiShareServer.getLocalIpAddress()) }

    DisposableEffect(server) {
        onDispose {
            server.stop()
        }
    }

    val serverUrl = localIp?.let { "http://$it:${server.activePort}" }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.wifi_share_title), style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButtonBack(onBack = onBack)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surface,
                    titleContentColor = colors.textPrimary,
                    navigationIconContentColor = colors.textPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(VmDimens.space5),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(VmDimens.space12 * 1.8f)
                    .clip(CircleShape)
                    .background(if (isRunning) colors.surfaceVariant else colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Wifi,
                    contentDescription = null,
                    tint = if (isRunning) colors.primary else colors.textSecondary,
                    modifier = Modifier.size(VmDimens.space8)
                )
            }

            Spacer(modifier = Modifier.height(VmDimens.space4))
            Text(
                text = stringResource(if (isRunning) R.string.wifi_share_running else R.string.wifi_share_stopped),
                style = MaterialTheme.typography.titleLarge,
                color = if (isRunning) colors.primary else colors.textPrimary
            )
            Spacer(modifier = Modifier.height(VmDimens.space2))
            Text(
                text = stringResource(R.string.wifi_share_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(VmDimens.space5))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = VmShapes.medium,
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(VmDimens.borderWidth, colors.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(VmDimens.space4),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(VmDimens.space2)
                ) {
                    Text(
                        text = if (isRunning && serverUrl != null) {
                            serverUrl
                        } else if (localIp == null) {
                            stringResource(R.string.wifi_share_no_ip)
                        } else {
                            "http://$localIp:${server.activePort}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                        color = if (isRunning) colors.primary else colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (isRunning && serverUrl != null) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(serverUrl))
                                scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                            }
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                            Spacer(modifier = Modifier.width(VmDimens.space2))
                            Text(stringResource(R.string.wifi_share_copy_url))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(VmDimens.space5))
            Button(
                onClick = {
                    localIp = WifiShareServer.getLocalIpAddress()
                    if (isRunning) {
                        server.stop()
                        isRunning = false
                    } else {
                        isRunning = server.start(scope)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) colors.error else colors.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VmDimens.buttonHeight)
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(VmDimens.space2))
                Text(stringResource(if (isRunning) R.string.wifi_share_stop else R.string.wifi_share_start))
            }
        }
    }
}

@Composable
private fun IconButtonBack(onBack: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.nav_back))
    }
}
