package dev.supersudoku.core

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The Penpa decoder is an untrusted-input boundary; it must not inflate without a bound. */
class PenpaBombTest {
    @Test
    fun oversizedDecompressedPayloadIsRejected() {
        val raw = ByteArray(17 * 1024 * 1024) // > the 16 MiB decoder cap
        val deflater = Deflater(Deflater.BEST_SPEED, true)
        deflater.setInput(raw)
        deflater.finish()
        val compressed = ByteArrayOutputStream()
        val buf = ByteArray(65536)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            compressed.write(buf, 0, n)
        }
        deflater.end()
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(compressed.toByteArray())
        val e = assertFailsWith<PenpaImportError> {
            PenpaImport.decodeUrl("https://example.invalid/#m=solve&p=$payload")
        }
        assertTrue(e.message!!.contains("large", ignoreCase = true), e.message!!)
    }
}
