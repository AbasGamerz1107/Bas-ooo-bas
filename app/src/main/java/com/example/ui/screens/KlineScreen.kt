package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.HexEngine
import com.example.domain.KlineChecksumType
import com.example.domain.KlineLogDirection
import com.example.domain.KlineProtocolMode
import com.example.ui.MainUiState
import com.example.ui.theme.HexCodeStyle
import com.example.ui.theme.HexOffsetStyle
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenContainer
import com.example.ui.theme.TechCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KlineScreen(
    state: MainUiState,
    onRefreshUsb: () -> Unit,
    onConnectUsb: () -> Unit,
    onDisconnectUsb: () -> Unit,
    onBaudChange: (Int) -> Unit,
    onProtocolChange: (KlineProtocolMode) -> Unit,
    onTableIdChange: (String) -> Unit,
    onStartOffsetChange: (String) -> Unit,
    onReadLengthChange: (Int) -> Unit,
    onChunkSizeChange: (Int) -> Unit,
    onToggleStripEcho: () -> Unit,
    onFastInit: () -> Unit,
    onFiveBaudInit: () -> Unit,
    onStartRead: () -> Unit,
    onStop: () -> Unit,
    onLoadToEditor: () -> Unit,
    onRawTxChange: (String) -> Unit,
    onChecksumTypeChange: (KlineChecksumType) -> Unit,
    onSendRaw: () -> Unit,
    onClearLogs: () -> Unit,
    onCopyLogs: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kline = state.kline
    val consoleState = rememberLazyListState()

    LaunchedEffect(kline.logs.size) {
        if (kline.logs.isNotEmpty()) {
            consoleState.animateScrollToItem(kline.logs.lastIndex)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. USB FTDI Connection Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (kline.isConnected) SignalGreen else MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            kline.isConnected -> SignalGreen
                                            state.usbStatus.isConnected -> SignalAmber
                                            else -> MaterialTheme.colorScheme.outline
                                        }
                                    ),
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.Usb,
                                contentDescription = null,
                                tint = if (kline.isConnected) SignalGreen else TechCyan,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        kline.isConnected -> "${kline.chipFamilyLabel} Terhubung (${kline.baudRate} bps)"
                                        state.usbStatus.isConnected -> state.usbStatus.deviceName ?: "Perangkat USB OTG Siap"
                                        else -> "Adaptor FTDI / K-Line Belum Terdeteksi"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when {
                                        state.usbStatus.vendorIdHex != null ->
                                            "VID:${state.usbStatus.vendorIdHex}  PID:${state.usbStatus.productIdHex}  •  8N1"
                                        else -> "Support FTDI FT232R/FT-X, CH340, CP2102, PL2303"
                                    },
                                    style = HexOffsetStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = onRefreshUsb) {
                            Icon(Icons.Default.Refresh, contentDescription = "Cek ulang USB OTG")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!kline.isConnected) {
                            Button(
                                onClick = onConnectUsb,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kline_connect_usb_button"),
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Hubungkan FTDI / OTG")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onDisconnectUsb,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kline_disconnect_usb_button"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            ) {
                                Icon(
                                    Icons.Default.LinkOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Putuskan", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // 2. Protocol & K-Line Configuration Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Pengaturan K-Line & Pembacaan EEPROM", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))

                    // Baud rate selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(10400, 9600, 19200, 38400, 57600, 115200).forEach { baud ->
                            FilterChip(
                                selected = kline.baudRate == baud,
                                onClick = { onBaudChange(baud) },
                                label = {
                                    Text(
                                        text = if (baud == 10400) "10400 (K-Line)" else baud.toString(),
                                        style = HexOffsetStyle,
                                    )
                                },
                            )
                        }
                    }

                    // Protocol selector
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        KlineProtocolMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = kline.protocolMode == mode,
                                onClick = { onProtocolChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, KlineProtocolMode.entries.size),
                            ) {
                                Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    Text(
                        text = kline.protocolMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TechCyan,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (kline.protocolMode == KlineProtocolMode.HONDA_72_TABLE) {
                            OutlinedTextField(
                                value = kline.tableIdHex,
                                onValueChange = onTableIdChange,
                                label = { Text("Table ID") },
                                prefix = { Text("0x", style = HexOffsetStyle) },
                                singleLine = true,
                                textStyle = HexCodeStyle,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                modifier = Modifier.weight(0.9f),
                            )
                        }
                        OutlinedTextField(
                            value = kline.startOffsetHex,
                            onValueChange = onStartOffsetChange,
                            label = { Text("Offset Awal") },
                            prefix = { Text("0x", style = HexOffsetStyle) },
                            singleLine = true,
                            textStyle = HexCodeStyle,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.weight(1.1f),
                        )
                    }

                    // Read size & Chunk chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Ukuran:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf(128, 256, 512, 1024).forEach { sz ->
                            FilterChip(
                                selected = kline.readLengthBytes == sz,
                                onClick = { onReadLengthChange(sz) },
                                label = { Text("${sz}B", style = HexOffsetStyle) },
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Chunk:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf(8, 16, 32).forEach { ck ->
                            FilterChip(
                                selected = kline.chunkSizeBytes == ck,
                                onClick = { onChunkSizeChange(ck) },
                                label = { Text("${ck}B", style = HexOffsetStyle) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hapus Echo Half-Duplex", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Otomatis membuang byte pantulan TX di jalur K-Line 1 kabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = kline.stripEcho,
                            onCheckedChange = { onToggleStripEcho() },
                        )
                    }
                }
            }
        }

        // 3. Init & Read Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onFastInit,
                        enabled = kline.isConnected && !kline.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kline_fast_init_button"),
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fast Init")
                    }
                    OutlinedButton(
                        onClick = onFiveBaudInit,
                        enabled = kline.isConnected && !kline.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kline_5baud_init_button"),
                    ) {
                        Text("5-Baud (0x33)")
                    }
                }

                if (kline.isBusy) {
                    Button(
                        onClick = onStop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("kline_stop_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Hentikan Proses")
                    }
                    LinearProgressIndicator(
                        progress = { kline.readProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Button(
                        onClick = onStartRead,
                        enabled = kline.isConnected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("kline_read_eeprom_button"),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Baca EEPROM via K-Line (${kline.readLengthBytes}B)")
                    }
                }

                if (kline.capturedBytes.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SignalGreenContainer,
                        border = BorderStroke(1.dp, SignalGreen),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${kline.capturedBytes.size} byte siap dimuat",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SignalGreen,
                            )
                            Button(
                                onClick = onLoadToEditor,
                                colors = ButtonDefaults.buttonColors(containerColor = SignalGreen, contentColor = MaterialTheme.colorScheme.background),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("kline_load_editor_button"),
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Buka di Hex")
                            }
                        }
                    }
                }
            }
        }

        // 4. Live TX/RX Console Terminal
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "TERMINAL TX/RX (${kline.logs.size})",
                            style = HexOffsetStyle.copy(fontWeight = FontWeight.Bold),
                            color = TechCyan,
                        )
                        Row {
                            IconButton(
                                onClick = {
                                    val text = kline.logs.joinToString("\n") { "[${it.direction.name}] ${it.message}" }
                                    onCopyLogs(text)
                                },
                                enabled = kline.logs.isNotEmpty(),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Salin log", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = onClearLogs,
                                enabled = kline.logs.isNotEmpty(),
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Bersihkan log", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (kline.logs.isEmpty()) {
                        Text(
                            text = "Siap. Colok adaptor FTDI + transceiver K-Line (L9637D / LM393) ke HP via OTG lalu tekan Hubungkan.",
                            style = HexOffsetStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    } else {
                        LazyColumn(
                            state = consoleState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            items(kline.logs, key = { it.id }) { entry ->
                                val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(entry.timestampMs))
                                val dirColor = when (entry.direction) {
                                    KlineLogDirection.TX -> SignalAmber
                                    KlineLogDirection.RX -> TechCyan
                                    KlineLogDirection.OK -> SignalGreen
                                    KlineLogDirection.ERR -> MaterialTheme.colorScheme.error
                                    KlineLogDirection.SYS -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "$timeStr ",
                                        style = HexOffsetStyle.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    )
                                    Text(
                                        text = when (entry.direction) {
                                            KlineLogDirection.TX -> "TX> "
                                            KlineLogDirection.RX -> "RX< "
                                            KlineLogDirection.OK -> "OK  "
                                            KlineLogDirection.ERR -> "ERR "
                                            KlineLogDirection.SYS -> "SYS "
                                        },
                                        style = HexOffsetStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = dirColor,
                                    )
                                    Text(
                                        text = entry.message,
                                        style = HexOffsetStyle.copy(fontSize = 11.sp),
                                        color = dirColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Raw Manual Frame Sender
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Kirim Frame Hex Manual", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KlineChecksumType.entries.forEach { cs ->
                            FilterChip(
                                selected = kline.rawChecksumType == cs,
                                onClick = { onChecksumTypeChange(cs) },
                                label = { Text(cs.label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = kline.rawTxInput,
                            onValueChange = onRawTxChange,
                            placeholder = { Text("72 05 71 00") },
                            singleLine = true,
                            textStyle = HexCodeStyle,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kline_raw_tx_input"),
                        )
                        Button(
                            onClick = onSendRaw,
                            enabled = kline.isConnected && !kline.isBusy,
                            modifier = Modifier.height(52.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim frame hex")
                        }
                    }
                }
            }
        }

        // 6. Important Wiring Note
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = SignalAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Catatan Wiring: Gunakan modul FTDI FT232RL/FT-X + transceiver K-Line 12V (L9637D / LM393 / MC33290) ke soket DLC (K-Line, Massa, 12V) dengan kontak ON. Sebagian ECM terbaru mengunci akses dump penuh via K-Line standar dan memerlukan mode boot/baca langsung IC EEPROM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}
