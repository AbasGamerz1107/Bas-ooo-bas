package com.example.domain

enum class ConversionMode(
    val shortLabel: String,
    val fullLabel: String,
    val description: String,
) {
    BIG_ENDIAN(
        shortLabel = "BE 32-bit",
        fullLabel = "Big Endian (BE)",
        description = "Urutan byte standar kiri ke kanan (AA BB CC DD)",
    ),
    LITTLE_ENDIAN(
        shortLabel = "LE Reverse",
        fullLabel = "Little Endian (Reverse)",
        description = "Urutan byte dibalik kanan ke kiri (DD CC BB AA)",
    ),
    WORD_SWAP(
        shortLabel = "Word Swap",
        fullLabel = "16-bit Word Swap",
        description = "Tukar tiap pasangan 2-byte, umum di dump 93C56/93C66 16-bit",
    ),
    WORD_REVERSE(
        shortLabel = "Swap H/L 16",
        fullLabel = "Swap Word Tinggi/Rendah",
        description = "Tukar posisi blok 16-bit depan dan belakang (CC DD AA BB)",
    ),
    NIBBLE_SWAP(
        shortLabel = "Nibble Swap",
        fullLabel = "Tukar Nibble",
        description = "Tukar digit hex atas dan bawah di setiap byte",
    ),
    INVERT_BE(
        shortLabel = "XOR FF BE",
        fullLabel = "Invert (XOR FF) BE",
        description = "Inversi bit (~byte) lalu baca Big Endian",
    ),
    INVERT_LE(
        shortLabel = "XOR FF LE",
        fullLabel = "Invert (XOR FF) LE",
        description = "Inversi bit (~byte) lalu baca Little Endian",
    ),
    BCD_DIRECT(
        shortLabel = "BCD",
        fullLabel = "BCD Langsung",
        description = "Setiap digit hex langsung menjadi digit desimal (0-9)",
    ),
}

enum class EcmCategory(val label: String) {
    ALL("Semua"),
    MATIC("Matic"),
    MAXI("Maxi"),
    SPORT("Sport"),
    CUSTOM("Manual"),
}

data class HondaEcmProfile(
    val id: String,
    val name: String,
    val code: String,
    val category: EcmCategory,
    val unitType: String,
    val eepromChip: String,
    val expectedSizeBytes: Int,
    val primaryOffset: Int,
    val backupOffset: Int? = null,
    val ecmIdOffset: Int? = null,
    val keyLengthBytes: Int = 4,
    val preferredMode: ConversionMode = ConversionMode.BIG_ENDIAN,
    val notes: String,
)

data class SmartKeyCandidate(
    val label: String,
    val offset: Int,
    val backupOffset: Int? = null,
    val rawBytes: ByteArray,
    val formattedHex: String,
    val idNumber: Long,
    val formattedId: String,
    val groupedId: String,
    val mode: ConversionMode,
    val confidence: CandidateConfidence,
    val note: String,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SmartKeyCandidate) return false
        return offset == other.offset &&
            mode == other.mode &&
            rawBytes.contentEquals(other.rawBytes) &&
            label == other.label
    }

    override fun hashCode(): Int {
        var result = offset
        result = 31 * result + mode.hashCode()
        result = 31 * result + rawBytes.contentHashCode()
        result = 31 * result + label.hashCode()
        return result
    }
}

enum class CandidateConfidence(val label: String) {
    HIGH("Terverifikasi Redundansi"),
    PROFILE("Offset Profil ECM"),
    SCAN("Kandidat Scan"),
}

data class ConversionResult(
    val mode: ConversionMode,
    val hexBytes: String,
    val idDigits: String?,
    val groupedId: String?,
    val decimalValue: String?,
    val isValidNineDigit: Boolean,
)

data class ChecksumSummary(
    val sum8Hex: String,
    val xor8Hex: String,
    val twosCompHex: String,
    val crc16CcittHex: String,
)

data class ChipPreset(
    val name: String,
    val sizeBytes: Int,
    val description: String,
)

object HondaEcmCatalog {
    val chipPresets = listOf(
        ChipPreset("93C46", 128, "1 Kbit (128 Byte)"),
        ChipPreset("24C02", 256, "2 Kbit (256 Byte)"),
        ChipPreset("93C56", 256, "2 Kbit (256 Byte)"),
        ChipPreset("24C04", 512, "4 Kbit (512 Byte)"),
        ChipPreset("93C66", 512, "4 Kbit (512 Byte)"),
        ChipPreset("24C08", 1024, "8 Kbit (1 KB)"),
        ChipPreset("93C86", 2048, "16 Kbit (2 KB)"),
    )

    val profiles = listOf(
        HondaEcmProfile(
            id = "auto",
            name = "Auto Scan Semua Honda",
            code = "ALL",
            category = EcmCategory.ALL,
            unitType = "SCU / ECM",
            eepromChip = "24Cxx / 93Cxx",
            expectedSizeBytes = 512,
            primaryOffset = 0x0040,
            backupOffset = 0x0060,
            ecmIdOffset = 0x0020,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "Memindai offset standar dan blok redundansi 4-byte yang berulang di seluruh file dump.",
        ),
        HondaEcmProfile(
            id = "vario150_k59",
            name = "Vario 125 / 150",
            code = "K59 / K60",
            category = EcmCategory.MATIC,
            unitType = "SCU + ECM",
            eepromChip = "24C04 / 93C56",
            expectedSizeBytes = 512,
            primaryOffset = 0x0040,
            backupOffset = 0x0060,
            ecmIdOffset = 0x0020,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "Vario 150 eSP Keyless (K59J/K59K) & Vario 125/150 (K60R). Umumnya baca 24C04 atau MCU SPC/Renesas dump.",
        ),
        HondaEcmProfile(
            id = "vario160_k2s",
            name = "Vario 160",
            code = "K2S",
            category = EcmCategory.MATIC,
            unitType = "SCU + ECM eSP+",
            eepromChip = "24C04 / 93C66",
            expectedSizeBytes = 512,
            primaryOffset = 0x0044,
            backupOffset = 0x0064,
            ecmIdOffset = 0x0024,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "Seri eSP+ 4-valve ABS/CBS. Cek juga mode Word Swap apabila hasil baca dari 93C66 16-bit.",
        ),
        HondaEcmProfile(
            id = "stylo160_k3v",
            name = "Stylo 160",
            code = "K3V",
            category = EcmCategory.MATIC,
            unitType = "SCU + ECM eSP+",
            eepromChip = "24C04",
            expectedSizeBytes = 512,
            primaryOffset = 0x0044,
            backupOffset = 0x0064,
            ecmIdOffset = 0x0024,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "Platform eSP+ 160 serupa Vario 160. Simpan backup file asli sebelum menulis ulang ECM/SCU.",
        ),
        HondaEcmProfile(
            id = "pcx150_k97",
            name = "PCX 150",
            code = "K97",
            category = EcmCategory.MAXI,
            unitType = "SCU + ECM",
            eepromChip = "24C04 / 93C66",
            expectedSizeBytes = 512,
            primaryOffset = 0x0040,
            backupOffset = 0x0080,
            ecmIdOffset = 0x0018,
            preferredMode = ConversionMode.WORD_SWAP,
            notes = "PCX 150 Lokal (K97G/K97F). Periksa offset redundansi & bandingkan nilai BE vs Word Swap.",
        ),
        HondaEcmProfile(
            id = "pcx160_k1z",
            name = "PCX 160",
            code = "K1Z",
            category = EcmCategory.MAXI,
            unitType = "SCU + ECM eSP+",
            eepromChip = "24C04 / 93C66",
            expectedSizeBytes = 512,
            primaryOffset = 0x0048,
            backupOffset = 0x0068,
            ecmIdOffset = 0x0028,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "PCX 160 CBS/ABS/e:HEV. Pastikan format 9-digit sesuai tag barcode Smart Key.",
        ),
        HondaEcmProfile(
            id = "adv150_k0w",
            name = "ADV 150",
            code = "K0W",
            category = EcmCategory.MAXI,
            unitType = "SCU + ECM",
            eepromChip = "24C04",
            expectedSizeBytes = 512,
            primaryOffset = 0x0040,
            backupOffset = 0x0080,
            ecmIdOffset = 0x0020,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "ADV 150 (K0WF). Sering berbagi layout blok memori dekat PCX 150.",
        ),
        HondaEcmProfile(
            id = "adv160_k0wl",
            name = "ADV 160",
            code = "K0WL",
            category = EcmCategory.MAXI,
            unitType = "SCU + ECM eSP+",
            eepromChip = "24C04 / 93C66",
            expectedSizeBytes = 512,
            primaryOffset = 0x0048,
            backupOffset = 0x0068,
            ecmIdOffset = 0x0028,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "ADV 160 HSTC/CBS. Cek kedua blok redundansi untuk memastikan integritas dump.",
        ),
        HondaEcmProfile(
            id = "scoopy_k2f",
            name = "Scoopy Prestige / Stylish",
            code = "K2F",
            category = EcmCategory.MATIC,
            unitType = "SCU + ECM",
            eepromChip = "24C04 / 93C56",
            expectedSizeBytes = 512,
            primaryOffset = 0x0030,
            backupOffset = 0x0050,
            ecmIdOffset = 0x0010,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "Scoopy generasi Keyless (K2F/K2FP). Gunakan mode BE atau LE Reverse jika nilai > 9 digit.",
        ),
        HondaEcmProfile(
            id = "beat_k1al",
            name = "BeAT Deluxe Keyless",
            code = "K1AL",
            category = EcmCategory.MATIC,
            unitType = "SCU + ECM",
            eepromChip = "24C02 / 24C04",
            expectedSizeBytes = 256,
            primaryOffset = 0x0030,
            backupOffset = 0x0050,
            ecmIdOffset = 0x0010,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "BeAT Deluxe Smart Key (2024+). Ukuran dump ringkas 256B atau 512B tergantung pembacaan IC.",
        ),
        HondaEcmProfile(
            id = "forza_k0b",
            name = "Forza 250 / X-ADV",
            code = "K0B / MKH",
            category = EcmCategory.MAXI,
            unitType = "SCU / Immo",
            eepromChip = "93C66 / 93C86",
            expectedSizeBytes = 512,
            primaryOffset = 0x0050,
            backupOffset = 0x0090,
            ecmIdOffset = 0x0030,
            preferredMode = ConversionMode.WORD_SWAP,
            notes = "Model Big Scooter Honda. Baca 16-bit (x16) sering membutuhkan mode 16-bit Word Swap.",
        ),
        HondaEcmProfile(
            id = "cbr_immo",
            name = "CBR / CB / CRF (HISS)",
            code = "K94 / K26",
            category = EcmCategory.SPORT,
            unitType = "ECM / HISS",
            eepromChip = "93C56 / 93C66",
            expectedSizeBytes = 256,
            primaryOffset = 0x0020,
            backupOffset = 0x0040,
            ecmIdOffset = 0x0008,
            preferredMode = ConversionMode.LITTLE_ENDIAN,
            notes = "Seri sport/big bike Honda dengan immobilizer HISS atau Keyless. Verifikasi offset manual bila perlu.",
        ),
        HondaEcmProfile(
            id = "custom_manual",
            name = "Manual / Offset Kustom",
            code = "RAW",
            category = EcmCategory.CUSTOM,
            unitType = "EEPROM Umum",
            eepromChip = "Semua Ukuran",
            expectedSizeBytes = 512,
            primaryOffset = 0x0000,
            backupOffset = null,
            ecmIdOffset = null,
            preferredMode = ConversionMode.BIG_ENDIAN,
            notes = "Gunakan untuk semua dump EEPROM Honda lain atau file eksperimen dengan offset pilihan sendiri.",
        ),
    )

    fun findById(id: String): HondaEcmProfile =
        profiles.firstOrNull { it.id == id } ?: profiles.first()
}
