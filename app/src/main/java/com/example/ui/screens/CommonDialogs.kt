package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.domain.ChipPreset
import com.example.domain.HexEngine
import com.example.domain.HondaEcmCatalog
import com.example.domain.HondaEcmProfile
import com.example.ui.theme.HexCodeStyle
import com.example.ui.theme.TechCyan

@Composable
fun NewBufferDialog(
    onDismiss: () -> Unit,
    onCreate: (ChipPreset, Byte) -> Unit,
) {
    var selectedPreset by remember { mutableStateOf(HondaEcmCatalog.chipPresets[3]) } // 24C04
    var fillWithFF by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Buat Buffer EEPROM Baru",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pilih kapasitas IC EEPROM:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(HondaEcmCatalog.chipPresets) { preset ->
                        val selected = preset == selectedPreset
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedPreset = preset },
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
                                    tint = if (selected) MaterialTheme.colorScheme.primary else TechCyan,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.name,
                                        style = HexCodeStyle.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = preset.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Isi awal byte:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = fillWithFF,
                        onClick = { fillWithFF = true },
                        label = { Text("FF (Kosong IC)", style = HexCodeStyle) },
                    )
                    FilterChip(
                        selected = !fillWithFF,
                        onClick = { fillWithFF = false },
                        label = { Text("00 (Nol)", style = HexCodeStyle) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(selectedPreset, if (fillWithFF) 0xFF.toByte() else 0x00.toByte())
                },
                modifier = Modifier.testTag("confirm_new_buffer_button"),
            ) {
                Text("Buat Buffer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun GoToOffsetDialog(
    maxOffset: Int,
    currentOffset: Int,
    onDismiss: () -> Unit,
    onJump: (String) -> Unit,
) {
    var input by remember { mutableStateOf(HexEngine.offsetToHex(currentOffset)) }
    val parsed = HexEngine.parseOffsetInput(input)
    val isValid = parsed != null && parsed in 0..maxOffset

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Lompat ke Offset (Hex)", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Rentang valid: 0x0000 – 0x${HexEngine.offsetToHex(maxOffset)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.uppercase().filter { ch -> ch.isLetterOrDigit() } },
                    label = { Text("Alamat Hex") },
                    prefix = { Text("0x", style = HexCodeStyle) },
                    singleLine = true,
                    textStyle = HexCodeStyle,
                    isError = input.isNotEmpty() && !isValid,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goto_offset_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("0000", "0020", "0040", "0060").forEach { quick ->
                        val qInt = quick.toInt(16)
                        if (qInt <= maxOffset) {
                            OutlinedButton(
                                onClick = { input = quick },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(quick, style = HexCodeStyle)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onJump(input) },
                enabled = isValid,
                modifier = Modifier.testTag("confirm_goto_button"),
            ) {
                Text("Lompat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
}

@Composable
fun EditByteDialog(
    offset: Int,
    currentByte: Byte,
    onDismiss: () -> Unit,
    onSave: (String, Boolean) -> Unit,
) {
    var input by remember { mutableStateOf(HexEngine.byteToHex(currentByte)) }
    val validSingle = HexEngine.parseSingleHexByte(input) != null
    val validMulti = HexEngine.parseHexString(input) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Edit Offset 0x${HexEngine.offsetToHex(offset)}",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Masukkan 1 byte (contoh: 4A) atau beberapa byte berurutan (contoh: 04 7A 4B 00).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.uppercase() },
                    label = { Text("Nilai Hex") },
                    singleLine = true,
                    textStyle = HexCodeStyle,
                    isError = input.isNotBlank() && !validSingle && !validMulti,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_byte_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(input, true) },
                enabled = validSingle || validMulti,
                modifier = Modifier.testTag("confirm_edit_byte_button"),
            ) {
                Text("Tulis & Lanjut")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
fun ProfilePickerDialog(
    selectedProfile: HondaEcmProfile,
    onDismiss: () -> Unit,
    onSelect: (HondaEcmProfile) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Pilih Model ECM / SCU Honda", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(HondaEcmCatalog.profiles, key = { it.id }) { profile ->
                    val active = profile.id == selectedProfile.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(profile) }
                            .testTag("profile_item_${profile.id}"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = profile.code,
                                    style = HexCodeStyle,
                                    color = if (active) MaterialTheme.colorScheme.primary else TechCyan,
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                            Text(
                                text = "${profile.eepromChip} • Offset 0x${HexEngine.offsetToHex(profile.primaryOffset)} • ${profile.preferredMode.shortLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
}
