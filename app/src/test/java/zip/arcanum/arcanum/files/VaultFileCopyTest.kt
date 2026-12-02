package zip.arcanum.arcanum.files

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import zip.arcanum.crypto.VeraCryptEngine

/**
 * A move to another vault deletes the original on this function's word, so every case here
 * is one where "true" would have cost a file.
 */
class VaultFileCopyTest {

    private val chunk = 8
    private fun bytes(n: Int) = ByteArray(n) { (it * 7 + 3).toByte() }

    /** Where the copy lands; null until something creates it. */
    private var dest: ByteArray? = null

    private fun copy(
        source: ByteArray,
        size: Long = source.size.toLong(),
        read: (Long, Int) -> ByteArray? = { off, len ->
            source.copyOfRange(off.toInt().coerceAtMost(source.size), (off.toInt() + len).coerceAtMost(source.size))
        },
        write: (ByteArray, Long) -> Int = { c, off ->
            dest = (dest ?: ByteArray(0)).copyOf(off.toInt()) + c
            VeraCryptEngine.ERR_OK
        }
    ) = VaultFileCopy.copy(
        size, chunk,
        createEmpty = { dest = ByteArray(0); VeraCryptEngine.ERR_OK },
        read = read, write = write
    )

    @Test
    fun wholeFilesOfEverySizeRoundAChunk() {
        for (n in intArrayOf(1, 7, 8, 9, 16, 17, 100)) {
            dest = null
            assertTrue("size $n", copy(bytes(n)))
            assertArrayEquals("size $n", bytes(n), dest)
        }
    }

    /** nativeReadFile answers an empty array, not null, when the file will not open. */
    @Test
    fun aFileThatWillNotOpenIsNotACopy() {
        assertFalse(copy(bytes(20), read = { _, _ -> ByteArray(0) }))
    }

    @Test
    fun aReadThatDriesUpHalfwayIsNotACopy() {
        val src = bytes(20)
        assertFalse(copy(src, read = { off, len -> if (off >= 8) ByteArray(0) else src.copyOfRange(0, len) }))
    }

    @Test
    fun aShortReadInTheMiddleIsCarriedOnFrom() {
        val src = bytes(20)
        assertTrue(copy(src, read = { off, len ->
            src.copyOfRange(off.toInt(), (off.toInt() + minOf(len, 5)).coerceAtMost(src.size))
        }))
        assertArrayEquals(src, dest)
    }

    /** The gallery's index said 10 bytes; another app has since made it 30. */
    @Test
    fun aSizeSmallerThanTheFileIsNotACopy() {
        assertFalse(copy(bytes(30), size = 10))
        assertFalse(copy(bytes(30), size = 8))   // a whole chunk: nothing read past it by chance
        assertFalse(copy(bytes(30), size = 0))
    }

    @Test
    fun aSizeLargerThanTheFileIsNotACopy() {
        assertFalse(copy(bytes(10), size = 30))
    }

    @Test
    fun aFailedReadOrWriteIsNotACopy() {
        assertFalse(copy(bytes(20), read = { _, _ -> null }))
        assertFalse(copy(bytes(20), write = { _, off -> if (off == 0L) VeraCryptEngine.ERR_OK else VeraCryptEngine.ERR_NO_SPACE }))
    }

    @Test
    fun anEmptyFileIsMadeNotSkipped() {
        assertNull(dest)
        assertTrue(copy(ByteArray(0)))
        assertArrayEquals(ByteArray(0), dest)
    }
}
