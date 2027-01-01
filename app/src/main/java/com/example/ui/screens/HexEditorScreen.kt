package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.ConversionMode
import com.example.domain.HexEngine
import com.example.ui.MainUiState
import com.example.ui.theme.HexCodeStyle
import com.example.ui.theme.HexOffsetStyle
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberContainer
import com.example.ui.theme.TechCyan

@Composable
fun HexEditorScreen(
    state: MainUiState,
    onOpenFile: () -> Unit,
    onNewBuffer: () -> Unit,
    onLoadSample: () -> Unit,
    onSaveBin: () -> Unit,
    onSaveHex: () -> Unit,
    onSelectOffset: (Int) -> Unit,
    onWriteByte: (Int, Byte, Boolean) -> Unit,
    onApplyHexText: (String, Int?) -> Boolean,
    onFlipBit: (Int) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleAscii: () -> Unit,
    onSearch: (String) -> Unit,
    onNextSearchMatch: () -> Unit,
    onJumpOffsetHex: (String) -> Unit,
    onSendToConverter: () -> Unit,
    onSetLength: (Int) -> Unit,
    onConsumeScroll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showGoTo by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showSaveMenu by remember { mutableStateOf(false) }
    var showEditByteDialog by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf(state.searchQuery) }

    if (!state.buffer.isLoaded) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Panel Hex Editor Siaga",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Buka file .bin / .eep / .hex, buat buffer kosong (24Cxx/93Cxx), atau muat contoh struktur untuk mulai mengedit byte.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(onClick = onOpenFile, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buka File")
                        }
                        OutlinedButton(onClick = onNewBuffer, modifier = Modifier.weight(1f)) {
                            Text("Buffer Baru")
                        }
                    }
                    OutlinedButton(onClick = onLoadSample, modifier = Modifier.fillMaxWidth()) {
                        Text("Muat Contoh Struktur (${state.selectedProfile.code})", color = SignalAmber)
                    }
                }
            }
        }
        return
    }

    val buffer = state.buffer
    val detectedRanges = remember(state.candidates) {
        buildSet {
            state.candidates.forEach { c ->
                for (i in c.offset until c.offset + 4) add(i)
                c.backupOffset?.let { b -> for (i in b until b + 4) add(i) }
            }
        }
    }

    if (showGoTo) {
        GoToOffsetDialog(
            maxOffset = buffer.bytes.lastIndex,
            currentOffset = buffer.selectedOffset,
            onDismiss = { showGoTo = false },
            onJump = {
                onJumpOffsetHex(it)
                showGoTo = false
            },
        )
    }

    if (showEditByteDialog) {
        EditByteDialog(
            offset = buffer.selectedOffset,
            currentByte = buffer.bytes[buffer.selectedOffset],
            onDismiss = { showEditByteDialog = false },
            onSave = { text, _ ->
                if (onApplyHexText(text, buffer.selectedOffset)) {
                    showEditByteDialog = false
                }
            },
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val bytesPerRow = if (maxWidth >= 600.dp) 16 else 8
        val rowCount = (buffer.bytes.size + bytesPerRow - 1) / bytesPerRow
        val listState = rememberLazyListState()

        LaunchedEffect(state.pendingScrollOffset, bytesPerRow) {
            val target = state.pendingScrollOffset ?: return@LaunchedEffect
            val rowIdx = (target / bytesPerRow).coerceIn(0, (rowCount - 1).coerceAtLeast(0))
            listState.animateScrollToItem(rowIdx)
            onConsumeScroll()
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Workshop Toolbar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = buffer.fileName + if (buffer.isDirty) " •" else "",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${buffer.bytes.size}B • Cursor 0x${HexEngine.offsetToHex(buffer.selectedOffset)}",
                                style = HexOffsetStyle,
                                color = TechCyan,
                            )
                        }
                        IconButton(onClick = onUndo, enabled = state.canUndo) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = stringResource(R.string.action_undo),
                            )
                        }
                        IconButton(onClick = onRedo, enabled = state.canRedo) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = stringResource(R.string.action_redo),
                            )
                        }
                        IconButton(onClick = { showGoTo = true }) {
                            Icon(Icons.Default.MyLocation, contentDescription = stringResource(R.string.action_goto))
                        }
                        IconButton(onClick = { showSearchBar = !showSearchBar }) {
                            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.action_search))
                        }
                        Box {
                            IconButton(
                                onClick = { showSaveMenu = true },
                                modifier = Modifier.testTag("hex_save_menu_button"),
                            ) {
                                Icon(
                                    Icons.Default.Save,
                                    contentDescription = "Simpan file EEPROM",
                                    tint = if (buffer.isDirty) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            DropdownMenu(
                                expanded = showSaveMenu,
                                onDismissRequest = { showSaveMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Simpan sebagai .BIN") },
                                    onClick = {
                                        showSaveMenu = false
                                        onSaveBin()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Ekspor Intel .HEX") },
                                    onClick = {
                                        showSaveMenu = false
                                        onSaveHex()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Buka File Lain...") },
                                    onClick = {
                                        showSaveMenu = false
                                        onOpenFile()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Buffer Baru...") },
                                    onClick = {
                                        showSaveMenu = false
                                        onNewBuffer()
                                    },
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = searchText,
                                onValueChange = {
                                    searchText = it
                                    onSearch(it)
                                },
                                placeholder = { Text("Cari hex (AA 55) atau teks") },
                                singleLine = true,
                                textStyle = HexCodeStyle,
                                trailingIcon = {
                                    if (searchText.isNotEmpty()) {
                                        IconButton(onClick = {
                                            searchText = ""
                                            onSearch("")
                                        }) {
                                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hex_search_input"),
                            )
                            if (state.searchMatches.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onNextSearchMatch,
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) {
                                    Text(
                                        "${state.activeSearchMatchIndex + 1}/${state.searchMatches.size}",
                                        style = HexOffsetStyle,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Column Header Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ADDR",
                    style = HexOffsetStyle.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(42.dp),
                )
                Row(modifier = Modifier.weight(1f)) {
                    for (col in 0 until bytesPerRow) {
                        Text(
                            text = String.format("%02X", col),
                            style = HexOffsetStyle.copy(fontSize = 10.sp),
                            color = SignalAmber.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (state.showAscii) {
                    Text(
                        text = "ASCII",
                        style = HexOffsetStyle.copy(fontSize = 10.sp),
                        color = TechCyan,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .width(if (bytesPerRow == 16) 114.dp else 64.dp)
                            .clickable { onToggleAscii() },
                    )
                } else {
                    IconButton(
                        onClick = onToggleAscii,
                    ) {
                        Icon(
                            Icons.Default.Visibility,
                            contentDescription = stringResource(R.string.cd_toggle_ascii),
                            modifier = Modifier.size(18.dp),
                            tint = TechCyan,
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Main Scrolling Hex Grid
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(
                    count = rowCount,
                    key = { row -> row },
                ) { row ->
                    val baseOffset = row * bytesPerRow
                    val rowVersion = buffer.version // read version to trigger recomposition on mutation
                    val isSelectedRow = buffer.selectedOffset in baseOffset until (baseOffset + bytesPerRow)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelectedRow) {
                                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .padding(horizontal = 8.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = HexEngine.offsetToHex(baseOffset),
                            style = HexOffsetStyle,
                            color = if (isSelectedRow) SignalAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(42.dp),
                        )

                        Row(modifier = Modifier.weight(1f)) {
                            for (col in 0 until bytesPerRow) {
                                val off = baseOffset + col
                                if (off < buffer.bytes.size) {
                                    val bVal = buffer.bytes[off]
                                    val isCursor = off == buffer.selectedOffset
                                    val isInRange = off in buffer.selectedOffset until (buffer.selectedOffset + buffer.selectedLength)
                                    val isModified = off in buffer.modifiedOffsets
                                    val isDetectedKey = off in detectedRanges
                                    val isFF = (bVal.toInt() and 0xFF) == 0xFF
                                    val isZero = bVal == 0.toByte()

                                    val cellBg = when {
                                        isCursor -> SignalAmberContainer
                                        isInRange -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        isModified -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        else -> Color.Transparent
                                    }
                                    val textColor = when {
                                        isCursor -> SignalAmber
                                        isModified -> MaterialTheme.colorScheme.primary
                                        isDetectedKey -> TechCyan
                                        isFF -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        isZero -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(cellBg)
                                            .then(
                                                if (isCursor) {
                                                    Modifier.border(1.dp, SignalAmber, RoundedCornerShape(4.dp))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .drawBehind {
                                                if (isDetectedKey && !isCursor) {
                                                    drawLine(
                                                        color = TechCyan,
                                                        start = Offset(2f, size.height - 2f),
                                                        end = Offset(size.width - 2f, size.height - 2f),
                                                        strokeWidth = 2.5f,
                                                    )
                                                }
                                            }
                                            .clickable {
                                                if (isCursor) showEditByteDialog = true else onSelectOffset(off)
                                            },
                                    ) {
                                        Text(
                                            text = HexEngine.byteToHex(bVal),
                                            style = HexCodeStyle.copy(
                                                fontSize = if (bytesPerRow == 16) 11.sp else 13.sp,
                                                fontWeight = if (isCursor || isModified || isDetectedKey) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = textColor,
                                            maxLines = 1,
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (state.showAscii) {
                            val ascii = buildString {
                                for (col in 0 until bytesPerRow) {
                                    val off = baseOffset + col
                                    if (off < buffer.bytes.size) {
                                        append(HexEngine.byteToPrintableAscii(buffer.bytes[off]))
                                    }
                                }
                            }
                            Text(
                                text = ascii,
                                style = HexOffsetStyle.copy(fontSize = 11.sp),
                                color = TechCyan.copy(alpha = 0.85f),
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                modifier = Modifier
                                    .width(if (bytesPerRow == 16) 114.dp else 64.dp)
                                    .padding(start = 4.dp)
                                    .clickable { onToggleAscii() },
                            )
                        }
                    }
                    // Suppress unused warning on rowVersion
                    @Suppress("UNUSED_EXPRESSION")
                    rowVersion
                }
            }

            // Docked Bottom Inspector & Live Convert to ID Panel
            DockedByteInspector(
                state = state,
                onEditDialog = { showEditByteDialog = true },
                onStepByte = { delta ->
                    val off = buffer.selectedOffset
                    val next = ((buffer.bytes[off].toInt() and 0xFF) + delta) and 0xFF
                    onWriteByte(off, next.toByte(), false)
                },
                onQuickFill = { value -> onWriteByte(buffer.selectedOffset, value, true) },
                onFlipBit = onFlipBit,
                onSetLength = onSetLength,
                onSendToConverter = onSendToConverter,
                onToggleAscii = onToggleAscii,
            )
        }
    }
}

@Composable
private fun DockedByteInspector(
    state: MainUiState,
    onEditDialog: () -> Unit,
    onStepByte: (Int) -> Unit,
    onQuickFill: (Byte) -> Unit,
    onFlipBit: (Int) -> Unit,
    onSetLength: (Int) -> Unit,
    onSendToConverter: () -> Unit,
    onToggleAscii: () -> Unit,
) {
    val buffer = state.buffer
    val off = buffer.selectedOffset.coerceIn(0, buffer.bytes.lastIndex)
    val bVal = buffer.bytes[off]
    val uVal = bVal.toInt() and 0xFF
    val sliceEnd = (off + buffer.selectedLength.coerceAtLeast(4)).coerceAtMost(buffer.bytes.size)
    val previewSlice = buffer.bytes.copyOfRange(off, sliceEnd)
    val previewHex = HexEngine.bytesToHex(previewSlice)
    val previewConv = HexEngine.convertBytes(previewSlice, state.selectedProfile.preferredMode)
    val binaryStr = HexEngine.byteToBinary(bVal)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top Inspector Row: Offset + Hex Value + Steppers + Edit Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "0x${HexEngine.offsetToHex(off)}  •  DEC $uVal  •  '${HexEngine.byteToPrintableAscii(bVal)}'",
                        style = HexOffsetStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "HEX ${HexEngine.byteToHex(bVal)}  ($previewHex)",
                        style = HexCodeStyle.copy(fontWeight = FontWeight.Bold),
                        color = SignalAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalIconButton(
                    onClick = { onStepByte(-1) },
                    modifier = Modifier.testTag("hex_decrement_byte"),
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Kurangi nilai byte")
                }
                FilledTonalIconButton(
                    onClick = { onStepByte(1) },
                    modifier = Modifier.testTag("hex_increment_byte"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah nilai byte")
                }
                FilledTonalIconButton(
                    onClick = onEditDialog,
                    modifier = Modifier.testTag("hex_edit_byte_button"),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit byte")
                }
            }

            // Live 8-Bit Toggle Pills grouped as High Nibble (b7..b4) and Low Nibble (b3..b0)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val hiNibble = String.format("%X", (uVal ushr 4) and 0x0F)
                val loNibble = String.format("%X", uVal and 0x0F)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "HI:$hiNibble",
                        style = HexOffsetStyle.copy(fontSize = 10.sp),
                        color = TechCyan,
                        modifier = Modifier.width(34.dp),
                    )
                    for (i in 0 until 4) {
                        val bitIndex = 7 - i
                        val bitChar = binaryStr[i]
                        val isOne = bitChar == '1'
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isOne) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (isOne) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { onFlipBit(bitIndex) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "b$bitIndex",
                                    style = HexOffsetStyle.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = bitChar.toString(),
                                    style = HexCodeStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = if (isOne) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "LO:$loNibble",
                        style = HexOffsetStyle.copy(fontSize = 10.sp),
                        color = SignalAmber,
                        modifier = Modifier.width(34.dp),
                    )
                    for (i in 4 until 8) {
                        val bitIndex = 7 - i
                        val bitChar = binaryStr[i]
                        val isOne = bitChar == '1'
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isOne) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    1.dp,
                                    if (isOne) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { onFlipBit(bitIndex) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "b$bitIndex",
                                    style = HexOffsetStyle.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = bitChar.toString(),
                                    style = HexCodeStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = if (isOne) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Quick Actions & Live Smart Key ID Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSendToConverter() }
                        .testTag("hex_live_convert_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LIVE ID (${state.selectedProfile.preferredMode.shortLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TechCyan,
                                maxLines = 1,
                            )
                            Text(
                                text = previewConv.groupedId ?: "> 9 digit (Coba LE/Swap)",
                                style = HexCodeStyle.copy(fontWeight = FontWeight.Bold),
                                color = if (previewConv.isValidNineDigit) MaterialTheme.colorScheme.onSurface else SignalAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Default.SwapHoriz,
                            contentDescription = "Buka di Konverter",
                            tint = TechCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                FilterChip(
                    selected = false,
                    onClick = { onQuickFill(0x00) },
                    label = { Text("00", style = HexCodeStyle) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onQuickFill(0xFF.toByte()) },
                    label = { Text("FF", style = HexCodeStyle) },
                )
                IconButton(onClick = onToggleAscii) {
                    Icon(
                        if (state.showAscii) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = stringResource(R.string.cd_toggle_ascii),
                        tint = TechCyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
