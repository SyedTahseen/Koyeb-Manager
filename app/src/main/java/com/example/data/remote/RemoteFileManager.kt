package com.example.data.remote

import android.util.Base64
import java.util.UUID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

data class RemoteFileEntry(
  val name: String,
  val fullPath: String,
  val isDirectory: Boolean,
  val isSymlink: Boolean,
  val permissions: String,
  val sizeBytes: Long,
  val modified: String,
  val symlinkTarget: String = "",
)

object RemoteFileManager {
  private const val CHUNK_RAW_BYTES = 12 * 1024

  fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

  fun normalizePath(path: String): String {
    val raw = path.trim().ifEmpty { "/" }
    val segments = mutableListOf<String>()
    for (part in raw.split("/")) {
      when (part) {
        "", "." -> Unit
        ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
        else -> segments.add(part)
      }
    }
    return if (segments.isEmpty()) "/" else "/" + segments.joinToString("/")
  }

  fun parentPath(path: String): String {
    val norm = normalizePath(path)
    if (norm == "/") return "/"
    val idx = norm.lastIndexOf('/')
    return if (idx <= 0) "/" else norm.substring(0, idx)
  }

  fun joinPath(dir: String, name: String): String {
    val cleanDir = normalizePath(dir)
    val cleanName = name.trim().trimStart('/')
    return if (cleanDir == "/") "/$cleanName" else "$cleanDir/$cleanName"
  }

  suspend fun listDirectory(
    token: String,
    instanceId: String,
    path: String,
  ): Result<List<RemoteFileEntry>> {
    val target = normalizePath(path)
    val quoted = shellQuote(target)
    val cmd =
      "ls -la --time-style=long-iso $quoted 2>/dev/null || ls -la $quoted"
    val res = shell(token, instanceId, cmd).getOrElse { return Result.failure(it) }
    if (res.exitCode != 0 && res.stdoutText.isBlank()) {
      return Result.failure(
        IllegalStateException(res.stderrText.ifBlank { "Unable to list $target (exit ${res.exitCode})" })
      )
    }
    return Result.success(parseLsOutput(res.stdoutText, target))
  }

  internal fun parseLsOutput(output: String, parentDir: String): List<RemoteFileEntry> {
    val entries = mutableListOf<RemoteFileEntry>()
    val lines = output.lineSequence()
    val longIsoRegex =
      Regex("""^([ldrwxstST\-+@.]{10,12})\s+\d+\s+(\S+)\s+(\S+)\s+(\d+)\s+(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2})\s+(.+)$""")
    val bsdRegex =
      Regex("""^([ldrwxstST\-+@.]{10,12})\s+\d+\s+(\S+)\s+(\S+)\s+(\d+)\s+([A-Z][a-z]{2}\s+\d{1,2}\s+(?:\d{2}:\d{2}|\d{4}))\s+(.+)$""")

    for (raw in lines) {
      val line = raw.trimEnd('\r').trim()
      if (line.isEmpty() || line.startsWith("total ")) continue
      val match = longIsoRegex.matchEntire(line) ?: bsdRegex.matchEntire(line) ?: continue
      val perms = match.groupValues[1]
      val size = match.groupValues[4].toLongOrNull() ?: 0L
      val modified = match.groupValues[5].replace(Regex("\\s+"), " ")
      val rawName = match.groupValues[6]

      val isSymlink = perms.startsWith("l")
      val isDir = perms.startsWith("d")
      val (name, target) =
        if (isSymlink && rawName.contains(" -> ")) {
          val split = rawName.split(" -> ", limit = 2)
          split[0] to split[1]
        } else {
          rawName to ""
        }
      if (name == "." || name == "..") continue

      entries.add(
        RemoteFileEntry(
          name = name,
          fullPath = joinPath(parentDir, name),
          isDirectory = isDir,
          isSymlink = isSymlink,
          permissions = perms,
          sizeBytes = size,
          modified = modified,
          symlinkTarget = target,
        )
      )
    }
    return entries.sortedWith(
      compareByDescending<RemoteFileEntry> { it.isDirectory }
        .thenBy { it.name.lowercase() }
    )
  }

  suspend fun readFileBytes(
    token: String,
    instanceId: String,
    path: String,
    maxBytes: Int = 512 * 1024,
  ): Result<ByteArray> {
    val target = normalizePath(path)
    val quoted = shellQuote(target)
    val cmd =
      "sz=\$(wc -c < $quoted 2>/dev/null || echo -1); " +
        "if [ \"\$sz\" -gt $maxBytes ]; then echo \"__TOO_LARGE__:\$sz\"; exit 2; fi; " +
        "base64 < $quoted"
    val res = shell(token, instanceId, cmd, timeoutSeconds = 30).getOrElse { return Result.failure(it) }
    val out = res.stdoutText.trim()
    if (out.startsWith("__TOO_LARGE__:")) {
      val size = out.removePrefix("__TOO_LARGE__:").trim()
      return Result.failure(IllegalStateException("File too large to open inline ($size bytes, max ${maxBytes / 1024} KB)."))
    }
    if (res.exitCode != 0) {
      return Result.failure(
        IllegalStateException(res.stderrText.ifBlank { "Cannot read file (exit ${res.exitCode})" })
      )
    }
    return runCatching {
      val cleanB64 = out.replace("\\s".toRegex(), "")
      if (cleanB64.isEmpty()) ByteArray(0) else Base64.decode(cleanB64, Base64.DEFAULT)
    }
  }

  /**
   * Uploads into a temporary file first, so a failed or interrupted transfer leaves the target
   * untouched. The final `cat` keeps the target's existing owner and permissions.
   */
  suspend fun writeFileBytes(
    token: String,
    instanceId: String,
    path: String,
    bytes: ByteArray,
  ): Result<Unit> {
    val target = shellQuote(normalizePath(path))
    val temp = shellQuote("/tmp/koyeb-upload-${UUID.randomUUID()}")
    runSimple(token, instanceId, ": > $temp").onFailure { return Result.failure(it) }
    try {
      for (offset in bytes.indices step CHUNK_RAW_BYTES) {
        val chunk = bytes.copyOfRange(offset, minOf(offset + CHUNK_RAW_BYTES, bytes.size))
        val b64 = Base64.encodeToString(chunk, Base64.NO_WRAP)
        runSimple(token, instanceId, "printf '%s' ${shellQuote(b64)} | base64 -d >> $temp", 30)
          .onFailure { return Result.failure(it) }
      }
      return runSimple(token, instanceId, "cat $temp > $target", 30)
    } finally {
      withContext(NonCancellable) { shell(token, instanceId, "rm -f $temp") }
    }
  }

  suspend fun createDirectory(token: String, instanceId: String, path: String): Result<Unit> =
    runSimple(token, instanceId, "mkdir -p ${shellQuote(normalizePath(path))}")

  suspend fun createEmptyFile(token: String, instanceId: String, path: String): Result<Unit> =
    runSimple(token, instanceId, "touch ${shellQuote(normalizePath(path))}")

  suspend fun deletePath(token: String, instanceId: String, path: String): Result<Unit> {
    val norm = normalizePath(path)
    if (norm == "/") {
      return Result.failure(IllegalArgumentException("Refusing to delete root directory '/'"))
    }
    return runSimple(token, instanceId, "rm -rf ${shellQuote(norm)}")
  }

  suspend fun renamePath(token: String, instanceId: String, fromPath: String, toPath: String): Result<Unit> =
    runSimple(
      token,
      instanceId,
      "mv ${shellQuote(normalizePath(fromPath))} ${shellQuote(normalizePath(toPath))}",
    )

  suspend fun chmodPath(token: String, instanceId: String, path: String, octalMode: String): Result<Unit> {
    val cleanMode = octalMode.trim()
    if (!Regex("^[0-7]{3,4}$").matches(cleanMode)) {
      return Result.failure(IllegalArgumentException("Permissions must be 3 or 4 octal digits (e.g. 755)"))
    }
    return runSimple(token, instanceId, "chmod $cleanMode ${shellQuote(normalizePath(path))}")
  }

  suspend fun statPath(token: String, instanceId: String, path: String): Result<String> {
    val q = shellQuote(normalizePath(path))
    val res =
      shell(token, instanceId, "stat $q 2>&1 || ls -ld $q").getOrElse { return Result.failure(it) }
    return Result.success(res.stdoutText.ifBlank { res.stderrText }.trim())
  }

  private suspend fun shell(
    token: String,
    instanceId: String,
    cmd: String,
    timeoutSeconds: Long = 25L,
  ): Result<ExecResult> {
    val res = KoyebExecClient.execOnce(token, instanceId, listOf("/bin/sh", "-c", cmd), timeoutSeconds)
    return res.errorMessage?.let { Result.failure(IllegalStateException(it)) } ?: Result.success(res)
  }

  private suspend fun runSimple(
    token: String,
    instanceId: String,
    cmd: String,
    timeoutSeconds: Long = 25L,
  ): Result<Unit> {
    val res = shell(token, instanceId, cmd, timeoutSeconds).getOrElse { return Result.failure(it) }
    return if (res.exitCode == 0) Result.success(Unit)
    else Result.failure(IllegalStateException(res.stderrText.ifBlank { "Operation failed (exit ${res.exitCode})" }))
  }

  fun formatFileSize(bytes: Long): String =
    when {
      bytes < 1024L -> "$bytes B"
      bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
      bytes < 1024L * 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
      else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}
