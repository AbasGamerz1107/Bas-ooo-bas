package com.example.domain

enum class KlineProtocolMode(
    val label: String,
    val description: String,
) {
    HONDA_72_TABLE(
        label = "Honda 72 Table",
        description = "Protokol standar K-Line Honda (72 07 72 [TBL] [OFF] [LEN] [CS])",
    ),
    KWP2000_READ_MEM(
        label = "KWP2000 (0x23)",
        description = "ReadMemoryByAddress (84 10 F1 23 [HI] [LO] [LEN] [CS])",
    ),
}

enum class KlineChecksumType(val label: String) {
    HONDA_TWOS("Honda CS"),
    KWP_SUM("Sum8"),
    XOR8("XOR8"),
    NONE("Tanpa CS"),
}

enum class KlineLogDirection {
    SYS,
    TX,
    RX,
    OK,
    ERR,
}

data class KlineLogEntry(
    val id: Long,
    val timestampMs: Long,
    val direction: KlineLogDirection,
    val message: String,
)

/**
 * Pure Kotlin Honda K-Line (ISO 9141 / KWP2000 / Honda diagnostic 72-frame) protocol engine.
 */
object HondaKlineProtocol {
    const val DEFAULT_BAUD_RATE = 10400

    /**
     * Honda PGM-FI K-Line checksum: Two's complement of 8-bit sum.
     * Example: 72 05 00 F0 -> sum = 0x167 -> low = 0x67 -> CS = (0x100 - 0x67) = 0x99.
     */
    fun hondaChecksum(bytesWithoutCs: ByteArray): Byte {
        val sum = bytesWithoutCs.sumOf { it.toInt() and 0xFF } and 0xFF
        return ((0x100 - sum) and 0xFF).toByte()
    }

    /**
     * KWP2000 8-bit additive checksum.
     */
    fun kwpChecksum(bytesWithoutCs: ByteArray): Byte {
        val sum = bytesWithoutCs.sumOf { it.toInt() and 0xFF } and 0xFF
        return sum.toByte()
    }

    fun xorChecksum(bytesWithoutCs: ByteArray): Byte {
        var xor = 0
        for (b in bytesWithoutCs) xor = xor xor (b.toInt() and 0xFF)
        return (xor and 0xFF).toByte()
    }

    fun appendChecksum(raw: ByteArray, type: KlineChecksumType): ByteArray = when (type) {
        KlineChecksumType.HONDA_TWOS -> raw + hondaChecksum(raw)
        KlineChecksumType.KWP_SUM -> raw + kwpChecksum(raw)
        KlineChecksumType.XOR8 -> raw + xorChecksum(raw)
        KlineChecksumType.NONE -> raw
    }

    fun verifyHondaChecksum(frame: ByteArray): Boolean {
        if (frame.size < 2) return false
        val body = frame.copyOfRange(0, frame.size - 1)
        return frame.last() == hondaChecksum(body)
    }

    fun verifyKwpChecksum(frame: ByteArray): Boolean {
        if (frame.size < 2) return false
        val body = frame.copyOfRange(0, frame.size - 1)
        return frame.last() == kwpChecksum(body)
    }

    /** Honda K-Line Fast-Init Wakeup frame: FE 04 72 8C */
    fun buildWakeupFrame(): ByteArray = byteArrayOf(
        0xFE.toByte(),
        0x04,
        0x72,
        hondaChecksum(byteArrayOf(0xFE.toByte(), 0x04, 0x72)),
    )

    /** Honda K-Line Diagnostic Session Init frame: 72 05 00 F0 99 */
    fun buildDiagInitFrame(): ByteArray = byteArrayOf(
        0x72,
        0x05,
        0x00,
        0xF0.toByte(),
        hondaChecksum(byteArrayOf(0x72, 0x05, 0x00, 0xF0.toByte())),
    )

    /** Honda K-Line Read Table request: 72 07 72 [table] [offset] [length] [CS] */
    fun buildHondaTableReadFrame(tableId: Int, offset: Int, length: Int): ByteArray {
        val body = byteArrayOf(
            0x72,
            0x07,
            0x72,
            (tableId and 0xFF).toByte(),
            (offset and 0xFF).toByte(),
            (length and 0xFF).toByte(),
        )
        return body + hondaChecksum(body)
    }

    /** Standard KWP2000 ReadMemoryByAddress (Service 0x23) 16-bit address */
    fun buildKwpReadMemoryFrame(address: Int, length: Int): ByteArray {
        val body = byteArrayOf(
            0x84.toByte(), // Header with 4 data bytes (physical addressing)
            0x10,          // Target ECM
            0xF1.toByte(), // Tester source
            0x23,          // ReadMemoryByAddress
            ((address ushr 8) and 0xFF).toByte(),
            (address and 0xFF).toByte(),
            (length and 0xFF).toByte(),
        )
        return body + kwpChecksum(body)
    }

    /**
     * Strips echoed transmitted bytes from the start of a single-wire half-duplex K-Line response.
     */
    fun stripEcho(tx: ByteArray, rx: ByteArray): ByteArray {
        if (rx.size >= tx.size && rx.copyOfRange(0, tx.size).contentEquals(tx)) {
            return rx.copyOfRange(tx.size, rx.size)
        }
        return rx
    }

    /**
     * Extracts payload data bytes from a Honda 72-table reply:
     * Format: [02] [totalLen] [72] [tableId] [offset] [data...] [CS]
     * Falls back to returning body bytes for KWP2000 0x63 positive response.
     */
    fun extractPayload(response: ByteArray, mode: KlineProtocolMode): ByteArray? {
        if (response.size < 4) return null
        return when (mode) {
            KlineProtocolMode.HONDA_72_TABLE -> {
                if (verifyHondaChecksum(response) && response.size >= 6) {
                    val header = response[0].toInt() and 0xFF
                    if (header == 0x02 || header == 0x72) {
                        response.copyOfRange(5, response.size - 1)
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
            KlineProtocolMode.KWP2000_READ_MEM -> {
                // Positive response: [fmt] [tgt] [src] [0x63] [data...] [CS]
                if (verifyKwpChecksum(response) && response.size >= 5 && (response[3].toInt() and 0xFF) == 0x63) {
                    response.copyOfRange(4, response.size - 1)
                } else if (response.isNotEmpty() && (response[0].toInt() and 0xFF) == 0x63) {
                    response.copyOfRange(1, (response.size - 1).coerceAtLeast(1))
                } else {
                    null
                }
            }
        }
    }

    /**
     * Performs Honda K-Line Fast-Init using real FTDI TX break timing:
     * Pull K-Line LOW for 70 ms, release HIGH for 120 ms, then transmit wakeup & init frames.
     */
    fun performFastInit(
        driver: UsbSerialDriver,
        stripEchoEnabled: Boolean,
        onLog: (KlineLogDirection, String) -> Unit,
    ): Boolean {
        return try {
            onLog(KlineLogDirection.SYS, "Fast-Init: K-Line LOW 70ms...")
            driver.setBreak(true)
            Thread.sleep(70)
            driver.setBreak(false)
            onLog(KlineLogDirection.SYS, "Fast-Init: K-Line HIGH 120ms...")
            Thread.sleep(120)
            driver.purgeBuffers()

            // Step 1: Wakeup frame FE 04 72 8C
            val wakeup = buildWakeupFrame()
            driver.write(wakeup)
            onLog(KlineLogDirection.TX, HexEngine.bytesToHex(wakeup) + " (Wakeup)")
            Thread.sleep(25)
            val wakeRaw = driver.readAvailable(300)
            val wakeClean = if (stripEchoEnabled) stripEcho(wakeup, wakeRaw) else wakeRaw
            if (wakeClean.isNotEmpty()) {
                onLog(KlineLogDirection.RX, HexEngine.bytesToHex(wakeClean))
            }

            // Step 2: Diagnostic Init frame 72 05 00 F0 99
            val initFrame = buildDiagInitFrame()
            driver.write(initFrame)
            onLog(KlineLogDirection.TX, HexEngine.bytesToHex(initFrame) + " (Init)")
            val initRaw = driver.readAvailable(500)
            val initClean = if (stripEchoEnabled) stripEcho(initFrame, initRaw) else initRaw
            if (initClean.isNotEmpty()) {
                val csOk = verifyHondaChecksum(initClean)
                onLog(
                    if (csOk) KlineLogDirection.OK else KlineLogDirection.RX,
                    HexEngine.bytesToHex(initClean) + if (csOk) " (CS OK)" else "",
                )
                true
            } else {
                onLog(KlineLogDirection.ERR, "Tidak ada balasan dari ECM. Cek 12V, massa, pin K-Line, & kontak ON.")
                false
            }
        } catch (e: Exception) {
            onLog(KlineLogDirection.ERR, "Gagal Fast-Init: ${e.localizedMessage ?: "USB error"}")
            false
        }
    }

    /**
     * Performs classic ISO 9141 5-baud init sending address 0x33 (LSB first, 200ms per bit).
     */
    fun performFiveBaudInit(
        driver: UsbSerialDriver,
        stripEchoEnabled: Boolean,
        onLog: (KlineLogDirection, String) -> Unit,
    ): Boolean {
        return try {
            val address = 0x33
            onLog(KlineLogDirection.SYS, "5-Baud Init: Mengirim 0x33 (200ms/bit)...")
            driver.purgeBuffers()
            // Start bit (LOW)
            driver.setBreak(true)
            Thread.sleep(200)
            // 8 data bits LSB first
            for (bit in 0 until 8) {
                val isOne = ((address ushr bit) and 0x01) == 1
                driver.setBreak(!isOne)
                Thread.sleep(200)
            }
            // Stop bit (HIGH)
            driver.setBreak(false)
            Thread.sleep(200)

            val resp = driver.readAvailable(700)
            val clean = if (stripEchoEnabled) resp else resp
            if (clean.isNotEmpty()) {
                onLog(KlineLogDirection.OK, "Balasan 5-Baud: ${HexEngine.bytesToHex(clean)}")
                true
            } else {
                onLog(KlineLogDirection.ERR, "Tidak ada sinkronisasi 0x55 dari ECM pada 5-Baud Init.")
                false
            }
        } catch (e: Exception) {
            driver.setBreak(false)
            onLog(KlineLogDirection.ERR, "Gagal 5-Baud Init: ${e.localizedMessage ?: "USB error"}")
            false
        }
    }
}
