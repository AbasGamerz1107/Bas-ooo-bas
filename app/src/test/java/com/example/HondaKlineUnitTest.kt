package com.example

import com.example.domain.HexEngine
import com.example.domain.HondaKlineProtocol
import com.example.domain.KlineProtocolMode
import com.example.domain.UsbSerialDriver
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HondaKlineUnitTest {
    @Test
    fun `test ftdi 10400 bps divisor accuracy`() {
        val (value, index) = UsbSerialDriver.computeFtdiBaudDivisor(10400)
        assertEquals(0x4120, value)
        assertEquals(0, index)
    }

    @Test
    fun `test honda wakeup and diag init frames`() {
        assertEquals("FE 04 72 8C", HexEngine.bytesToHex(HondaKlineProtocol.buildWakeupFrame()))
        assertEquals("72 05 00 F0 99", HexEngine.bytesToHex(HondaKlineProtocol.buildDiagInitFrame()))
    }

    @Test
    fun `test honda 72 table read frame and echo stripping`() {
        val tx = HondaKlineProtocol.buildHondaTableReadFrame(tableId = 0x00, offset = 0x40, length = 0x10)
        assertTrue(HondaKlineProtocol.verifyHondaChecksum(tx))
        assertEquals("72 07 72 00 40 10 C5", HexEngine.bytesToHex(tx))

        val simulatedRxReply = byteArrayOf(0x02, 0x0A, 0x72, 0x00, 0x40, 0x04, 0x7A, 0x4B, 0x00)
        val replyWithCs = simulatedRxReply + HondaKlineProtocol.hondaChecksum(simulatedRxReply)
        val rawBus = tx + replyWithCs
        val cleaned = HondaKlineProtocol.stripEcho(tx, rawBus)
        val payload = HondaKlineProtocol.extractPayload(cleaned, KlineProtocolMode.HONDA_72_TABLE)
        assertNotNull(payload)
        assertArrayEquals(byteArrayOf(0x04, 0x7A, 0x4B, 0x00), payload)
    }

    @Test
    fun `test kwp2000 read memory frame and response extraction`() {
        val tx = HondaKlineProtocol.buildKwpReadMemoryFrame(address = 0x0040, length = 0x04)
        assertTrue(HondaKlineProtocol.verifyKwpChecksum(tx))

        val replyBody = byteArrayOf(0x84.toByte(), 0xF1.toByte(), 0x10, 0x63, 0x04, 0x7A, 0x4B, 0x00)
        val replyWithCs = replyBody + HondaKlineProtocol.kwpChecksum(replyBody)
        val payload = HondaKlineProtocol.extractPayload(replyWithCs, KlineProtocolMode.KWP2000_READ_MEM)
        assertNotNull(payload)
        assertArrayEquals(byteArrayOf(0x04, 0x7A, 0x4B, 0x00), payload)
    }
}
