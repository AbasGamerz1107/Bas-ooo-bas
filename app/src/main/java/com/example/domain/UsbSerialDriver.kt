package com.example.domain

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import java.io.Closeable
import kotlin.math.roundToInt

enum class SerialChipFamily(val label: String) {
    FTDI("FTDI"),
    CH340("CH340/CH341"),
    CP210X("CP210x"),
    PL2303("PL2303"),
    GENERIC("USB-Serial"),
}

/**
 * Pure Android USB Host serial driver focused on FTDI FT232R/FT-X/FT232H (full TX break timing
 * for Honda K-Line 10400 bps Fast-Init & 5-Baud init) plus CH340/CP2102/PL2303 compatibility.
 */
class UsbSerialDriver private constructor(
    val device: UsbDevice,
    val chipFamily: SerialChipFamily,
    private val connection: UsbDeviceConnection,
    private val usbInterface: UsbInterface,
    private val readEndpoint: UsbEndpoint,
    private val writeEndpoint: UsbEndpoint,
) : Closeable {

    private var currentBaud: Int = 10400
    private val rawPacketBuffer = ByteArray(maxOf(readEndpoint.maxPacketSize, 64))
    private val rxQueue = ArrayDeque<Byte>()

    fun configurePort(baudRate: Int = 10400) {
        currentBaud = baudRate
        when (chipFamily) {
            SerialChipFamily.FTDI -> initFtdi(baudRate)
            SerialChipFamily.CH340 -> initCh340(baudRate)
            SerialChipFamily.CP210X -> initCp210x(baudRate)
            SerialChipFamily.PL2303 -> initPl2303(baudRate)
            SerialChipFamily.GENERIC -> initCdcAcm(baudRate)
        }
        purgeBuffers()
    }

    fun setBreak(enabled: Boolean) {
        when (chipFamily) {
            SerialChipFamily.FTDI -> {
                // 8 data bits, no parity, 1 stop bit, bit 14 = BREAK
                val dataValue = if (enabled) (8 or 0x4000) else 8
                connection.controlTransfer(
                    REQTYPE_HOST_TO_DEVICE_VENDOR,
                    FTDI_SIO_SET_DATA,
                    dataValue,
                    FTDI_INDEX,
                    null,
                    0,
                    USB_TIMEOUT_MS,
                )
            }
            SerialChipFamily.CP210X -> {
                connection.controlTransfer(
                    REQTYPE_HOST_TO_DEVICE_VENDOR,
                    CP210X_SET_BREAK,
                    if (enabled) 1 else 0,
                    0,
                    null,
                    0,
                    USB_TIMEOUT_MS,
                )
            }
            SerialChipFamily.CH340 -> {
                // CH340 break control via line control register 0x18
                val lcr = if (enabled) 0x43 else 0x03
                connection.controlTransfer(
                    REQTYPE_HOST_TO_DEVICE_VENDOR,
                    0x9A,
                    0x2518,
                    0x00C3 and 0xFF00 or lcr,
                    null,
                    0,
                    USB_TIMEOUT_MS,
                )
            }
            else -> {
                // CDC-ACM SEND_BREAK (0x23)
                connection.controlTransfer(
                    0x21,
                    0x23,
                    if (enabled) 0xFFFF else 0,
                    0,
                    null,
                    0,
                    USB_TIMEOUT_MS,
                )
            }
        }
    }

    fun purgeBuffers() {
        rxQueue.clear()
        if (chipFamily == SerialChipFamily.FTDI) {
            connection.controlTransfer(
                REQTYPE_HOST_TO_DEVICE_VENDOR,
                FTDI_SIO_RESET,
                FTDI_RESET_PURGE_RX,
                FTDI_INDEX,
                null,
                0,
                USB_TIMEOUT_MS,
            )
            connection.controlTransfer(
                REQTYPE_HOST_TO_DEVICE_VENDOR,
                FTDI_SIO_RESET,
                FTDI_RESET_PURGE_TX,
                FTDI_INDEX,
                null,
                0,
                USB_TIMEOUT_MS,
            )
        }
        // Drain any stale endpoint bytes quickly
        val drain = ByteArray(maxOf(readEndpoint.maxPacketSize, 64))
        repeat(4) {
            val n = connection.bulkTransfer(readEndpoint, drain, drain.size, 15)
            if (n <= (if (chipFamily == SerialChipFamily.FTDI) 2 else 0)) return
        }
    }

    fun write(data: ByteArray, timeoutMs: Int = USB_TIMEOUT_MS): Int {
        if (data.isEmpty()) return 0
        return connection.bulkTransfer(writeEndpoint, data, data.size, timeoutMs)
    }

    /**
     * Reads up to [maxBytes] within [timeoutMs] total window.
     * Automatically strips the 2-byte modem status header emitted by FTDI chips on every packet.
     */
    fun readExact(maxBytes: Int, timeoutMs: Int): ByteArray {
        val deadline = System.currentTimeMillis() + timeoutMs
        val out = ByteArray(maxBytes)
        var collected = 0

        while (collected < maxBytes) {
            while (rxQueue.isNotEmpty() && collected < maxBytes) {
                out[collected++] = rxQueue.removeFirst()
            }
            if (collected >= maxBytes) break
            val remaining = (deadline - System.currentTimeMillis()).toInt()
            if (remaining <= 0) break

            val chunkTimeout = remaining.coerceIn(10, 120)
            val n = connection.bulkTransfer(readEndpoint, rawPacketBuffer, rawPacketBuffer.size, chunkTimeout)
            if (n > 0) {
                if (chipFamily == SerialChipFamily.FTDI) {
                    val packetSize = readEndpoint.maxPacketSize.coerceAtLeast(64)
                    var pos = 0
                    while (pos < n) {
                        val end = minOf(pos + packetSize, n)
                        // Skip 2-byte FTDI status header at the start of each USB packet
                        for (i in (pos + 2) until end) {
                            rxQueue.addLast(rawPacketBuffer[i])
                        }
                        pos = end
                    }
                } else {
                    for (i in 0 until n) {
                        rxQueue.addLast(rawPacketBuffer[i])
                    }
                }
            }
        }
        return if (collected == out.size) out else out.copyOf(collected)
    }

    fun readAvailable(timeoutMs: Int): ByteArray = readExact(256, timeoutMs)

    override fun close() {
        try {
            connection.releaseInterface(usbInterface)
        } catch (_: Exception) {
        }
        try {
            connection.close()
        } catch (_: Exception) {
        }
    }

    // ---- FTDI Initialization (FT232R / FT-X / FT232H) ----
    private fun initFtdi(baudRate: Int) {
        // Reset
        connection.controlTransfer(
            REQTYPE_HOST_TO_DEVICE_VENDOR,
            FTDI_SIO_RESET,
            FTDI_RESET_SIO,
            FTDI_INDEX,
            null,
            0,
            USB_TIMEOUT_MS,
        )
        // Set 8N1
        connection.controlTransfer(
            REQTYPE_HOST_TO_DEVICE_VENDOR,
            FTDI_SIO_SET_DATA,
            8,
            FTDI_INDEX,
            null,
            0,
            USB_TIMEOUT_MS,
        )
        // Disable flow control
        connection.controlTransfer(
            REQTYPE_HOST_TO_DEVICE_VENDOR,
            FTDI_SIO_SET_FLOW_CTRL,
            0,
            FTDI_INDEX,
            null,
            0,
            USB_TIMEOUT_MS,
        )
        // Assert DTR & RTS (keeps K-Line transceiver powered if bus-assisted)
        connection.controlTransfer(
            REQTYPE_HOST_TO_DEVICE_VENDOR,
            FTDI_SIO_MODEM_CTRL,
            0x0303,
            FTDI_INDEX,
            null,
            0,
            USB_TIMEOUT_MS,
        )
        // Low latency timer (2 ms) for fast K-Line timing response
        connection.controlTransfer(
            REQTYPE_HOST_TO_DEVICE_VENDOR,
            FTDI_SIO_SET_LATENCY_TIMER,
            2,
            FTDI_INDEX,
            null,
            0,
            USB_TIMEOUT_MS,
        )
        // Set exact baud rate (e.g. 10400 bps)
        val (value, index) = computeFtdiBaudDivisor(baudRate)
        connection.controlTransfer(
            REQTYPE_HOST_TO_DEVICE_VENDOR,
            FTDI_SIO_SET_BAUD_RATE,
            value,
            index,
            null,
            0,
            USB_TIMEOUT_MS,
        )
    }

    private fun initCh340(baudRate: Int) {
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0xA1, 0, 0, null, 0, USB_TIMEOUT_MS)
        // Set 8N1
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0x9A, 0x2518, 0x00C3, null, 0, USB_TIMEOUT_MS)
        // Approximate CH340 baud divisor (12 MHz base clock)
        val factor = 1532620800L / baudRate.coerceAtLeast(300)
        var div = 3
        var f = factor
        while (f > 0xFFF0 && div > 0) {
            f = f shr 3
            div--
        }
        val a = (0x10000 - f).toInt() and 0xFFFF
        val val1 = ((a and 0xFF00) or 0x80 or div)
        val val2 = (a and 0xFF)
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0x9A, 0x1312, val1, null, 0, USB_TIMEOUT_MS)
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0x9A, 0x0F2C, val2, null, 0, USB_TIMEOUT_MS)
        // Assert DTR/RTS
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0xA4, 0x009F.inv() and 0xFF, 0, null, 0, USB_TIMEOUT_MS)
    }

    private fun initCp210x(baudRate: Int) {
        // Enable UART
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0x00, 1, 0, null, 0, USB_TIMEOUT_MS)
        // Set 8N1 (0x0800 = 8 data bits, 1 stop, no parity)
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0x03, 0x0800, 0, null, 0, USB_TIMEOUT_MS)
        // Set baud rate (4-byte LE payload)
        val baudBytes = byteArrayOf(
            (baudRate and 0xFF).toByte(),
            ((baudRate ushr 8) and 0xFF).toByte(),
            ((baudRate ushr 16) and 0xFF).toByte(),
            ((baudRate ushr 24) and 0xFF).toByte(),
        )
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0x1E, 0, 0, baudBytes, 4, USB_TIMEOUT_MS)
        // DTR/RTS on
        connection.controlTransfer(REQTYPE_HOST_TO_DEVICE_VENDOR, 0x07, 0x0303, 0, null, 0, USB_TIMEOUT_MS)
    }

    private fun initPl2303(baudRate: Int) {
        val lineCoding = byteArrayOf(
            (baudRate and 0xFF).toByte(),
            ((baudRate ushr 8) and 0xFF).toByte(),
            ((baudRate ushr 16) and 0xFF).toByte(),
            ((baudRate ushr 24) and 0xFF).toByte(),
            0, // 1 stop bit
            0, // no parity
            8, // 8 data bits
        )
        connection.controlTransfer(0x21, 0x20, 0, 0, lineCoding, 7, USB_TIMEOUT_MS)
        connection.controlTransfer(0x21, 0x22, 0x03, 0, null, 0, USB_TIMEOUT_MS)
    }

    private fun initCdcAcm(baudRate: Int) {
        initPl2303(baudRate) // Standard CDC-ACM SET_LINE_CODING (0x20) & SET_CONTROL_LINE_STATE (0x22)
    }

    companion object {
        private const val USB_TIMEOUT_MS = 1000
        private const val REQTYPE_HOST_TO_DEVICE_VENDOR = 0x40

        private const val FTDI_INDEX = 0
        private const val FTDI_SIO_RESET = 0x00
        private const val FTDI_RESET_SIO = 0
        private const val FTDI_RESET_PURGE_RX = 1
        private const val FTDI_RESET_PURGE_TX = 2
        private const val FTDI_SIO_MODEM_CTRL = 0x01
        private const val FTDI_SIO_SET_FLOW_CTRL = 0x02
        private const val FTDI_SIO_SET_BAUD_RATE = 0x03
        private const val FTDI_SIO_SET_DATA = 0x04
        private const val FTDI_SIO_SET_LATENCY_TIMER = 0x09

        private const val CP210X_SET_BREAK = 0x05

        private val SUB_INT_DIVISORS = intArrayOf(0, 3, 2, 4, 1, 5, 6, 7)

        fun detectChipFamily(device: UsbDevice): SerialChipFamily = when (device.vendorId) {
            0x0403 -> SerialChipFamily.FTDI
            0x1A86 -> SerialChipFamily.CH340
            0x10C4 -> SerialChipFamily.CP210X
            0x067B -> SerialChipFamily.PL2303
            else -> SerialChipFamily.GENERIC
        }

        /**
         * Computes FTDI 3 MHz base clock divisor matching FT232R/FT-X fractional baud rate spec.
         * For 10400 bps: 3_000_000 / 10400 = 288.46 -> exact 10400.0 bps within 0.04%!
         */
        fun computeFtdiBaudDivisor(baudRate: Int): Pair<Int, Int> {
            val baseClock = 3_000_000.0
            val divisor8 = ((baseClock / baudRate.coerceAtLeast(184)) * 8.0).roundToInt()
            val intPart = (divisor8 ushr 3) and 0x3FFF
            val fracCode = SUB_INT_DIVISORS[divisor8 and 0x07]
            val encoded = intPart or (fracCode shl 14)
            val value = encoded and 0xFFFF
            val index = ((encoded ushr 16) and 0xFFFF)
            return value to index
        }

        fun open(context: Context, device: UsbDevice): Result<UsbSerialDriver> {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
                ?: return Result.failure(IllegalStateException("UsbManager tidak tersedia"))
            if (!usbManager.hasPermission(device)) {
                return Result.failure(SecurityException("Izin USB OTG belum diberikan"))
            }
            val connection = usbManager.openDevice(device)
                ?: return Result.failure(IllegalStateException("Gagal membuka koneksi perangkat USB"))

            // Locate bulk IN & OUT endpoints (preferring last data interface for CDC-ACM)
            var chosenIface: UsbInterface? = null
            var inEp: UsbEndpoint? = null
            var outEp: UsbEndpoint? = null

            for (i in 0 until device.interfaceCount) {
                val iface = device.getInterface(i)
                var candidateIn: UsbEndpoint? = null
                var candidateOut: UsbEndpoint? = null
                for (j in 0 until iface.endpointCount) {
                    val ep = iface.getEndpoint(j)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.direction == UsbConstants.USB_DIR_IN) candidateIn = ep
                        else candidateOut = ep
                    }
                }
                if (candidateIn != null && candidateOut != null) {
                    chosenIface = iface
                    inEp = candidateIn
                    outEp = candidateOut
                    break
                }
            }

            if (chosenIface == null || inEp == null || outEp == null) {
                connection.close()
                return Result.failure(IllegalStateException("Endpoint serial bulk IN/OUT tidak ditemukan"))
            }

            if (!connection.claimInterface(chosenIface, true)) {
                connection.close()
                return Result.failure(IllegalStateException("Gagal mengklaim interface USB"))
            }

            return Result.success(
                UsbSerialDriver(
                    device = device,
                    chipFamily = detectChipFamily(device),
                    connection = connection,
                    usbInterface = chosenIface,
                    readEndpoint = inEp,
                    writeEndpoint = outEp,
                )
            )
        }
    }
}
