package zip.arcanum.arcanum.files

import zip.arcanum.crypto.VeraCryptEngine

/**
 * Copies one file from a vault to a vault and answers whether ALL of it arrived. A move
 * deletes the original on that answer, so anything short of every byte is a no.
 */
internal object VaultFileCopy {

    const val CHUNK = 1 * 1024 * 1024

    /**
     * [size] is the file's size as the vault gives it now. [read] answers an empty array, not
     * null, for a file that will not open as well as for the end of one, so an empty read
     * before [size] is reached is a failure and never the end: taking it for the end is how a
     * move could delete a file it had not copied. A size that turns out too small is a failure
     * too, or the rest of the file would go with the original.
     *
     * An empty file has no bytes to write it into being, so [createEmpty] makes it.
     */
    fun copy(
        size: Long,
        chunkSize: Int = CHUNK,
        onBytes: (Long) -> Unit = {},
        createEmpty: () -> Int,
        read: (offset: Long, length: Int) -> ByteArray?,
        write: (chunk: ByteArray, offset: Long) -> Int
    ): Boolean {
        if (size == 0L && createEmpty() != VeraCryptEngine.ERR_OK) return false
        var offset = 0L
        while (offset < size) {
            val chunk = read(offset, chunkSize) ?: return false
            if (chunk.isEmpty()) return false
            if (write(chunk, offset) != VeraCryptEngine.ERR_OK) return false
            offset += chunk.size
            onBytes(offset)
        }
        return offset == size && read(size, 1)?.isNotEmpty() != true
    }
}
