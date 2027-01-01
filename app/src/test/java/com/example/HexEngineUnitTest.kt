package com.example

import com.example.domain.ConversionMode
import com.example.domain.HexEngine
import com.example.domain.HondaEcmCatalog
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HexEngineUnitTest {
    @Test
    fun `test big endian conversion to 9-digit smart key id`() {
        val bytes = HexEngine.parseHexString("04 7A 4B 00")!!
        val res = HexEngine.convertBytes(bytes, ConversionMode.BIG_ENDIAN)
        assertTrue(res.isValidNineDigit)
        assertEquals("075123456", res.idDigits)
        assertEquals("075 - 123 - 456", res.groupedId)
    }

    @Test
    fun `test reverse id to all hex representations`() {
        val results = HexEngine.idToAllHexRepresentations("075123456")
        assertNotNull(results)
        val be = results!!.first { it.mode == ConversionMode.BIG_ENDIAN }
        val le = results.first { it.mode == ConversionMode.LITTLE_ENDIAN }
        val ws = results.first { it.mode == ConversionMode.WORD_SWAP }
        assertEquals("04 7A 4B 00", be.hexBytes)
        assertEquals("00 4B 7A 04", le.hexBytes)
        assertEquals("7A 04 00 4B", ws.hexBytes)
    }

    @Test
    fun `test intel hex encode and decode round trip`() {
        val original = ByteArray(256) { ((it * 37) and 0xFF).toByte() }
        val encoded = HexEngine.encodeIntelHex(original)
        val decoded = HexEngine.parseIntelHex(encoded)
        assertNotNull(decoded)
        assertArrayEquals(original, decoded)
    }

    @Test
    fun `test practice dump scan finds smart key id`() {
        val varioProfile = HondaEcmCatalog.findById("vario150_k59")
        val dump = HexEngine.generatePracticeDump(varioProfile)
        val candidates = HexEngine.scanSmartKeyCandidates(dump, varioProfile)
        assertTrue(candidates.any { it.formattedId == "075123456" })
    }

    @Test
    fun `test word swap profile practice dump scan`() {
        val pcxProfile = HondaEcmCatalog.findById("pcx150_k97")
        val dump = HexEngine.generatePracticeDump(pcxProfile)
        val candidates = HexEngine.scanSmartKeyCandidates(dump, pcxProfile)
        assertTrue(candidates.any { it.formattedId == "075123456" && it.mode == ConversionMode.WORD_SWAP })
    }
}
