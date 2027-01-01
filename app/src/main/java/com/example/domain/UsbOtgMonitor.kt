package com.example.domain

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import java.util.Locale

data class UsbProgrammerStatus(
    val isConnected: Boolean,
    val deviceName: String?,
    val vendorIdHex: String?,
    val productIdHex: String?,
    val chipHint: String?,
)

object UsbOtgMonitor {
    private val knownProgrammers = mapOf(
        0x1A86 to mapOf(
            0x5512 to "CH341A EEPROM Programmer",
            0x7523 to "CH340 USB-Serial / K-Line",
            0x5523 to "CH341 Serial Bridge",
        ),
        0x0403 to mapOf(
            0x6001 to "FTDI FT232R USB-Serial / K-Line",
            0x6015 to "FTDI FT-X Serial Bridge",
        ),
        0x10C4 to mapOf(
            0xEA60 to "CP2102 USB-UART Bridge",
        ),
        0x067B to mapOf(
            0x2303 to "PL2303 USB-Serial Adapter",
        ),
        0x04D8 to mapOf(
            0x000A to "Microchip USB-Serial / EZP",
        ),
    )

    fun checkConnectedDevices(context: Context): UsbProgrammerStatus {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            ?: return UsbProgrammerStatus(false, null, null, null, null)
        val devices: Collection<UsbDevice> = try {
            usbManager.deviceList?.values ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val first = devices.firstOrNull() ?: return UsbProgrammerStatus(
            isConnected = false,
            deviceName = null,
            vendorIdHex = null,
            productIdHex = null,
            chipHint = null,
        )
        val vidHex = String.format(Locale.US, "%04X", first.vendorId)
        val pidHex = String.format(Locale.US, "%04X", first.productId)
        val hint = knownProgrammers[first.vendorId]?.get(first.productId)
            ?: "Perangkat USB Host (VID:$vidHex PID:$pidHex)"
        val name = first.productName?.takeIf { it.isNotBlank() } ?: hint
        return UsbProgrammerStatus(
            isConnected = true,
            deviceName = name,
            vendorIdHex = vidHex,
            productIdHex = pidHex,
            chipHint = hint,
        )
    }
}
