package dev.pankajkhannade.nexus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** The Gemma download: resumable, checksum-verified, and a bad file never becomes the model. */
class ModelDownloadTest {
    @get:Rule val tmp = TemporaryFolder()

    private val bytes = ByteArray(300_000) { (it * 31 % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val part get() = tmp.root.resolve("models/gemma.task.part")
    private val target get() = tmp.root.resolve("models/gemma.task")

    /** A server that honours Range; it can drop the connection after [cutAt] bytes. */
    private fun server(cutAt: Int = Int.MAX_VALUE, honoursRange: Boolean = true, data: ByteArray = bytes): (Long) -> Pair<InputStream, Boolean> = { offset ->
        val start = if (honoursRange) offset.toInt() else 0
        val stream = object : InputStream() {
            var pos = start
            override fun read(): Int {
                if (pos >= data.size) return -1
                if (pos >= cutAt) throw IOException("connection dropped")
                return data[pos++].toInt() and 0xff
            }
        }
        stream to honoursRange
    }

    @Test fun fullDownloadIsVerifiedAndRenamed() {
        val progress = mutableListOf<Int>()
        assertEquals(DownloadResult.DONE, downloadModel(part, target, sha, bytes.size.toLong(), server(), progress::add))
        assertTrue(target.readBytes().contentEquals(bytes))
        assertFalse(part.exists())
        assertEquals(100, progress.last())
        assertEquals(sha, sha256Hex(target))
    }

    @Test fun droppedConnectionResumesFromWhereItStopped() {
        assertEquals(DownloadResult.RETRY, downloadModel(part, target, sha, bytes.size.toLong(), server(cutAt = 120_000)))
        assertTrue(part.length() in 1..120_000)
        val offsets = mutableListOf<Long>()
        val resume: (Long) -> Pair<InputStream, Boolean> = { offsets += it; server()(it) }
        assertEquals(DownloadResult.DONE, downloadModel(part, target, sha, bytes.size.toLong(), resume))
        assertTrue(offsets.single() > 0)
        assertTrue(target.readBytes().contentEquals(bytes))
    }

    @Test fun serverThatIgnoresRangeStartsTheFileAgain() {
        downloadModel(part, target, sha, bytes.size.toLong(), server(cutAt = 50_000))
        assertEquals(DownloadResult.DONE, downloadModel(part, target, sha, bytes.size.toLong(), server(honoursRange = false)))
        assertTrue(target.readBytes().contentEquals(bytes))
    }

    @Test fun wrongFileIsDeletedAndNeverUsed() {
        val tampered = bytes.copyOf().also { it[1000] = 7; it[1001] = 7 }
        assertEquals(DownloadResult.BAD_CHECKSUM, downloadModel(part, target, sha, bytes.size.toLong(), server(data = tampered)))
        assertFalse(part.exists())
        assertFalse(target.exists())
    }

    @Test fun shortFileIsRetriedNotChecked() {
        val short = bytes.copyOf(1000)
        assertEquals(DownloadResult.RETRY, downloadModel(part, target, sha, bytes.size.toLong(), { ByteArrayInputStream(short) to true }))
        assertFalse(target.exists())
    }
}
