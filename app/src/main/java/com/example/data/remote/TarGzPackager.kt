package com.example.data.remote

import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

object TarGzPackager {
  fun packSingleFiles(files: Map<String, ByteArray>): ByteArray {
    val gzOut = ByteArrayOutputStream()
    GZIPOutputStream(gzOut).use { gz ->
      for ((rawName, content) in files) {
        val name = rawName.trimStart('/').toByteArray(Charsets.UTF_8)
        require(name.size <= 100) { "Archive entry name is longer than 100 bytes: $rawName" }
        val header = ByteArray(512)
        name.copyInto(header)
        writeOctal(header, 100, 8, 0b110_100_100L)
        writeOctal(header, 108, 8, 0L)
        writeOctal(header, 116, 8, 0L)
        writeOctal(header, 124, 12, content.size.toLong())
        writeOctal(header, 136, 12, System.currentTimeMillis() / 1000L)
        for (i in 148 until 156) header[i] = ' '.code.toByte()
        header[156] = '0'.code.toByte()
        "ustar\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 257)
        "00".toByteArray(Charsets.US_ASCII).copyInto(header, 263)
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
