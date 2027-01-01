package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.CandidateConfidence
import com.example.domain.HexEngine
import com.example.domain.HondaEcmProfile
import com.example.domain.SmartKeyCandidate
import com.example.ui.MainUiState
import com.example.ui.theme.HexCodeStyle
import com.example.ui.theme.HexOffsetStyle
import com.example.ui.theme.KeyIdDisplayStyle
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberContainer
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenContainer
import com.example.ui.theme.TechCyan
import com.example.ui.theme.TechCyanContainer

@Composable
fun ReaderScreen(
    state: MainUiState,
    onOpenFile: () -> Unit,
    onLoadSample: () -> Unit,
    onNewBuffer: () -> Unit,
    onSelectProfile: (HondaEcmProfile) -> Unit,
    onCopyText: (String, String) -> Unit,
    onJumpToHex: (Int) -> Unit,
    onOpenInConverter: (SmartKeyCandidate) -> Unit,
    onSaveCandidateLog: (SmartKeyCandidate) -> Unit,
    onRefreshUsb: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showProfileDialog by remember { mutableStateOf(false) }

    if (showProfileDialog) {
        ProfilePickerDialog(
            selectedProfile = state.selectedProfile,
            onDismiss = { showProfileDialog = false },
            onSelect = {
                onSelectProfile(it)
                showProfileDialog = false
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Hero Banner with real ECU chip image & workshop overlay
        item {
            EcmHeroBanner(
                state = state,
                onRefreshUsb = onRefreshUsb,
                onOpenProfilePicker = { showProfileDialog = true },
            )
        }

        // Primary Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenFile,
                    modifier = Modifier
                        .weight(1.25f)
                        .height(52.dp)
                        .testTag("open_eeprom_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = stringResource(R.string.cd_open_file),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Buka BIN/HEX",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FilledTonalButton(
                    onClick = onNewBuffer,
                    modifier = Modifier
                        .weight(0.85f)
                        .height(52.dp)
                        .testTag("new_buffer_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.AddBox,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Baru", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onLoadSample,
                    modifier = Modifier
                        .weight(0.9f)
                        .height(52.dp)
                        .testTag("load_sample_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = SignalAmber,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Contoh", maxLines = 1, color = SignalAmber)
                }
            }
        }

        if (state.isLoadingFile) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Membaca & memindai dump EEPROM...")
                    }
                }
            }
        }

        // Loaded File Summary & Checksum Strip
        if (state.buffer.isLoaded) {
            item {
                BufferInfoCard(
                    state = state,
                    onJumpToHex = { onJumpToHex(state.buffer.selectedOffset) },
                )
            }

            // Section Title: Smart Key ID Results
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Hasil Baca ID Smart Key",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Text(
                        text = "${state.candidates.size} ditemukan",
                        style = MaterialTheme.typography.labelMedium,
                        color = TechCyan,
                    )
                }
            }

            if (state.candidates.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Tidak ada blok 4-byte terdeteksi otomatis",
                                style = MaterialTheme.typography.titleMedium,
                                color = SignalAmber,
                            )
                            Text(
                                text = "File ini kemungkinan masih kosong (FF/00) atau menggunakan offset khusus. Buka Hex Editor untuk memilih alamat manual lalu kirim ke Konverter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(onClick = { onJumpToHex(0) }) {
                                Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Buka Hex Editor")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = state.candidates,
                    key = { "${it.offset}_${it.mode.name}_${it.formattedHex}" },
                ) { candidate ->
                    SmartKeyCandidateCard(
                        candidate = candidate,
                        isSample = state.buffer.isSample,
                        onCopyId = { onCopyText(candidate.formattedId, "ID Smart Key ${candidate.groupedId}") },
                        onCopyHex = { onCopyText(candidate.formattedHex, "Hex ${candidate.formattedHex}") },
                        onJumpHex = { onJumpToHex(candidate.offset) },
                        onOpenConverter = { onOpenInConverter(candidate) },
                        onSaveLog = { onSaveCandidateLog(candidate) },
                    )
                }
            }
        } else {
            // Clean Empty State Card
            item {
                EmptyDumpCard(
                    profile = state.selectedProfile,
                    onOpenFile = onOpenFile,
                    onLoadSample = onLoadSample,
                )
            }
        }

        // Quick ECM Profile Notes
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = TechCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Catatan Profil ${state.selectedProfile.name}",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = state.selectedProfile.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "IC: ${state.selectedProfile.eepromChip}  •  Offset Default: 0x${HexEngine.offsetToHex(state.selectedProfile.primaryOffset)}  •  Mode: ${state.selectedProfile.preferredMode.shortLabel}",
                            style = HexOffsetStyle,
                            color = TechCyan,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun EcmHeroBanner(
    state: MainUiState,
    onRefreshUsb: () -> Unit,
    onOpenProfilePicker: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ecm_hero)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(192.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface),
    ) {
        AsyncImage(
            model = R.drawable.img_ecm_hero,
            contentDescription = stringResource(R.string.cd_hero_banner),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x880D1117),
                            Color(0xCC0D1117),
                            Color(0xF50D1117),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (state.usbStatus.isConnected) SignalGreenContainer else Color(0xCC1F2630),
                    border = BorderStroke(
                        1.dp,
                        if (state.usbStatus.isConnected) SignalGreen else MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier.clickable { onRefreshUsb() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (state.usbStatus.isConnected) SignalGreen else SignalAmber),
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Usb,
                            contentDescription = null,
                            tint = if (state.usbStatus.isConnected) SignalGreen else Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (state.usbStatus.isConnected) {
                                state.usbStatus.chipHint ?: "USB OTG"
                            } else {
                                "USB OTG Siaga"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_usb),
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                if (state.buffer.isSample) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SignalAmberContainer,
                        border = BorderStroke(1.dp, SignalAmber),
                    ) {
                        Text(
                            text = "CONTOH LATIHAN",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Honda ECM EEPROM Reader",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xDD161B22),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenProfilePicker() }
                        .testTag("select_ecm_profile_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.selectedProfile.name} (${state.selectedProfile.code})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${state.selectedProfile.unitType} • ${state.selectedProfile.eepromChip}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TechCyan,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Ganti profil ECM",
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BufferInfoCard(
    state: MainUiState,
    onJumpToHex: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.buffer.fileName + if (state.buffer.isDirty) " •" else "",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${state.buffer.bytes.size} byte • ${state.buffer.formatLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = onJumpToHex,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("open_hex_from_info_button"),
                ) {
                    Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hex Editor", style = MaterialTheme.typography.labelLarge)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ChecksumMiniBadge("SUM8", state.checksum.sum8Hex)
                ChecksumMiniBadge("XOR8", state.checksum.xor8Hex)
                ChecksumMiniBadge("2's C", state.checksum.twosCompHex)
                ChecksumMiniBadge("CRC16", state.checksum.crc16CcittHex, accent = TechCyan)
            }
        }
    }
}

@Composable
private fun ChecksumMiniBadge(label: String, value: String, accent: Color = Color.Unspecified) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = HexCodeStyle.copy(fontWeight = FontWeight.Bold),
            color = if (accent != Color.Unspecified) accent else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SmartKeyCandidateCard(
    candidate: SmartKeyCandidate,
    isSample: Boolean,
    onCopyId: () -> Unit,
    onCopyHex: () -> Unit,
    onJumpHex: () -> Unit,
    onOpenConverter: () -> Unit,
    onSaveLog: () -> Unit,
) {
    val accentColor = when (candidate.confidence) {
        CandidateConfidence.HIGH -> SignalGreen
        CandidateConfidence.PROFILE -> TechCyan
        CandidateConfidence.SCAN -> SignalAmber
    }
    val containerColor = when (candidate.confidence) {
        CandidateConfidence.HIGH -> SignalGreenContainer
        CandidateConfidence.PROFILE -> TechCyanContainer
        CandidateConfidence.SCAN -> SignalAmberContainer
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_key_card_${candidate.offset}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = candidate.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = containerColor,
                ) {
                    Text(
                        text = candidate.mode.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            // Big 9-digit Smart Key ID Display
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCopyId() },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = if (isSample) "ID SMART KEY (CONTOH)" else "ID SMART KEY (9 DIGIT)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = candidate.groupedId,
                            style = KeyIdDisplayStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onCopyId) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_id),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Offset: 0x${HexEngine.offsetToHex(candidate.offset)}" +
                            (candidate.backupOffset?.let { " / 0x${HexEngine.offsetToHex(it)}" } ?: ""),
                        style = HexOffsetStyle,
                        color = SignalAmber,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onCopyHex() },
                    ) {
                        Text(
                            text = "HEX: ${candidate.formattedHex}",
                            style = HexCodeStyle,
                            color = TechCyan,
                        )
                    }
                }
            }

            Text(
                text = candidate.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onJumpHex,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Hex", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenConverter,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Konversi", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                Button(
                    onClick = onSaveLog,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Simpan", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EmptyDumpCard(
    profile: HondaEcmProfile,
    onOpenFile: () -> Unit,
    onLoadSample: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Memory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                text = stringResource(R.string.label_no_file),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.hint_no_file),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenFile,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Pilih File Dump")
                }
                OutlinedButton(
                    onClick = onLoadSample,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Coba ${profile.code}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
