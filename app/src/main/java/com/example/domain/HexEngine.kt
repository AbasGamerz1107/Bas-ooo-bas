package com.example.domain

import java.util.Locale
import kotlin.math.min

object HexEngine {
    const val MAX_SMART_KEY_ID = 999_999_999L

    fun byteToHex(b: Byte): String =
        String.format(Locale.US, "%02X", b.toInt() and 0xFF)

    fun bytesToHex(bytes: ByteArray, separator: String = " "): String =
        bytes.joinToString(separator) { byteToHex(it) }

    fun offsetToHex(offset: Int, width: Int = 4): String =
        String.format(Locale.US, "%0${width}X", offset)

    fun byteToBinary(b: Byte): String =
        Integer.toBinaryString(b.toInt() and 0xFF).padStart(8, '0')

    fun byteToPrintableAscii(b: Byte): Char {
        val v = b.toInt() and 0xFF
        return if (v in 32..126) v.toChar() else '.'
    }

    fun formatId(id: Long): String =
        String.format(Locale.US, "%09d", id.coerceIn(0L, MAX_SMART_KEY_ID))

    fun groupNineDigitId(idDigits: String): String {
        val clean = idDigits.filter { it.isDigit() }.padStart(9, '0').takeLast(9)
        return "${clean.substring(0, 3)} - ${clean.substring(3, 6)} - ${clean.substring(6, 9)}"
    }

    /**
     * Parses a user-entered hex string like "07 5B CD 15", "0x075BCD15", or "075bcd15".
     * Returns null if non-hex characters remain or length is odd.
     */
    fun parseHexString(input: String): ByteArray? {
        val sanitized = input
            .replace("0x", "", ignoreCase = true)
            .replace("0X", "")
            .replace("[^0-9a-fA-F]".toRegex(), "")
        if (sanitized.isEmpty() || sanitized.length % 2 != 0) return null
        return ByteArray(sanitized.length / 2) { idx ->
            val hi = sanitized[idx * 2].digitToInt(16)
            val lo = sanitized[idx * 2 + 1].digitToInt(16)
            ((hi shl 4) or lo).toByte()
        }
    }

    fun parseSingleHexByte(input: String): Byte? {
        val clean = input.trim().removePrefix("0x").removePrefix("0X")
        if (clean.isEmpty() || clean.length > 2) return null
        return clean.toIntOrNull(16)?.takeIf { it in 0..255 }?.toByte()
    }

    fun parseOffsetInput(input: String): Int? {
        val clean = input.trim()
        return if (clean.startsWith("0x", ignoreCase = true)) {
            clean.substring(2).toIntOrNull(16)
        } else {
            // Try hex first if contains A-F or leading 0, else accept hex by default for technicians
            clean.toIntOrNull(16)
        }
    }

    fun transformBytesForMode(source: ByteArray, mode: ConversionMode): ByteArray {
        val four = padToFourBytes(source)
        return when (mode) {
            ConversionMode.BIG_ENDIAN -> four
            ConversionMode.LITTLE_ENDIAN -> four.reversedArray()
            ConversionMode.WORD_SWAP -> byteArrayOf(four[1], four[0], four[3], four[2])
            ConversionMode.WORD_REVERSE -> byteArrayOf(four[2], four[3], four[0], four[1])
            ConversionMode.NIBBLE_SWAP -> ByteArray(4) { i ->
                val v = four[i].toInt() and 0xFF
                (((v and 0x0F) shl 4) or ((v and 0xF0) ushr 4)).toByte()
            }
            ConversionMode.INVERT_BE -> ByteArray(4) { i -> (four[i].toInt() xor 0xFF).toByte() }
            ConversionMode.INVERT_LE -> ByteArray(4) { i ->
                (four[3 - i].toInt() xor 0xFF).toByte()
            }
            ConversionMode.BCD_DIRECT -> source
        }
    }

    private fun padToFourBytes(bytes: ByteArray): ByteArray {
        if (bytes.size == 4) return bytes.copyOf()
        if (bytes.size > 4) return bytes.copyOfRange(0, 4)
        val out = ByteArray(4)
        val start = 4 - bytes.size
        bytes.copyInto(out, start)
        return out
    }

    fun bytesToUnsignedLongBE(bytes: ByteArray): Long {
        var result = 0L
        for (b in bytes) {
            result = (result shl 8) or (b.toLong() and 0xFFL)
        }
        return result
    }

    fun isValidBcd(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        return bytes.all { b ->
            val v = b.toInt() and 0xFF
            ((v ushr 4) <= 9) && ((v and 0x0F) <= 9)
        }
    }

    fun convertBytes(source: ByteArray, mode: ConversionMode): ConversionResult {
        if (source.isEmpty()) {
            return ConversionResult(mode, "-", null, null, null, false)
        }
        if (mode == ConversionMode.BCD_DIRECT) {
            val hex = bytesToHex(source)
            if (!isValidBcd(source)) {
                return ConversionResult(mode, hex, null, null, null, false)
            }
            val bcdStr = buildString {
                for (b in source) {
                    val v = b.toInt() and 0xFF
                    append(v ushr 4)
                    append(v and 0x0F)
                }
            }
            val trimmed = bcdStr.trimStart('0').ifEmpty { "0" }
            val numeric = trimmed.toLongOrNull()
            val valid9 = numeric != null && numeric in 0..MAX_SMART_KEY_ID
            val formatted = if (valid9) formatId(numeric) else null
            return ConversionResult(
                mode = mode,
                hexBytes = hex,
                idDigits = formatted,
                groupedId = formatted?.let(::groupNineDigitId),
                decimalValue = trimmed,
                isValidNineDigit = valid9,
            )
        }

        val transformed = transformBytesForMode(source, mode)
        val decimal = bytesToUnsignedLongBE(transformed)
        val valid9 = decimal in 0..MAX_SMART_KEY_ID
        val idDigits = if (valid9) formatId(decimal) else null
        return ConversionResult(
            mode = mode,
            hexBytes = bytesToHex(transformed),
            idDigits = idDigits,
            groupedId = idDigits?.let(::groupNineDigitId),
            decimalValue = decimal.toString(),
            isValidNineDigit = valid9,
        )
    }

    fun convertAllModes(source: ByteArray): List<ConversionResult> =
        ConversionMode.entries.map { mode -> convertBytes(source, mode) }

    /**
     * Reverse conversion: 9-digit Honda Smart Key ID -> 4-byte hex representations.
     */
    fun idToAllHexRepresentations(idInput: String): List<ConversionResult>? {
        val digits = idInput.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        val idValue = digits.toLongOrNull() ?: return null
        if (idValue !in 0..MAX_SMART_KEY_ID) return null

        val be = byteArrayOf(
            ((idValue ushr 24) and 0xFF).toByte(),
            ((idValue ushr 16) and 0xFF).toByte(),
            ((idValue ushr 8) and 0xFF).toByte(),
            (idValue and 0xFF).toByte(),
        )
        val formattedId = formatId(idValue)
        val grouped = groupNineDigitId(formattedId)

        return listOf(
            ConversionResult(
                mode = ConversionMode.BIG_ENDIAN,
                hexBytes = bytesToHex(be),
                idDigits = formattedId,
                groupedId = grouped,
                decimalValue = idValue.toString(),
                isValidNineDigit = true,
            ),
            ConversionResult(
                mode = ConversionMode.LITTLE_ENDIAN,
                hexBytes = bytesToHex(be.reversedArray()),
                idDigits = formattedId,
                groupedId = grouped,
                decimalValue = idValue.toString(),
                isValidNineDigit = true,
            ),
            ConversionResult(
                mode = ConversionMode.WORD_SWAP,
                hexBytes = bytesToHex(byteArrayOf(be[1], be[0], be[3], be[2])),
                idDigits = formattedId,
                groupedId = grouped,
                decimalValue = idValue.toString(),
                isValidNineDigit = true,
            ),
            ConversionResult(
                mode = ConversionMode.WORD_REVERSE,
                hexBytes = bytesToHex(byteArrayOf(be[2], be[3], be[0], be[1])),
                idDigits = formattedId,
                groupedId = grouped,
                decimalValue = idValue.toString(),
                isValidNineDigit = true,
            ),
            ConversionResult(
                mode = ConversionMode.NIBBLE_SWAP,
                hexBytes = bytesToHex(transformBytesForMode(be, ConversionMode.NIBBLE_SWAP)),
                idDigits = formattedId,
                groupedId = grouped,
                decimalValue = idValue.toString(),
                isValidNineDigit = true,
            ),
            ConversionResult(
                mode = ConversionMode.INVERT_BE,
                hexBytes = bytesToHex(transformBytesForMode(be, ConversionMode.INVERT_BE)),
                idDigits = formattedId,
                groupedId = grouped,
                decimalValue = idValue.toString(),
                isValidNineDigit = true,
            ),
            ConversionResult(
                mode = ConversionMode.INVERT_LE,
                hexBytes = bytesToHex(transformBytesForMode(be, ConversionMode.INVERT_LE)),
                idDigits = formattedId,
                groupedId = grouped,
                decimalValue = idValue.toString(),
                isValidNineDigit = true,
            ),
            ConversionResult(
                mode = ConversionMode.BCD_DIRECT,
                hexBytes = encodeBcdTenDigits(formattedId),
                idDigits = formattedId,
                groupedId = grouped,
                decimalValue = idValue.toString(),
                isValidNineDigit = true,
            ),
        )
    }

    private fun encodeBcdTenDigits(nineDigits: String): String {
        val padded = nineDigits.padStart(10, '0')
        val out = ByteArray(5) { idx ->
            val hi = padded[idx * 2].digitToInt()
            val lo = padded[idx * 2 + 1].digitToInt()
            ((hi shl 4) or lo).toByte()
        }
        return bytesToHex(out)
    }

    fun calculateChecksums(bytes: ByteArray, start: Int = 0, endExclusive: Int = bytes.size): ChecksumSummary {
        if (bytes.isEmpty() || start >= endExclusive) {
            return ChecksumSummary("00", "00", "00", "0000")
        }
        val safeStart = start.coerceIn(0, bytes.size)
        val safeEnd = endExclusive.coerceIn(safeStart, bytes.size)
        var sum = 0
        var xor = 0
        var crc = 0xFFFF

        for (i in safeStart until safeEnd) {
            val v = bytes[i].toInt() and 0xFF
            sum = (sum + v) and 0xFF
            xor = xor xor v
            crc = crc xor (v shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        val twosComp = ((sum.inv() + 1) and 0xFF)
        return ChecksumSummary(
            sum8Hex = String.format(Locale.US, "%02X", sum),
            xor8Hex = String.format(Locale.US, "%02X", xor),
            twosCompHex = String.format(Locale.US, "%02X", twosComp),
            crc16CcittHex = String.format(Locale.US, "%04X", crc),
        )
    }

    /**
     * Parses raw binary bytes OR Intel HEX text file automatically.
     * Returns pair of (bytes, formatLabel).
     */
    fun decodeDumpContent(rawBytes: ByteArray, fileName: String?): Pair<ByteArray, String> {
        val isHexExtension = fileName?.endsWith(".hex", ignoreCase = true) == true
        val looksLikeIntelHex = isHexExtension || (
            rawBytes.isNotEmpty() &&
                rawBytes.first() == ':'.code.toByte() &&
                rawBytes.take(min(64, rawBytes.size)).all { it in 9..126 }
            )
        if (looksLikeIntelHex) {
            val parsed = parseIntelHex(rawBytes.decodeToString())
            if (parsed != null && parsed.isNotEmpty()) {
                return parsed to "Intel HEX"
            }
        }
        return rawBytes to "Binary BIN"
    }

    fun parseIntelHex(text: String): ByteArray? {
        val memory = mutableMapOf<Int, Byte>()
        var extendedAddr = 0
        var maxAddr = -1

        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
        var validRecordCount = 0
        for (line in lines) {
            if (!line.startsWith(":")) continue
            val hexBody = line.substring(1)
            val record = parseHexString(hexBody) ?: return null
            if (record.size < 5) return null

            val count = record[0].toInt() and 0xFF
            val addr = ((record[1].toInt() and 0xFF) shl 8) or (record[2].toInt() and 0xFF)
            val type = record[3].toInt() and 0xFF
            if (record.size != count + 5) return null

            // Check record checksum
            val checksumSum = record.sumOf { it.toInt() and 0xFF } and 0xFF
            if (checksumSum != 0) return null

            validRecordCount++
            when (type) {
                0x00 -> {
                    for (i in 0 until count) {
                        val absAddr = extendedAddr + addr + i
                        memory[absAddr] = record[4 + i]
                        if (absAddr > maxAddr) maxAddr = absAddr
                    }
                }
                0x01 -> break
                0x02 -> {
                    if (count == 2) {
                        extendedAddr = (((record[4].toInt() and 0xFF) shl 8) or (record[5].toInt() and 0xFF)) shl 4
                    }
                }
                0x04 -> {
                    if (count == 2) {
                        extendedAddr = (((record[4].toInt() and 0xFF) shl 8) or (record[5].toInt() and 0xFF)) shl 16
                    }
                }
            }
        }
        if (validRecordCount == 0 || maxAddr < 0) return null
        val size = min(maxAddr + 1, 256 * 1024)
        val out = ByteArray(size) { 0xFF.toByte() }
        for ((addr, value) in memory) {
            if (addr in 0 until size) out[addr] = value
        }
        return out
    }

    fun encodeIntelHex(bytes: ByteArray, bytesPerRecord: Int = 16): String {
        val sb = StringBuilder()
        var offset = 0
        var lastUpper = -1

        while (offset < bytes.size) {
            val upper = (offset ushr 16) and 0xFFFF
            if (upper != lastUpper) {
                val hi = (upper ushr 8) and 0xFF
                val lo = upper and 0xFF
                val sum = (2 + 0 + 0 + 4 + hi + lo) and 0xFF
                val cksum = ((sum.inv() + 1) and 0xFF)
                sb.append(String.format(Locale.US, ":02000004%02X%02X%02X\n", hi, lo, cksum))
                lastUpper = upper
            }
            val len = min(bytesPerRecord, bytes.size - offset)
            val addr = offset and 0xFFFF
            var sum = len + ((addr ushr 8) and 0xFF) + (addr and 0xFF) + 0
            sb.append(String.format(Locale.US, ":%02X%04X00", len, addr))
            for (i in 0 until len) {
                val v = bytes[offset + i].toInt() and 0xFF
                sum += v
                sb.append(String.format(Locale.US, "%02X", v))
            }
            val cksum = (((sum and 0xFF).inv() + 1) and 0xFF)
            sb.append(String.format(Locale.US, "%02X\n", cksum))
            offset += len
        }
        sb.append(":00000001FF\n")
        return sb.toString()
    }

    fun searchHexOrAscii(bytes: ByteArray, query: String): List<Int> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || bytes.isEmpty()) return emptyList()
        val pattern = parseHexString(trimmed) ?: trimmed.encodeToByteArray()
        if (pattern.isEmpty() || pattern.size > bytes.size) return emptyList()

        val matches = mutableListOf<Int>()
        for (i in 0..bytes.size - pattern.size) {
            var matched = true
            for (j in pattern.indices) {
                if (bytes[i + j] != pattern[j]) {
                    matched = false
                    break
                }
            }
            if (matched) matches.add(i)
            if (matches.size >= 100) break
        }
        return matches
    }

    /**
     * Scans EEPROM bytes using the selected Honda ECM profile + automatic redundancy block detection.
     */
    fun scanSmartKeyCandidates(bytes: ByteArray, profile: HondaEcmProfile): List<SmartKeyCandidate> {
        if (bytes.size < 4) return emptyList()
        val results = mutableListOf<SmartKeyCandidate>()
        val seenOffsets = mutableSetOf<Int>()

        // 1. Check profile's primary offset + backup offset
        val pOff = profile.primaryOffset
        if (pOff + 4 <= bytes.size) {
            val slice = bytes.copyOfRange(pOff, pOff + 4)
            val isUniform = slice.all { it == 0xFF.toByte() } || slice.all { it == 0x00.toByte() }
            val bOff = profile.backupOffset?.takeIf { it + 4 <= bytes.size }
            val backupMatch = bOff != null && bytes.copyOfRange(bOff, bOff + 4).contentEquals(slice)

            if (!isUniform) {
                val conv = convertBytes(slice, profile.preferredMode)
                val fallbackConv = if (conv.isValidNineDigit) conv else convertBytes(slice, ConversionMode.BIG_ENDIAN)
                if (fallbackConv.isValidNineDigit && fallbackConv.idDigits != null) {
                    val idLong = fallbackConv.idDigits.toLong()
                    results.add(
                        SmartKeyCandidate(
                            label = if (backupMatch) "ID Smart Key Utama" else "Offset Profil ${profile.code}",
                            offset = pOff,
                            backupOffset = if (backupMatch) bOff else null,
                            rawBytes = slice,
                            formattedHex = bytesToHex(slice),
                            idNumber = idLong,
                            formattedId = fallbackConv.idDigits,
                            groupedId = groupNineDigitId(fallbackConv.idDigits),
                            mode = fallbackConv.mode,
                            confidence = if (backupMatch) CandidateConfidence.HIGH else CandidateConfidence.PROFILE,
                            note = if (backupMatch) {
                                "Cocok 100% dengan blok cadangan di 0x${offsetToHex(bOff!!)}"
                            } else {
                                "Dibaca dari offset default ${profile.name}"
                            },
                        )
                    )
                    seenOffsets.add(pOff)
                    if (backupMatch && bOff != null) seenOffsets.add(bOff)
                }
            }
        }

        // 2. Check ECMID offset if present and non-uniform
        val ecmOff = profile.ecmIdOffset
        if (ecmOff != null && ecmOff + 4 <= bytes.size && ecmOff !in seenOffsets) {
            val slice = bytes.copyOfRange(ecmOff, ecmOff + 4)
            if (!isBlankOrRepeatedByte(slice)) {
                val conv = convertBytes(slice, ConversionMode.BIG_ENDIAN)
                if (conv.isValidNineDigit && conv.idDigits != null) {
                    results.add(
                        SmartKeyCandidate(
                            label = "ECMID / Blok Sinkron",
                            offset = ecmOff,
                            rawBytes = slice,
                            formattedHex = bytesToHex(slice),
                            idNumber = conv.idDigits.toLong(),
                            formattedId = conv.idDigits,
                            groupedId = groupNineDigitId(conv.idDigits),
                            mode = ConversionMode.BIG_ENDIAN,
                            confidence = CandidateConfidence.PROFILE,
                            note = "Terdeteksi di area sinkronisasi ECM",
                        )
                    )
                    seenOffsets.add(ecmOff)
                }
            }
        }

        // 3. Redundancy scan: find repeated non-uniform 4-byte blocks aligned to 4 bytes
        val blockPositions = mutableMapOf<String, MutableList<Int>>()
        val scanLimit = min(bytes.size - 3, 2048)
        for (i in 0 until scanLimit step 4) {
            val slice = bytes.copyOfRange(i, i + 4)
            if (isBlankOrRepeatedByte(slice)) continue
            val key = bytesToHex(slice, "")
            blockPositions.getOrPut(key) { mutableListOf() }.add(i)
        }

        for ((_, positions) in blockPositions.entries.sortedByDescending { it.value.size }) {
            if (positions.size < 2) continue
            val first = positions.first()
            if (first in seenOffsets) continue
            val slice = bytes.copyOfRange(first, first + 4)
            val conv = pickBestMode(slice, profile.preferredMode) ?: continue
            val idDigits = conv.idDigits ?: continue
            results.add(
                SmartKeyCandidate(
                    label = "Blok Berulang (${positions.size}x)",
                    offset = first,
                    backupOffset = positions[1],
                    rawBytes = slice,
                    formattedHex = bytesToHex(slice),
                    idNumber = idDigits.toLong(),
                    formattedId = idDigits,
                    groupedId = groupNineDigitId(idDigits),
                    mode = conv.mode,
                    confidence = CandidateConfidence.HIGH,
                    note = "Identik dengan offset 0x${offsetToHex(positions[1])}",
                )
            )
            seenOffsets.addAll(positions)
            if (results.size >= 6) break
        }

        return results
    }

    private fun isBlankOrRepeatedByte(slice: ByteArray): Boolean {
        if (slice.isEmpty()) return true
        val first = slice[0]
        return slice.all { it == first }
    }

    private fun pickBestMode(slice: ByteArray, preferred: ConversionMode): ConversionResult? {
        val ordered = listOf(preferred, ConversionMode.BIG_ENDIAN, ConversionMode.LITTLE_ENDIAN, ConversionMode.WORD_SWAP)
            .distinct()
        for (mode in ordered) {
            val res = convertBytes(slice, mode)
            if (res.isValidNineDigit) return res
        }
        return null
    }

    /**
     * Generates a clearly labeled educational practice EEPROM structure for exploring the
     * Hex Editor and Smart Key ID converter without requiring a physical `.bin` file.
     */
    fun generatePracticeDump(profile: HondaEcmProfile): ByteArray {
        val size = profile.expectedSizeBytes.coerceIn(128, 2048)
        val buffer = ByteArray(size) { 0xFF.toByte() }

        // ASCII header tag marking it unmistakably as a practice structure
        val tag = "DEMO-${profile.code}".take(16).encodeToByteArray()
        tag.copyInto(buffer, 0x0000)

        // Practice ECMID block (0x0020 or profile ecmIdOffset)
        val ecmOff = (profile.ecmIdOffset ?: 0x0020).coerceIn(0, size - 4)
        byteArrayOf(0x04, 0xD2.toByte(), 0x1A, 0x35).copyInto(buffer, ecmOff)

        // Practice Smart Key ID: 075 123 456 -> 0x04 0x7A 0x4B 0x00 (BE)
        val demoKeyId = 75_123_456L
        val be = byteArrayOf(
            ((demoKeyId ushr 24) and 0xFF).toByte(),
            ((demoKeyId ushr 16) and 0xFF).toByte(),
            ((demoKeyId ushr 8) and 0xFF).toByte(),
            (demoKeyId and 0xFF).toByte(),
        )
        val encoded = transformBytesForMode(be, profile.preferredMode)
        val pOff = profile.primaryOffset.coerceIn(0, size - 4)
        encoded.copyInto(buffer, pOff)

        // Redundancy backup block
        val bOff = profile.backupOffset?.takeIf { it + 4 <= size }
        if (bOff != null) {
            encoded.copyInto(buffer, bOff)
        }

        // Extra metadata flags to make hex view realistic & easy to learn
        if (size >= 160) {
            byteArrayOf(0xAA.toByte(), 0x55, 0x01, 0x00, 0x02, 0x10, 0x48, 0x4D).copyInto(buffer, 0x0010)
            byteArrayOf(0x53, 0x4B, 0x5F, 0x49, 0x44, 0x5F, 0x30, 0x31).copyInto(buffer, 0x0090)
        }
        return buffer
    }

    fun generateBlankBuffer(sizeBytes: Int, fillByte: Byte): ByteArray =
        ByteArray(sizeBytes.coerceIn(64, 65_536)) { fillByte }
}
