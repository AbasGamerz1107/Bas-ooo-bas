package com.example.ui

import com.example.domain.ChecksumSummary
import com.example.domain.ConversionMode
import com.example.domain.ConversionResult
import com.example.domain.HondaEcmCatalog
import com.example.domain.HondaEcmProfile
import com.example.domain.KlineChecksumType
import com.example.domain.KlineLogEntry
import com.example.domain.KlineProtocolMode
import com.example.domain.SmartKeyCandidate
import com.example.domain.UsbProgrammerStatus

enum class AppTab(val label: String) {
    READER("Baca ID"),
    KLINE("K-Line"),
    HEX_EDITOR("Hex"),
    CONVERTER("Konversi"),
    DATABASE("ECM & Log"),
}

enum class ConverterDirection(val label: String) {
    HEX_TO_ID("HEX → ID"),
    ID_TO_HEX("ID → HEX"),
}

data class ByteEditOp(
    val offset: Int,
    val oldValue: Byte,
    val newValue: Byte,
)

data class EepromBufferState(
    val fileName: String = "",
    val formatLabel: String = "",
    val bytes: ByteArray = ByteArray(0),
    val version: Int = 0, // Increments on every mutation so Compose updates smoothly
    val isSample: Boolean = false,
    val isDirty: Boolean = false,
    val modifiedOffsets: Set<Int> = emptySet(),
    val selectedOffset: Int = 0,
    val selectedLength: Int = 4,
) {
    val isLoaded: Boolean get() = bytes.isNotEmpty()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EepromBufferState) return false
        return fileName == other.fileName &&
            formatLabel == other.formatLabel &&
            version == other.version &&
            isSample == other.isSample &&
            isDirty == other.isDirty &&
            modifiedOffsets == other.modifiedOffsets &&
            selectedOffset == other.selectedOffset &&
            selectedLength == other.selectedLength &&
            bytes.size == other.bytes.size
    }

    override fun hashCode(): Int {
        var result = fileName.hashCode()
        result = 31 * result + formatLabel.hashCode()
        result = 31 * result + version
        result = 31 * result + isSample.hashCode()
        result = 31 * result + isDirty.hashCode()
        result = 31 * result + modifiedOffsets.hashCode()
        result = 31 * result + selectedOffset
        result = 31 * result + selectedLength
        result = 31 * result + bytes.size
        return result
    }
}

data class KlineUiState(
    val isConnected: Boolean = false,
    val isBusy: Boolean = false,
    val chipFamilyLabel: String = "",
    val baudRate: Int = 10400,
    val protocolMode: KlineProtocolMode = KlineProtocolMode.HONDA_72_TABLE,
    val tableIdHex: String = "00",
    val startOffsetHex: String = "0000",
    val readLengthBytes: Int = 256,
    val chunkSizeBytes: Int = 16,
    val stripEcho: Boolean = true,
    val readProgress: Float = 0f,
    val capturedBytes: ByteArray = ByteArray(0),
    val capturedVersion: Int = 0,
    val rawTxInput: String = "72 05 71 00",
    val rawChecksumType: KlineChecksumType = KlineChecksumType.HONDA_TWOS,
    val logs: List<KlineLogEntry> = emptyList(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is KlineUiState) return false
        return isConnected == other.isConnected &&
            isBusy == other.isBusy &&
            chipFamilyLabel == other.chipFamilyLabel &&
            baudRate == other.baudRate &&
            protocolMode == other.protocolMode &&
            tableIdHex == other.tableIdHex &&
            startOffsetHex == other.startOffsetHex &&
            readLengthBytes == other.readLengthBytes &&
            chunkSizeBytes == other.chunkSizeBytes &&
            stripEcho == other.stripEcho &&
            readProgress == other.readProgress &&
            capturedVersion == other.capturedVersion &&
            rawTxInput == other.rawTxInput &&
            rawChecksumType == other.rawChecksumType &&
            logs == other.logs
    }

    override fun hashCode(): Int {
        var result = isConnected.hashCode()
        result = 31 * result + isBusy.hashCode()
        result = 31 * result + capturedVersion
        result = 31 * result + logs.hashCode()
        return result
    }
}

data class MainUiState(
    val activeTab: AppTab = AppTab.READER,
    val selectedProfile: HondaEcmProfile = HondaEcmCatalog.profiles.first(),
    val buffer: EepromBufferState = EepromBufferState(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val showAscii: Boolean = true,
    val candidates: List<SmartKeyCandidate> = emptyList(),
    val checksum: ChecksumSummary = ChecksumSummary("00", "00", "00", "0000"),
    val searchQuery: String = "",
    val searchMatches: List<Int> = emptyList(),
    val activeSearchMatchIndex: Int = -1,
    val converterDirection: ConverterDirection = ConverterDirection.HEX_TO_ID,
    val converterHexInput: String = "04 7A 4B 00",
    val converterIdInput: String = "075123456",
    val converterResults: List<ConversionResult> = emptyList(),
    val preferredConverterMode: ConversionMode = ConversionMode.BIG_ENDIAN,
    val usbStatus: UsbProgrammerStatus = UsbProgrammerStatus(false, null, null, null, null),
    val kline: KlineUiState = KlineUiState(),
    val pendingScrollOffset: Int? = null,
    val isLoadingFile: Boolean = false,
)
