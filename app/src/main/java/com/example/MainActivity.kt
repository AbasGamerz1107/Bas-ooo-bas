package com.example

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Cable
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.screens.ConverterScreen
import com.example.ui.screens.DatabaseScreen
import com.example.ui.screens.HexEditorScreen
import com.example.ui.screens.KlineScreen
import com.example.ui.screens.NewBufferDialog
import com.example.ui.screens.ReaderScreen
import com.example.ui.theme.HondaEepTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            HondaEepTheme(darkTheme = true) {
                HondaEepApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HondaEepApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedLogs by viewModel.savedLogs.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showNewBufferDialog by remember { mutableStateOf(false) }

    // SAF Open Document (zero storage permissions needed, Play Policy compliant)
    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.openFileFromUri(uri)
        }
    }

    val saveBinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            viewModel.saveFileToUri(uri, asIntelHex = false)
        }
    }

    val saveHexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.saveFileToUri(uri, asIntelHex = true)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Listen for USB permission response and OTG detach/attach events
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    MainViewModel.ACTION_USB_PERMISSION -> {
                        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                        }
                        val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                        viewModel.onUsbPermissionResult(device, granted)
                    }
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> viewModel.onUsbDetached()
                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> viewModel.refreshUsbStatus()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(MainViewModel.ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    // Back gesture returns secondary tabs to Baca ID
    BackHandler(enabled = state.activeTab != AppTab.READER) {
        viewModel.selectTab(AppTab.READER)
    }

    val copyToClipboard: (String, String) -> Unit = { value, label ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Honda EEP", value))
        viewModel.emitMessage("Disalin: $label")
    }

    if (showNewBufferDialog) {
        NewBufferDialog(
            onDismiss = { showNewBufferDialog = false },
            onCreate = { preset, fillByte ->
                viewModel.createBlankBuffer(preset.sizeBytes, fillByte, preset.name)
                showNewBufferDialog = false
            },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (state.activeTab) {
                                AppTab.READER -> "Honda EEP"
                                AppTab.KLINE -> "FTDI & K-Line"
                                AppTab.HEX_EDITOR -> "Hex Editor"
                                AppTab.CONVERTER -> "Konverter Hex"
                                AppTab.DATABASE -> "ECM & Riwayat"
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.name}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Crossfade(targetState = state.activeTab, label = "tab_crossfade") { tab ->
                        when (tab) {
                            AppTab.READER -> ReaderScreen(
                                state = state,
                                onOpenFile = { openFileLauncher.launch(arrayOf("*/*")) },
                                onLoadSample = viewModel::loadPracticeDump,
                                onNewBuffer = { showNewBufferDialog = true },
                                onSelectProfile = { viewModel.selectProfile(it) },
                                onCopyText = copyToClipboard,
                                onJumpToHex = viewModel::jumpToOffsetInEditor,
                                onOpenInConverter = viewModel::openCandidateInConverter,
                                onSaveCandidateLog = viewModel::saveCandidateToLog,
                                onRefreshUsb = {
                                    viewModel.refreshUsbStatus()
                                    viewModel.emitMessage(
                                        if (viewModel.uiState.value.usbStatus.isConnected) {
                                            "Perangkat USB OTG terdeteksi"
                                        } else {
                                            "Tidak ada perangkat USB OTG terhubung"
                                        }
                                    )
                                },
                            )
                            AppTab.KLINE -> KlineScreen(
                                state = state,
                                onRefreshUsb = {
                                    viewModel.refreshUsbStatus()
                                    viewModel.emitMessage(
                                        if (viewModel.uiState.value.usbStatus.isConnected) {
                                            "Perangkat USB OTG terdeteksi"
                                        } else {
                                            "Tidak ada perangkat USB OTG terdeteksi"
                                        }
                                    )
                                },
                                onConnectUsb = viewModel::requestConnectUsb,
                                onDisconnectUsb = { viewModel.disconnectUsbSerial() },
                                onBaudChange = viewModel::setKlineBaudRate,
                                onProtocolChange = viewModel::setKlineProtocolMode,
                                onTableIdChange = viewModel::setKlineTableId,
                                onStartOffsetChange = viewModel::setKlineStartOffset,
                                onReadLengthChange = viewModel::setKlineReadLength,
                                onChunkSizeChange = viewModel::setKlineChunkSize,
                                onToggleStripEcho = viewModel::toggleKlineStripEcho,
                                onFastInit = viewModel::runKlineFastInit,
                                onFiveBaudInit = viewModel::runKlineFiveBaudInit,
                                onStartRead = viewModel::startKlineEepromRead,
                                onStop = viewModel::stopKlineOperation,
                                onLoadToEditor = viewModel::loadCapturedKlineDumpIntoEditor,
                                onRawTxChange = viewModel::updateKlineRawTx,
                                onChecksumTypeChange = viewModel::setKlineChecksumType,
                                onSendRaw = viewModel::sendRawKlineFrame,
                                onClearLogs = viewModel::clearKlineLogs,
                                onCopyLogs = { text -> copyToClipboard(text, "Log K-Line") },
                            )
                            AppTab.HEX_EDITOR -> HexEditorScreen(
                                state = state,
                                onOpenFile = { openFileLauncher.launch(arrayOf("*/*")) },
                                onNewBuffer = { showNewBufferDialog = true },
                                onLoadSample = viewModel::loadPracticeDump,
                                onSaveBin = {
                                    val baseName = state.buffer.fileName.substringBeforeLast(".").ifBlank { "eeprom_edited" }
                                    saveBinLauncher.launch("${baseName}_edit.bin")
                                },
                                onSaveHex = {
                                    val baseName = state.buffer.fileName.substringBeforeLast(".").ifBlank { "eeprom_edited" }
                                    saveHexLauncher.launch("${baseName}_edit.hex")
                                },
                                onSelectOffset = { viewModel.selectOffset(it) },
                                onWriteByte = viewModel::writeByteAt,
                                onApplyHexText = viewModel::applyHexBytesAtOffset,
                                onFlipBit = viewModel::flipBitAtSelected,
                                onUndo = viewModel::undo,
                                onRedo = viewModel::redo,
                                onToggleAscii = viewModel::toggleAsciiColumn,
                                onSearch = viewModel::searchInBuffer,
                                onNextSearchMatch = viewModel::nextSearchMatch,
                                onJumpOffsetHex = viewModel::jumpToOffsetHex,
                                onSendToConverter = viewModel::loadCursorBytesIntoConverter,
                                onSetLength = viewModel::setSelectedLength,
                                onConsumeScroll = viewModel::consumePendingScroll,
                            )
                            AppTab.CONVERTER -> ConverterScreen(
                                state = state,
                                onDirectionChange = viewModel::setConverterDirection,
                                onHexInputChange = viewModel::updateConverterHexInput,
                                onIdInputChange = viewModel::updateConverterIdInput,
                                onPullFromCursor = viewModel::loadCursorBytesIntoConverter,
                                onCopyText = copyToClipboard,
                                onApplyHexToBuffer = { hexStr ->
                                    if (viewModel.applyHexBytesAtOffset(hexStr)) {
                                        viewModel.selectTab(AppTab.HEX_EDITOR)
                                    }
                                },
                                onSaveLog = viewModel::saveConverterResultToLog,
                            )
                            AppTab.DATABASE -> DatabaseScreen(
                                selectedProfile = state.selectedProfile,
                                savedLogs = savedLogs,
                                onSelectProfile = { profile ->
                                    viewModel.selectProfile(profile, jumpToReader = true)
                                    viewModel.emitMessage("Profil aktif: ${profile.name}")
                                },
                                onCopyText = copyToClipboard,
                                onReopenLog = viewModel::reopenLogInConverter,
                                onDeleteLog = viewModel::deleteLog,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.READER -> if (selected) Icons.Filled.Key else Icons.Outlined.Key
    AppTab.KLINE -> if (selected) Icons.Filled.Cable else Icons.Outlined.Cable
    AppTab.HEX_EDITOR -> if (selected) Icons.Filled.GridOn else Icons.Outlined.GridOn
    AppTab.CONVERTER -> if (selected) Icons.Filled.SwapHoriz else Icons.Outlined.SwapHoriz
    AppTab.DATABASE -> if (selected) Icons.Filled.Memory else Icons.Outlined.Memory
}
