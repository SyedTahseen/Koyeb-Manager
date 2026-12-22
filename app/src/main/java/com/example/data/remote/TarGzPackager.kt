package com.example.data.remote

import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/**
 * Pure-Kotlin POSIX ustar `.tar.gz` builder for direct archive deployments to Koyeb.
 */
object TarGzPackager {
  fun packSingleFiles(files: Map<String, ByteArray>): ByteArray {
    val gzOut = ByteArrayOutputStream()
    GZIPOutputStream(gzOut).use { gz ->
      for ((rawName, content) in files) {
        val name = rawName.trimStart('/').take(100)
        val header = ByteArray(512)
        // Name (0..99)
        name.toByteArray(Charsets.UTF_8).copyInto(header, destinationOffset = 0, endIndex = minOf(name.length, 100))
        // File mode 0644 (100..107)
        writeOctal(header, 100, 8, 0b110_100_100L) // 0644
        // uid/gid 0
        writeOctal(header, 108, 8, 0L)
        writeOctal(header, 116, 8, 0L)
        // size (124..135)
        writeOctal(header, 124, 12, content.size.toLong())
        // mtime (136..147)
        writeOctal(header, 136, 12, System.currentTimeMillis() / 1000L)
        // checksum placeholder spaces (148..155)
        for (i in 148 until 156) header[i] = ' '.code.toByte()
        // typeflag '0' regular file (156)
        header[156] = '0'.code.toByte()
        // magic "ustar\0" (257..262) + version "00" (263..264)
        "ustar\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 257)
        "00".toByteArray(Charsets.US_ASCII).copyInto(header, 263)
        // compute checksum
        val checksum = header.sumOf { (it.toInt() and 0xFF) }.toLong()
        val chkStr = checksum.toString(8).padStart(6, '0')
        chkStr.toByteArray(Charsets.US_ASCII).copyInto(header, 148)
        header[154] = 0
        header[155] = ' '.code.toByte()

        gz.write(header)
        gz.write(content)
        val remainder = content.size % 512
        if (remainder != 0) {
          gz.write(ByteArray(512 - remainder))
        }
      }
      // End-of-archive: two 512-byte zero blocks
      gz.write(ByteArray(1024))
    }
    return gzOut.toByteArray()
  }

  private fun writeOctal(dest: ByteArray, offset: Int, length: Int, value: Long) {
    val formatted = value.toString(8).padStart(length - 1, '0').takeLast(length - 1)
    formatted.toByteArray(Charsets.US_ASCII).copyInto(dest, offset)
    dest[offset + length - 1] = 0
  }
}
