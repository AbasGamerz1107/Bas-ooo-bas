package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ConversionMode
import com.example.domain.ConversionResult
import com.example.domain.HexEngine
import com.example.ui.ConverterDirection
import com.example.ui.MainUiState
import com.example.ui.theme.HexCodeStyle
import com.example.ui.theme.HexOffsetStyle
import com.example.ui.theme.KeyIdDisplayStyle
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalGreenContainer
import com.example.ui.theme.TechCyan
import com.example.ui.theme.TechCyanContainer

@Composable
fun ConverterScreen(
    state: MainUiState,
    onDirectionChange: (ConverterDirection) -> Unit,
    onHexInputChange: (String) -> Unit,
    onIdInputChange: (String) -> Unit,
    onPullFromCursor: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onApplyHexToBuffer: (String) -> Unit,
    onSaveLog: (ConversionMode, String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val parsedHexBytes = HexEngine.parseHexString(state.converterHexInput)
    val hexChecksums = parsedHexBytes?.let { HexEngine.calculateChecksums(it) }
    val primaryResult = state.converterResults.firstOrNull { it.mode == state.preferredConverterMode }
        ?: state.converterResults.firstOrNull { it.isValidNineDigit }
        ?: state.converterResults.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Konverter Hex ↔ ID Smart Key",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Konversi dua arah otomatis dengan 8 metode pembacaan EEPROM Honda (BE, LE, Word Swap, Nibble Swap, Invert & BCD).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Mode Switcher
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ConverterDirection.entries.forEachIndexed { index, dir ->
                    SegmentedButton(
                        selected = state.converterDirection == dir,
                        onClick = { onDirectionChange(dir) },
                        shape = SegmentedButtonDefaults.itemShape(index, ConverterDirection.entries.size),
                        modifier = Modifier.testTag("converter_dir_${dir.name}"),
                    ) {
                        Text(dir.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Input Panel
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
                    if (state.converterDirection == ConverterDirection.HEX_TO_ID) {
                        OutlinedTextField(
                            value = state.converterHexInput,
                            onValueChange = onHexInputChange,
                            label = { Text("Input Byte Hex (4–5 byte)") },
                            placeholder = { Text("Contoh: 04 7A 4B 00") },
                            textStyle = HexCodeStyle.copy(fontWeight = FontWeight.Bold),
                            singleLine = true,
                            isError = state.converterHexInput.isNotBlank() && parsedHexBytes == null,
                            trailingIcon = {
                                if (state.converterHexInput.isNotEmpty()) {
                                    IconButton(onClick = { onHexInputChange("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Bersihkan input")
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("converter_hex_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = onPullFromCursor,
                                enabled = state.buffer.isLoaded,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pull_from_hex_button"),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ambil dari Hex Editor", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "04 7A 4B 00",
                                "00 4B 7A 04",
                                "7A 04 00 4B",
                                "FB 85 B4 FF",
                            ).forEach { sample ->
                                FilterChip(
                                    selected = state.converterHexInput.trim().equals(sample, ignoreCase = true),
                                    onClick = { onHexInputChange(sample) },
                                    label = { Text(sample, style = HexOffsetStyle) },
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = state.converterIdInput,
                            onValueChange = onIdInputChange,
                            label = { Text("Input ID Smart Key (maks 9 digit)") },
                            placeholder = { Text("Contoh: 075123456") },
                            textStyle = KeyIdDisplayStyle,
                            singleLine = true,
                            trailingIcon = {
                                if (state.converterIdInput.isNotEmpty()) {
                                    IconButton(onClick = { onIdInputChange("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Bersihkan input")
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("converter_id_input"),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("075123456", "001234567", "123456789", "456009812").forEach { sampleId ->
                                FilterChip(
                                    selected = state.converterIdInput == sampleId,
                                    onClick = { onIdInputChange(sampleId) },
                                    label = { Text(sampleId, style = HexOffsetStyle) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary Hero Output Card
        if (primaryResult != null) {
            item {
                val heroTitle = if (state.converterDirection == ConverterDirection.HEX_TO_ID) {
                    "HASIL UTAMA (${primaryResult.mode.shortLabel})"
                } else {
                    "HEX UTAMA (${primaryResult.mode.shortLabel})"
                }
                val heroMainValue = if (state.converterDirection == ConverterDirection.HEX_TO_ID) {
                    primaryResult.groupedId ?: "Di luar rentang 9 digit"
                } else {
                    primaryResult.hexBytes
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = heroTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = heroMainValue,
                                style = KeyIdDisplayStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (state.converterDirection == ConverterDirection.HEX_TO_ID) {
                                    "Hex: ${primaryResult.hexBytes} • Desimal: ${primaryResult.decimalValue ?: "-"}"
                                } else {
                                    "ID: ${primaryResult.groupedId ?: "-"}"
                                },
                                style = HexOffsetStyle,
                                color = TechCyan,
                            )
                        }
                        IconButton(
                            onClick = {
                                val textToCopy = if (state.converterDirection == ConverterDirection.HEX_TO_ID) {
                                    primaryResult.idDigits ?: primaryResult.decimalValue ?: ""
                                } else {
                                    primaryResult.hexBytes
                                }
                                if (textToCopy.isNotEmpty()) onCopyText(textToCopy, textToCopy)
                            },
                        ) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Salin hasil utama",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // Checksum strip when in HEX -> ID mode
        if (state.converterDirection == ConverterDirection.HEX_TO_ID && hexChecksums != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("SUM8", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(hexChecksums.sum8Hex, style = HexCodeStyle.copy(fontWeight = FontWeight.Bold))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("XOR8", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(hexChecksums.xor8Hex, style = HexCodeStyle.copy(fontWeight = FontWeight.Bold))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("2's C", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(hexChecksums.twosCompHex, style = HexCodeStyle.copy(fontWeight = FontWeight.Bold))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("CRC16", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(hexChecksums.crc16CcittHex, style = HexCodeStyle.copy(fontWeight = FontWeight.Bold), color = TechCyan)
                        }
                    }
                }
            }
        }

        // All 8 Modes Breakdown
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = TechCyan, modifier = Modifier.size(18.dp))
                Text(
                    text = "Semua Metode Decoding Honda",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        if (state.converterResults.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (state.converterDirection == ConverterDirection.HEX_TO_ID) {
                            "Masukkan byte Hex genap (contoh: 04 7A 4B 00) untuk melihat konversi."
                        } else {
                            "Masukkan angka ID Smart Key antara 0 hingga 999999999."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(state.converterResults, key = { it.mode.name }) { result ->
                ConversionResultCard(
                    result = result,
                    direction = state.converterDirection,
                    hasLoadedBuffer = state.buffer.isLoaded,
                    onCopyId = {
                        val value = result.idDigits ?: result.decimalValue ?: return@ConversionResultCard
                        onCopyText(value, "ID ${result.groupedId ?: value}")
                    },
                    onCopyHex = { onCopyText(result.hexBytes, "Hex ${result.hexBytes}") },
                    onApplyToBuffer = { onApplyHexToBuffer(result.hexBytes) },
                    onSaveLog = {
                        val idStr = result.idDigits ?: return@ConversionResultCard
                        onSaveLog(result.mode, result.hexBytes, idStr)
                    },
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun ConversionResultCard(
    result: ConversionResult,
    direction: ConverterDirection,
    hasLoadedBuffer: Boolean,
    onCopyId: () -> Unit,
    onCopyHex: () -> Unit,
    onApplyToBuffer: () -> Unit,
    onSaveLog: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (result.isValidNineDigit) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.mode.fullLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = result.mode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (result.isValidNineDigit) SignalGreenContainer else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = if (result.isValidNineDigit) "VALID 9-DIGIT" else "NON-ID / BCD",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (result.isValidNineDigit) SignalGreen else SignalAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (direction == ConverterDirection.HEX_TO_ID) onCopyId() else onCopyHex()
                        },
                ) {
                    Text(
                        text = if (direction == ConverterDirection.HEX_TO_ID) {
                            result.groupedId ?: (result.decimalValue ?: "Bukan BCD valid")
                        } else {
                            result.hexBytes
                        },
                        style = HexCodeStyle.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = MaterialTheme.typography.titleLarge.fontSize,
                        ),
                        color = if (result.isValidNineDigit) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (direction == ConverterDirection.HEX_TO_ID) {
                            "Hex: ${result.hexBytes}"
                        } else {
                            "Desimal: ${result.decimalValue ?: "-"}"
                        },
                        style = HexOffsetStyle,
                        color = TechCyan,
                    )
                }

                IconButton(
                    onClick = {
                        if (direction == ConverterDirection.HEX_TO_ID) onCopyId() else onCopyHex()
                    },
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin", tint = TechCyan)
                }
            }

            if (result.isValidNineDigit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onApplyToBuffer,
                        enabled = hasLoadedBuffer,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tulis ke Hex", maxLines = 1)
                    }
                    Button(
                        onClick = onSaveLog,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan Log", maxLines = 1)
                    }
                }
            }
        }
    }
}
