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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ReadLogEntity
import com.example.domain.EcmCategory
import com.example.domain.HexEngine
import com.example.domain.HondaEcmCatalog
import com.example.domain.HondaEcmProfile
import com.example.ui.theme.HexCodeStyle
import com.example.ui.theme.HexOffsetStyle
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberContainer
import com.example.ui.theme.TechCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DatabaseScreen(
    selectedProfile: HondaEcmProfile,
    savedLogs: List<ReadLogEntity>,
    onSelectProfile: (HondaEcmProfile) -> Unit,
    onCopyText: (String, String) -> Unit,
    onReopenLog: (ReadLogEntity) -> Unit,
    onDeleteLog: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = Daftar ECM, 1 = Riwayat Log
    var selectedCategory by remember { mutableStateOf(EcmCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredProfiles = remember(selectedCategory, searchQuery) {
        HondaEcmCatalog.profiles.filter { profile ->
            val catOk = selectedCategory == EcmCategory.ALL || profile.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val textOk = q.isEmpty() ||
                profile.name.lowercase().contains(q) ||
                profile.code.lowercase().contains(q) ||
                profile.eepromChip.lowercase().contains(q)
            catOk && textOk
        }
    }

    val filteredLogs = remember(savedLogs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        savedLogs.filter { log ->
            q.isEmpty() ||
                log.modelName.lowercase().contains(q) ||
                log.smartKeyId.contains(q) ||
                log.hexBytes.lowercase().contains(q) ||
                log.fileName.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Default.Memory, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("db_tab_ecm"),
                ) {
                    Text("Daftar ECM (${HondaEcmCatalog.profiles.size})")
                }
                SegmentedButton(
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("db_tab_logs"),
                ) {
                    Text("Riwayat (${savedLogs.size})")
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(if (activeSubTab == 0) "Cari model (Vario, PCX, K59, 93C66)..." else "Cari riwayat ID atau hex...")
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("db_search_input"),
            )
        }

        if (activeSubTab == 0) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EcmCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                        )
                    }
                }
            }

            items(filteredProfiles, key = { it.id }) { profile ->
                val isActive = profile.id == selectedProfile.id
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectProfile(profile) }
                        .testTag("ecm_catalog_card_${profile.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = profile.code,
                                        style = HexOffsetStyle,
                                        color = TechCyan,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            if (isActive) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Aktif",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "IC: ${profile.eepromChip}",
                                style = HexOffsetStyle,
                                color = SignalAmber,
                            )
                            Text(
                                text = "Offset: 0x${HexEngine.offsetToHex(profile.primaryOffset)}",
                                style = HexOffsetStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = profile.preferredMode.shortLabel,
                                style = HexOffsetStyle,
                                color = TechCyan,
                            )
                        }

                        Text(
                            text = profile.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            if (filteredLogs.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "Belum ada riwayat tersimpan",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Simpan hasil baca ID Smart Key dari layar Baca ID atau Konverter. Semua log tersimpan lokal di perangkat demi keamanan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredLogs, key = { it.id }) { log ->
                    SavedLogCard(
                        log = log,
                        onCopy = { onCopyText(log.smartKeyId, "ID ${HexEngine.groupNineDigitId(log.smartKeyId)}") },
                        onReopen = { onReopenLog(log) },
                        onDelete = { onDeleteLog(log.id) },
                    )
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SavedLogCard(
    log: ReadLogEntity,
    onCopy: () -> Unit,
    onReopen: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateText = remember(log.timestamp) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(log.timestamp))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                        text = "${log.modelName} (${log.modelCode})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${log.fileName} • $dateText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (log.isSample) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SignalAmberContainer,
                    ) {
                        Text(
                            text = "CONTOH",
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = HexEngine.groupNineDigitId(log.smartKeyId),
                        style = HexCodeStyle.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = MaterialTheme.typography.titleLarge.fontSize,
                        ),
                    )
                    Text(
                        text = "HEX: ${log.hexBytes}  •  ${log.offsetHex}  •  ${log.conversionMode}",
                        style = HexOffsetStyle,
                        color = TechCyan,
                    )
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.cd_copy_id))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_delete_log),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            OutlinedButton(
                onClick = onReopen,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Buka Ulang di Konverter")
            }
        }
    }
}
