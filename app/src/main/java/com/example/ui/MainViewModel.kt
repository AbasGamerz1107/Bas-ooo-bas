package com.example.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HondaEepDatabase
import com.example.data.ReadLogEntity
import com.example.data.ReadLogRepository
import com.example.domain.ConversionMode
import com.example.domain.HexEngine
import com.example.domain.HondaEcmProfile
import com.example.domain.HondaKlineProtocol
import com.example.domain.KlineChecksumType
import com.example.domain.KlineLogDirection
import com.example.domain.KlineLogEntry
import com.example.domain.KlineProtocolMode
import com.example.domain.SmartKeyCandidate
import com.example.domain.UsbOtgMonitor
import com.example.domain.UsbSerialDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ReadLogRepository(
        HondaEepDatabase.getInstance(application).readLogDao()
    )

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val savedLogs: StateFlow<List<ReadLogEntity>> = repository.allLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    private val undoStack = ArrayDeque<ByteEditOp>()
    private val redoStack = ArrayDeque<ByteEditOp>()

    private var serialDriver: UsbSerialDriver? = null
    private var klineJob: Job? = null
    private val klineLogSeq = AtomicLong(1L)

    companion object {
        const val ACTION_USB_PERMISSION = "com.aistudio.hondaeeprom.USB_PERMISSION"
    }

    init {
        refreshConverterOutputs()
        refreshUsbStatus()
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun refreshUsbStatus() {
        val status = UsbOtgMonitor.checkConnectedDevices(getApplication())
        _uiState.update { it.copy(usbStatus = status) }
    }

    fun selectProfile(profile: HondaEcmProfile, jumpToReader: Boolean = false) {
        _uiState.update { current ->
            val updatedCandidates = if (current.buffer.isLoaded) {
                HexEngine.scanSmartKeyCandidates(current.buffer.bytes, profile)
            } else {
                emptyList()
            }
            current.copy(
                selectedProfile = profile,
                preferredConverterMode = profile.preferredMode,
                candidates = updatedCandidates,
                activeTab = if (jumpToReader) AppTab.READER else current.activeTab,
            )
        }
    }

    fun loadPracticeDump() {
        val profile = _uiState.value.selectedProfile
        val sampleBytes = HexEngine.generatePracticeDump(profile)
        applyNewBuffer(
            bytes = sampleBytes,
            fileName = "contoh_${profile.code.lowercase().replace(" ", "_").replace("/", "_")}.bin",
            formatLabel = "Binary BIN (Contoh)",
            isSample = true,
            initialOffset = profile.primaryOffset.coerceIn(0, (sampleBytes.size - 1).coerceAtLeast(0)),
        )
        emitMessage("Struktur contoh ${profile.name} dimuat")
    }

    fun createBlankBuffer(sizeBytes: Int, fillByte: Byte, label: String) {
        val blank = HexEngine.generateBlankBuffer(sizeBytes, fillByte)
        applyNewBuffer(
            bytes = blank,
            fileName = "buffer_${label.lowercase()}.bin",
            formatLabel = "Binary BIN ($label)",
            isSample = false,
            initialOffset = 0,
        )
        _uiState.update { it.copy(activeTab = AppTab.HEX_EDITOR) }
        emitMessage("Buffer kosong $label ($sizeBytes byte) siap digunakan")
    }

    fun openFileFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFile = true) }
            val result = withContext(Dispatchers.IO) {
                try {
                    val context: Context = getApplication()
                    val name = queryFileName(context, uri) ?: "eeprom_dump.bin"
                    val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes()
                    } ?: return@withContext Result.failure(IllegalStateException("Stream kosong"))
                    if (raw.isEmpty()) {
                        return@withContext Result.failure(IllegalStateException("File kosong (0 byte)"))
                    }
                    // Safety cap at 256 KB for mobile EEPROM hex viewing
                    val cappedRaw = if (raw.size > 256 * 1024) raw.copyOf(256 * 1024) else raw
                    val (decoded, format) = HexEngine.decodeDumpContent(cappedRaw, name)
                    Result.success(Triple(decoded, name, format))
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            _uiState.update { it.copy(isLoadingFile = false) }
            result.onSuccess { (bytes, fileName, format) ->
                applyNewBuffer(
                    bytes = bytes,
                    fileName = fileName,
                    formatLabel = format,
                    isSample = false,
                    initialOffset = _uiState.value.selectedProfile.primaryOffset
                        .coerceIn(0, (bytes.size - 1).coerceAtLeast(0)),
                )
                emitMessage("Berhasil membuka $fileName (${bytes.size} byte • $format)")
            }.onFailure { err ->
                emitMessage("Gagal membuka file: ${err.localizedMessage ?: "Format tidak didukung"}")
            }
        }
    }

    fun saveFileToUri(uri: Uri, asIntelHex: Boolean) {
        val state = _uiState.value
        if (!state.buffer.isLoaded) {
            emitMessage("Tidak ada buffer EEPROM untuk disimpan")
            return
        }
        val snapshot = state.buffer.bytes.copyOf()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val context: Context = getApplication()
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        if (asIntelHex) {
                            output.write(HexEngine.encodeIntelHex(snapshot).encodeToByteArray())
                        } else {
                            output.write(snapshot)
                        }
                    } ?: return@withContext Result.failure(IllegalStateException("Output tidak tersedia"))
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            result.onSuccess {
                _uiState.update {
                    it.copy(buffer = it.buffer.copy(isDirty = false))
                }
                emitMessage(if (asIntelHex) "Ekspor Intel HEX berhasil" else "File BIN berhasil disimpan")
            }.onFailure { err ->
                emitMessage("Gagal menyimpan file: ${err.localizedMessage ?: "Error I/O"}")
            }
        }
    }

    private fun applyNewBuffer(
        bytes: ByteArray,
        fileName: String,
        formatLabel: String,
        isSample: Boolean,
        initialOffset: Int,
    ) {
        undoStack.clear()
        redoStack.clear()
        val profile = _uiState.value.selectedProfile
        val candidates = HexEngine.scanSmartKeyCandidates(bytes, profile)
        val checksum = HexEngine.calculateChecksums(bytes)
        _uiState.update {
            it.copy(
                buffer = EepromBufferState(
                    fileName = fileName,
                    formatLabel = formatLabel,
                    bytes = bytes,
                    version = it.buffer.version + 1,
                    isSample = isSample,
                    isDirty = false,
                    modifiedOffsets = emptySet(),
                    selectedOffset = initialOffset,
                    selectedLength = 4,
                ),
                canUndo = false,
                canRedo = false,
                candidates = candidates,
                checksum = checksum,
                searchMatches = emptyList(),
                activeSearchMatchIndex = -1,
                pendingScrollOffset = initialOffset,
            )
        }
    }

    fun selectOffset(offset: Int, requestScroll: Boolean = false) {
        _uiState.update { state ->
            if (!state.buffer.isLoaded) return@update state
            val safe = offset.coerceIn(0, state.buffer.bytes.lastIndex)
            state.copy(
                buffer = state.buffer.copy(selectedOffset = safe),
                pendingScrollOffset = if (requestScroll) safe else state.pendingScrollOffset,
            )
        }
    }

    fun consumePendingScroll() {
        _uiState.update { it.copy(pendingScrollOffset = null) }
    }

    fun setSelectedLength(length: Int) {
        _uiState.update { it.copy(buffer = it.buffer.copy(selectedLength = length.coerceIn(1, 8))) }
    }

    fun toggleAsciiColumn() {
        _uiState.update { it.copy(showAscii = !it.showAscii) }
    }

    fun writeByteAt(offset: Int, newValue: Byte, advanceCursor: Boolean = false) {
        val state = _uiState.value
        val bytes = state.buffer.bytes
        if (offset !in bytes.indices) return
        val oldValue = bytes[offset]
        if (oldValue == newValue) {
            if (advanceCursor && offset + 1 < bytes.size) {
                selectOffset(offset + 1)
            }
            return
        }
        bytes[offset] = newValue
        undoStack.addLast(ByteEditOp(offset, oldValue, newValue))
        if (undoStack.size > 200) undoStack.removeFirst()
        redoStack.clear()

        val nextOffset = if (advanceCursor && offset + 1 < bytes.size) offset + 1 else offset
        refreshAfterBufferMutation(nextOffset, offset)
    }

    fun flipBitAtSelected(bitIndex: Int) {
        val state = _uiState.value
        if (!state.buffer.isLoaded) return
        val offset = state.buffer.selectedOffset
        val current = state.buffer.bytes[offset].toInt() and 0xFF
        val toggled = (current xor (1 shl bitIndex)).toByte()
        writeByteAt(offset, toggled, advanceCursor = false)
    }

    fun applyHexBytesAtOffset(hexText: String, targetOffset: Int? = null): Boolean {
        val state = _uiState.value
        if (!state.buffer.isLoaded) {
            emitMessage("Buka file atau buat buffer EEPROM terlebih dahulu")
            return false
        }
        val parsed = HexEngine.parseHexString(hexText)
        if (parsed == null || parsed.isEmpty()) {
            emitMessage("Format Hex tidak valid")
            return false
        }
        val start = (targetOffset ?: state.buffer.selectedOffset).coerceIn(0, state.buffer.bytes.lastIndex)
        val end = (start + parsed.size).coerceAtMost(state.buffer.bytes.size)
        val newModified = state.buffer.modifiedOffsets.toMutableSet()
        var changedCount = 0
        for (i in start until end) {
            val newVal = parsed[i - start]
            val oldVal = state.buffer.bytes[i]
            if (oldVal != newVal) {
                state.buffer.bytes[i] = newVal
                undoStack.addLast(ByteEditOp(i, oldVal, newVal))
                newModified.add(i)
                changedCount++
            }
        }
        redoStack.clear()
        if (changedCount > 0) {
            val candidates = HexEngine.scanSmartKeyCandidates(state.buffer.bytes, state.selectedProfile)
            val checksum = HexEngine.calculateChecksums(state.buffer.bytes)
            _uiState.update {
                it.copy(
                    buffer = it.buffer.copy(
                        version = it.buffer.version + 1,
                        isDirty = true,
                        modifiedOffsets = newModified,
                        selectedOffset = start,
                    ),
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = false,
                    candidates = candidates,
                    checksum = checksum,
                    pendingScrollOffset = start,
                )
            }
            emitMessage("$changedCount byte ditulis ke offset 0x${HexEngine.offsetToHex(start)}")
        }
        return true
    }

    fun undo() {
        val op = undoStack.removeLastOrNull() ?: return
        val state = _uiState.value
        if (op.offset !in state.buffer.bytes.indices) return
        state.buffer.bytes[op.offset] = op.oldValue
        redoStack.addLast(op)
        refreshAfterBufferMutation(op.offset, null)
    }

    fun redo() {
        val op = redoStack.removeLastOrNull() ?: return
        val state = _uiState.value
        if (op.offset !in state.buffer.bytes.indices) return
        state.buffer.bytes[op.offset] = op.newValue
        undoStack.addLast(op)
        refreshAfterBufferMutation(op.offset, op.offset)
    }

    private fun refreshAfterBufferMutation(cursorOffset: Int, modifiedOffset: Int?) {
        _uiState.update { state ->
            val newMod = state.buffer.modifiedOffsets.toMutableSet().apply {
                if (modifiedOffset != null) add(modifiedOffset)
            }
            state.copy(
                buffer = state.buffer.copy(
                    version = state.buffer.version + 1,
                    isDirty = true,
                    modifiedOffsets = newMod,
                    selectedOffset = cursorOffset.coerceIn(0, (state.buffer.bytes.size - 1).coerceAtLeast(0)),
                ),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                candidates = HexEngine.scanSmartKeyCandidates(state.buffer.bytes, state.selectedProfile),
                checksum = HexEngine.calculateChecksums(state.buffer.bytes),
            )
        }
    }

    fun searchInBuffer(query: String) {
        val state = _uiState.value
        if (!state.buffer.isLoaded) return
        val matches = HexEngine.searchHexOrAscii(state.buffer.bytes, query)
        val firstMatch = matches.firstOrNull()
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchMatches = matches,
                activeSearchMatchIndex = if (firstMatch != null) 0 else -1,
                buffer = if (firstMatch != null) it.buffer.copy(selectedOffset = firstMatch) else it.buffer,
                pendingScrollOffset = firstMatch,
            )
        }
        if (query.isNotBlank() && matches.isEmpty()) {
            emitMessage("Tidak ditemukan: $query")
        }
    }

    fun nextSearchMatch() {
        val state = _uiState.value
        if (state.searchMatches.isEmpty()) return
        val nextIdx = (state.activeSearchMatchIndex + 1) % state.searchMatches.size
        val offset = state.searchMatches[nextIdx]
        _uiState.update {
            it.copy(
                activeSearchMatchIndex = nextIdx,
                buffer = it.buffer.copy(selectedOffset = offset),
                pendingScrollOffset = offset,
            )
        }
    }

    fun jumpToOffsetHex(hexInput: String) {
        val state = _uiState.value
        if (!state.buffer.isLoaded) return
        val parsed = HexEngine.parseOffsetInput(hexInput)
        if (parsed == null || parsed !in state.buffer.bytes.indices) {
            emitMessage("Offset harus antara 0000 - ${HexEngine.offsetToHex(state.buffer.bytes.lastIndex)}")
            return
        }
        selectOffset(parsed, requestScroll = true)
    }

    fun jumpToOffsetInEditor(offset: Int) {
        _uiState.update { state ->
            val safe = if (state.buffer.isLoaded) offset.coerceIn(0, state.buffer.bytes.lastIndex) else 0
            state.copy(
                activeTab = AppTab.HEX_EDITOR,
                buffer = state.buffer.copy(selectedOffset = safe),
                pendingScrollOffset = safe,
            )
        }
    }

    // ---- Converter ----
    fun setConverterDirection(direction: ConverterDirection) {
        _uiState.update { it.copy(converterDirection = direction) }
        refreshConverterOutputs()
    }

    fun updateConverterHexInput(input: String) {
        _uiState.update { it.copy(converterHexInput = input.uppercase()) }
        refreshConverterOutputs()
    }

    fun updateConverterIdInput(input: String) {
        val digitsOnly = input.filter { it.isDigit() }.take(9)
        _uiState.update { it.copy(converterIdInput = digitsOnly) }
        refreshConverterOutputs()
    }

    fun loadCursorBytesIntoConverter() {
        val state = _uiState.value
        if (!state.buffer.isLoaded) {
            emitMessage("Belum ada file EEPROM dimuat")
            return
        }
        val start = state.buffer.selectedOffset
        val len = state.buffer.selectedLength.coerceAtLeast(4)
        val end = (start + len).coerceAtMost(state.buffer.bytes.size)
        val hex = HexEngine.bytesToHex(state.buffer.bytes.copyOfRange(start, end))
        _uiState.update {
            it.copy(
                activeTab = AppTab.CONVERTER,
                converterDirection = ConverterDirection.HEX_TO_ID,
                converterHexInput = hex,
            )
        }
        refreshConverterOutputs()
    }

    fun openCandidateInConverter(candidate: SmartKeyCandidate) {
        _uiState.update {
            it.copy(
                activeTab = AppTab.CONVERTER,
                converterDirection = ConverterDirection.HEX_TO_ID,
                converterHexInput = candidate.formattedHex,
                preferredConverterMode = candidate.mode,
            )
        }
        refreshConverterOutputs()
    }

    private fun refreshConverterOutputs() {
        val state = _uiState.value
        val results = when (state.converterDirection) {
            ConverterDirection.HEX_TO_ID -> {
                val parsed = HexEngine.parseHexString(state.converterHexInput)
                if (parsed != null && parsed.isNotEmpty()) {
                    HexEngine.convertAllModes(parsed)
                } else {
                    emptyList()
                }
            }
            ConverterDirection.ID_TO_HEX -> {
                HexEngine.idToAllHexRepresentations(state.converterIdInput) ?: emptyList()
            }
        }
        _uiState.update { it.copy(converterResults = results) }
    }

    // ---- Room Local Logs ----
    fun saveCandidateToLog(candidate: SmartKeyCandidate) {
        val state = _uiState.value
        viewModelScope.launch {
            repository.saveLog(
                ReadLogEntity(
                    modelName = state.selectedProfile.name,
                    modelCode = state.selectedProfile.code,
                    fileName = state.buffer.fileName.ifBlank { "manual.bin" },
                    smartKeyId = candidate.formattedId,
                    hexBytes = candidate.formattedHex,
                    offsetHex = "0x${HexEngine.offsetToHex(candidate.offset)}",
                    conversionMode = candidate.mode.shortLabel,
                    notes = candidate.note,
                    isSample = state.buffer.isSample,
                )
            )
            emitMessage("ID ${candidate.groupedId} disimpan ke riwayat lokal")
        }
    }

    fun saveConverterResultToLog(mode: ConversionMode, hexBytes: String, idDigits: String) {
        val state = _uiState.value
        viewModelScope.launch {
            repository.saveLog(
                ReadLogEntity(
                    modelName = state.selectedProfile.name,
                    modelCode = state.selectedProfile.code,
                    fileName = state.buffer.fileName.ifBlank { "Konverter Manual" },
                    smartKeyId = idDigits,
                    hexBytes = hexBytes,
                    offsetHex = if (state.buffer.isLoaded) "0x${HexEngine.offsetToHex(state.buffer.selectedOffset)}" else "-",
                    conversionMode = mode.shortLabel,
                    notes = "Dari panel Konverter",
                    isSample = state.buffer.isSample,
                )
            )
            emitMessage("ID $idDigits disimpan ke riwayat lokal")
        }
    }

    fun reopenLogInConverter(log: ReadLogEntity) {
        _uiState.update {
            it.copy(
                activeTab = AppTab.CONVERTER,
                converterDirection = ConverterDirection.HEX_TO_ID,
                converterHexInput = log.hexBytes,
            )
        }
        refreshConverterOutputs()
    }

    fun deleteLog(id: Int) {
        viewModelScope.launch {
            repository.deleteById(id)
            emitMessage("Riwayat dihapus")
        }
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _toastMessage.emit(msg) }
    }

    // ---- FTDI / USB-Serial & Honda K-Line ----
    fun appendKlineLog(direction: KlineLogDirection, message: String) {
        val entry = KlineLogEntry(
            id = klineLogSeq.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            direction = direction,
            message = message,
        )
        _uiState.update { state ->
            val updated = (state.kline.logs + entry).takeLast(250)
            state.copy(kline = state.kline.copy(logs = updated))
        }
    }

    fun clearKlineLogs() {
        _uiState.update { it.copy(kline = it.kline.copy(logs = emptyList())) }
    }

    fun setKlineBaudRate(baud: Int) {
        _uiState.update { it.copy(kline = it.kline.copy(baudRate = baud)) }
        val driver = serialDriver
        if (driver != null) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    driver.configurePort(baud)
                    appendKlineLog(KlineLogDirection.SYS, "Baud rate diubah ke $baud bps (8N1)")
                } catch (e: Exception) {
                    appendKlineLog(KlineLogDirection.ERR, "Gagal ubah baud: ${e.localizedMessage}")
                }
            }
        }
    }

    fun setKlineProtocolMode(mode: KlineProtocolMode) {
        _uiState.update { it.copy(kline = it.kline.copy(protocolMode = mode)) }
    }

    fun setKlineTableId(hex: String) {
        _uiState.update {
            it.copy(kline = it.kline.copy(tableIdHex = hex.uppercase().filter { c -> c.isLetterOrDigit() }.take(2)))
        }
    }

    fun setKlineStartOffset(hex: String) {
        _uiState.update {
            it.copy(kline = it.kline.copy(startOffsetHex = hex.uppercase().filter { c -> c.isLetterOrDigit() }.take(4)))
        }
    }

    fun setKlineReadLength(length: Int) {
        _uiState.update { it.copy(kline = it.kline.copy(readLengthBytes = length.coerceIn(16, 4096))) }
    }

    fun setKlineChunkSize(chunk: Int) {
        _uiState.update { it.copy(kline = it.kline.copy(chunkSizeBytes = chunk.coerceIn(4, 32))) }
    }

    fun toggleKlineStripEcho() {
        _uiState.update { it.copy(kline = it.kline.copy(stripEcho = !it.kline.stripEcho)) }
    }

    fun updateKlineRawTx(input: String) {
        _uiState.update { it.copy(kline = it.kline.copy(rawTxInput = input.uppercase())) }
    }

    fun setKlineChecksumType(type: KlineChecksumType) {
        _uiState.update { it.copy(kline = it.kline.copy(rawChecksumType = type)) }
    }

    fun requestConnectUsb() {
        val context: Context = getApplication()
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        if (usbManager == null) {
            appendKlineLog(KlineLogDirection.ERR, "USB Host API tidak didukung di perangkat ini.")
            return
        }
        val device = usbManager.deviceList?.values?.firstOrNull()
        if (device == null) {
            refreshUsbStatus()
            appendKlineLog(KlineLogDirection.ERR, "Colokkan adaptor FTDI/K-Line via kabel OTG terlebih dahulu.")
            emitMessage("Tidak ada perangkat USB OTG terdeteksi")
            return
        }
        if (usbManager.hasPermission(device)) {
            openUsbSerialDevice(device)
        } else {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val permIntent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
            val pi = PendingIntent.getBroadcast(context, 0, permIntent, flags)
            appendKlineLog(KlineLogDirection.SYS, "Meminta izin akses USB OTG untuk ${device.productName ?: "FTDI/Serial"}...")
            usbManager.requestPermission(device, pi)
        }
    }

    fun onUsbPermissionResult(device: UsbDevice?, granted: Boolean) {
        if (granted && device != null) {
            openUsbSerialDevice(device)
        } else {
            appendKlineLog(KlineLogDirection.ERR, "Izin USB OTG ditolak oleh pengguna.")
            emitMessage("Izin USB OTG ditolak")
        }
    }

    fun onUsbDetached() {
        disconnectUsbSerial(logMessage = "Perangkat USB OTG dicabut.")
        refreshUsbStatus()
    }

    private fun openUsbSerialDevice(device: UsbDevice) {
        disconnectUsbSerial(logMessage = null)
        viewModelScope.launch(Dispatchers.IO) {
            val baud = _uiState.value.kline.baudRate
            val res = UsbSerialDriver.open(getApplication(), device)
            res.onSuccess { driver ->
                try {
                    driver.configurePort(baud)
                    serialDriver = driver
                    refreshUsbStatus()
                    _uiState.update {
                        it.copy(
                            kline = it.kline.copy(
                                isConnected = true,
                                chipFamilyLabel = driver.chipFamily.label,
                            )
                        )
                    }
                    appendKlineLog(
                        KlineLogDirection.OK,
                        "Terhubung ke ${driver.chipFamily.label} @ $baud bps (8N1)",
                    )
                    emitMessage("${driver.chipFamily.label} terhubung ($baud bps)")
                } catch (e: Exception) {
                    driver.close()
                    appendKlineLog(KlineLogDirection.ERR, "Gagal konfigurasi port: ${e.localizedMessage}")
                }
            }.onFailure { err ->
                appendKlineLog(KlineLogDirection.ERR, err.localizedMessage ?: "Gagal membuka USB")
                emitMessage(err.localizedMessage ?: "Gagal membuka USB")
            }
        }
    }

    fun disconnectUsbSerial(logMessage: String? = "Koneksi USB-Serial diputuskan.") {
        klineJob?.cancel()
        klineJob = null
        try {
            serialDriver?.close()
        } catch (_: Exception) {
        }
        serialDriver = null
        _uiState.update {
            it.copy(
                kline = it.kline.copy(
                    isConnected = false,
                    isBusy = false,
                    chipFamilyLabel = "",
                )
            )
        }
        if (logMessage != null) {
            appendKlineLog(KlineLogDirection.SYS, logMessage)
        }
    }

    fun runKlineFastInit() {
        val driver = serialDriver
        if (driver == null) {
            emitMessage("Hubungkan adaptor FTDI/K-Line terlebih dahulu")
            return
        }
        if (_uiState.value.kline.isBusy) return
        klineJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(kline = it.kline.copy(isBusy = true)) }
            HondaKlineProtocol.performFastInit(
                driver = driver,
                stripEchoEnabled = _uiState.value.kline.stripEcho,
                onLog = { dir, msg -> appendKlineLog(dir, msg) },
            )
            _uiState.update { it.copy(kline = it.kline.copy(isBusy = false)) }
        }
    }

    fun runKlineFiveBaudInit() {
        val driver = serialDriver
        if (driver == null) {
            emitMessage("Hubungkan adaptor FTDI/K-Line terlebih dahulu")
            return
        }
        if (_uiState.value.kline.isBusy) return
        klineJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(kline = it.kline.copy(isBusy = true)) }
            HondaKlineProtocol.performFiveBaudInit(
                driver = driver,
                stripEchoEnabled = _uiState.value.kline.stripEcho,
                onLog = { dir, msg -> appendKlineLog(dir, msg) },
            )
            _uiState.update { it.copy(kline = it.kline.copy(isBusy = false)) }
        }
    }

    fun startKlineEepromRead() {
        val driver = serialDriver
        if (driver == null) {
            emitMessage("Hubungkan adaptor FTDI/K-Line terlebih dahulu")
            appendKlineLog(KlineLogDirection.ERR, "Belum terhubung ke adaptor FTDI / K-Line.")
            return
        }
        if (_uiState.value.kline.isBusy) return
        val klineCfg = _uiState.value.kline
        val tableId = klineCfg.tableIdHex.toIntOrNull(16) ?: 0x00
        val startOffset = HexEngine.parseOffsetInput(klineCfg.startOffsetHex) ?: 0x0000
        val totalLength = klineCfg.readLengthBytes
        val chunkSize = klineCfg.chunkSizeBytes

        klineJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    kline = it.kline.copy(
                        isBusy = true,
                        readProgress = 0f,
                        capturedBytes = ByteArray(0),
                    )
                )
            }
            appendKlineLog(
                KlineLogDirection.SYS,
                "Mulai baca ${totalLength}B dari 0x${HexEngine.offsetToHex(startOffset)} (${klineCfg.protocolMode.label}, chunk ${chunkSize}B)...",
            )

            // Perform Fast-Init automatically before Honda 72 table read
            if (klineCfg.protocolMode == KlineProtocolMode.HONDA_72_TABLE) {
                HondaKlineProtocol.performFastInit(
                    driver = driver,
                    stripEchoEnabled = klineCfg.stripEcho,
                    onLog = { dir, msg -> appendKlineLog(dir, msg) },
                )
            }

            val assembled = ByteArray(totalLength) { 0xFF.toByte() }
            var cursor = 0
            var successBytes = 0

            while (cursor < totalLength && isActive) {
                val reqLen = minOf(chunkSize, totalLength - cursor)
                val absAddr = startOffset + cursor
                val frame = when (klineCfg.protocolMode) {
                    KlineProtocolMode.HONDA_72_TABLE -> {
                        HondaKlineProtocol.buildHondaTableReadFrame(tableId, absAddr and 0xFF, reqLen)
                    }
                    KlineProtocolMode.KWP2000_READ_MEM -> {
                        HondaKlineProtocol.buildKwpReadMemoryFrame(absAddr, reqLen)
                    }
                }

                driver.purgeBuffers()
                driver.write(frame)
                appendKlineLog(KlineLogDirection.TX, HexEngine.bytesToHex(frame))

                val rawRx = driver.readAvailable(450)
                val cleanRx = if (klineCfg.stripEcho) HondaKlineProtocol.stripEcho(frame, rawRx) else rawRx
                if (cleanRx.isEmpty()) {
                    appendKlineLog(KlineLogDirection.ERR, "Timeout di offset 0x${HexEngine.offsetToHex(absAddr)}")
                } else {
                    val payload = HondaKlineProtocol.extractPayload(cleanRx, klineCfg.protocolMode)
                    if (payload != null && payload.isNotEmpty()) {
                        val copyLen = minOf(payload.size, totalLength - cursor)
                        payload.copyInto(assembled, cursor, 0, copyLen)
                        successBytes += copyLen
                        appendKlineLog(
                            KlineLogDirection.OK,
                            "0x${HexEngine.offsetToHex(absAddr)}: ${HexEngine.bytesToHex(payload.copyOf(copyLen))}",
                        )
                    } else {
                        appendKlineLog(
                            KlineLogDirection.RX,
                            "RAW 0x${HexEngine.offsetToHex(absAddr)}: ${HexEngine.bytesToHex(cleanRx)}",
                        )
                    }
                }

                cursor += reqLen
                val progress = cursor.toFloat() / totalLength.toFloat()
                _uiState.update { it.copy(kline = it.kline.copy(readProgress = progress)) }
            }

            _uiState.update {
                it.copy(
                    kline = it.kline.copy(
                        isBusy = false,
                        capturedBytes = if (successBytes > 0) assembled else ByteArray(0),
                        capturedVersion = it.kline.capturedVersion + 1,
                    )
                )
            }
            if (successBytes > 0) {
                appendKlineLog(
                    KlineLogDirection.OK,
                    "Selesai: $successBytes / $totalLength byte terbaca. Siap dimuat ke Hex Editor.",
                )
                emitMessage("Berhasil membaca $successBytes byte via K-Line")
            } else {
                appendKlineLog(
                    KlineLogDirection.ERR,
                    "Tidak ada payload valid yang terbaca. Coba ubah mode protokol, Table ID, atau cek kabel K-Line/ECM.",
                )
            }
        }
    }

    fun stopKlineOperation() {
        klineJob?.cancel()
        klineJob = null
        _uiState.update { it.copy(kline = it.kline.copy(isBusy = false)) }
        appendKlineLog(KlineLogDirection.SYS, "Operasi K-Line dihentikan.")
    }

    fun sendRawKlineFrame() {
        val driver = serialDriver
        if (driver == null) {
            emitMessage("Hubungkan adaptor FTDI/K-Line terlebih dahulu")
            return
        }
        if (_uiState.value.kline.isBusy) return
        val klineCfg = _uiState.value.kline
        val parsed = HexEngine.parseHexString(klineCfg.rawTxInput)
        if (parsed == null || parsed.isEmpty()) {
            emitMessage("Format frame Hex tidak valid")
            return
        }
        val frame = HondaKlineProtocol.appendChecksum(parsed, klineCfg.rawChecksumType)
        klineJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(kline = it.kline.copy(isBusy = true)) }
            try {
                driver.purgeBuffers()
                driver.write(frame)
                appendKlineLog(KlineLogDirection.TX, HexEngine.bytesToHex(frame))
                val rawRx = driver.readAvailable(500)
                val cleanRx = if (klineCfg.stripEcho) HondaKlineProtocol.stripEcho(frame, rawRx) else rawRx
                if (cleanRx.isNotEmpty()) {
                    appendKlineLog(KlineLogDirection.RX, HexEngine.bytesToHex(cleanRx))
                } else {
                    appendKlineLog(KlineLogDirection.ERR, "Tidak ada balasan (timeout 500ms)")
                }
            } catch (e: Exception) {
                appendKlineLog(KlineLogDirection.ERR, "Error TX/RX: ${e.localizedMessage}")
            } finally {
                _uiState.update { it.copy(kline = it.kline.copy(isBusy = false)) }
            }
        }
    }

    fun loadCapturedKlineDumpIntoEditor() {
        val captured = _uiState.value.kline.capturedBytes
        if (captured.isEmpty()) {
            emitMessage("Belum ada data K-Line valid untuk dimuat")
            return
        }
        val code = _uiState.value.selectedProfile.code.lowercase().replace(" ", "_").replace("/", "_")
        applyNewBuffer(
            bytes = captured.copyOf(),
            fileName = "kline_${code}_${captured.size}b.bin",
            formatLabel = "K-Line FTDI Read",
            isSample = false,
            initialOffset = _uiState.value.selectedProfile.primaryOffset
                .coerceIn(0, (captured.size - 1).coerceAtLeast(0)),
        )
        _uiState.update { it.copy(activeTab = AppTab.READER) }
        emitMessage("Data K-Line dimuat ke Reader & Hex Editor")
    }

    override fun onCleared() {
        disconnectUsbSerial(logMessage = null)
        super.onCleared()
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}
