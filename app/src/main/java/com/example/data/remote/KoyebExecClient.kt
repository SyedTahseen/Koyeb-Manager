package com.example.data.remote

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

data class ExecResult(
  val stdout: ByteArray = ByteArray(0),
  val stderr: ByteArray = ByteArray(0),
  val exitCode: Int = 0,
  val errorMessage: String? = null,
) {
  val stdoutText: String get() = String(stdout, Charsets.UTF_8)
  val stderrText: String get() = String(stderr, Charsets.UTF_8)
  val isSuccess: Boolean get() = errorMessage == null && exitCode == 0
}

sealed interface TerminalEvent {
  data object Connecting : TerminalEvent
  data object Connected : TerminalEvent
  data class Stdout(val text: String) : TerminalEvent
  data class Stderr(val text: String) : TerminalEvent
  data class Exited(val code: Int) : TerminalEvent
  data class Error(val message: String) : TerminalEvent
  data object Closed : TerminalEvent
}

/**
 * Interactive and one-shot command execution client over Koyeb's
 * wss://app.koyeb.com/v1/streams/instances/exec WebSocket gateway.
 */
object KoyebExecClient {

  class ExecSession internal constructor(
    private val webSocket: WebSocket,
    private val instanceId: String,
    private val closedFlag: AtomicBoolean,
  ) {
    fun sendInput(text: String): Boolean {
      if (closedFlag.get()) return false
      return sendRawBytes(text.toByteArray(Charsets.UTF_8))
    }

    fun sendInterrupt(): Boolean {
      if (closedFlag.get()) return false
      return sendRawBytes(byteArrayOf(0x03))
    }

    fun sendRawBytes(bytes: ByteArray): Boolean {
      if (closedFlag.get()) return false
      val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
      val payload =
        JSONObject().apply {
          put("id", instanceId)
          put("id_type", "INSTANCE_ID")
          put(
            "body",
            JSONObject().apply {
              put("stdin", JSONObject().put("data", encoded))
            },
          )
        }
      return webSocket.send(payload.toString())
    }

    fun resize(cols: Int, rows: Int): Boolean {
      if (closedFlag.get()) return false
      val payload =
        JSONObject().apply {
          put("id", instanceId)
          put("id_type", "INSTANCE_ID")
          put(
            "body",
            JSONObject().apply {
              put(
                "tty_size",
                JSONObject().apply {
                  put("width", cols.coerceIn(20, 300))
                  put("height", rows.coerceIn(10, 150))
                },
              )
            },
          )
        }
      return webSocket.send(payload.toString())
    }

    fun close() {
      if (closedFlag.compareAndSet(false, true)) {
        runCatching { webSocket.close(1000, "User closed session") }
      }
    }
  }

  private fun buildRequest(token: String): Request {
    val cleanToken = token.trim()
    return Request.Builder()
      .url(KoyebHttpClient.WS_EXEC_URL)
      .header("Authorization", "Bearer $cleanToken")
      .header("Sec-WebSocket-Protocol", "Bearer, $cleanToken")
      .build()
  }

  private fun buildStartFrame(
    instanceId: String,
    command: List<String>,
    tty: Boolean,
    cols: Int = 100,
    rows: Int = 36,
  ): String {
    val body =
      JSONObject().apply {
        put("command", JSONArray(command))
        if (tty) {
          put(
            "tty_size",
            JSONObject().apply {
              put("width", cols)
              put("height", rows)
            },
          )
        }
      }
    return JSONObject()
      .apply {
        put("id", instanceId)
        put("id_type", "INSTANCE_ID")
        put("body", body)
      }
      .toString()
  }

  /**
   * Executes a single command non-interactively on a Koyeb instance and captures raw stdout/stderr.
   */
  suspend fun execOnce(
    token: String,
    instanceId: String,
    command: List<String>,
    timeoutSeconds: Long = 25L,
  ): ExecResult =
    withContext(Dispatchers.IO) {
      val stdoutStream = ByteArrayOutputStream()
      val stderrStream = ByteArrayOutputStream()
      val latch = CountDownLatch(1)
      var exitCode = 0
      var errorMessage: String? = null
      var wsRef: WebSocket? = null

      val listener =
        object : WebSocketListener() {
          override fun onOpen(webSocket: WebSocket, response: Response) {
            wsRef = webSocket
            webSocket.send(buildStartFrame(instanceId, command, tty = false))
          }

          override fun onMessage(webSocket: WebSocket, text: String) {
            runCatching {
              val root = JSONObject(text)
              val errorObj = root.optJSONObject("error")
              if (errorObj != null) {
                errorMessage = errorObj.optString("message", "Exec failed")
                latch.countDown()
                return
              }
              val result = root.optJSONObject("result") ?: root
              result.optJSONObject("stdout")?.optString("data")?.takeIf { it.isNotEmpty() }?.let { b64 ->
                stdoutStream.write(Base64.decode(b64, Base64.DEFAULT))
              }
              result.optJSONObject("stderr")?.optString("data")?.takeIf { it.isNotEmpty() }?.let { b64 ->
                stderrStream.write(Base64.decode(b64, Base64.DEFAULT))
              }
              if (result.optBoolean("exited", false)) {
                exitCode = result.optInt("exit_code", 0)
                latch.countDown()
              }
            }.onFailure { err ->
              errorMessage = err.message ?: "Failed to decode exec response"
              latch.countDown()
            }
          }

          override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val codeHint = response?.code?.let { " (HTTP $it)" } ?: ""
            errorMessage = (t.message ?: "WebSocket exec connection failed") + codeHint
            latch.countDown()
          }

          override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (code != 1000 && errorMessage == null && stdoutStream.size() == 0 && stderrStream.size() == 0) {
              errorMessage = reason.ifBlank { "Connection closed (code $code)" }
            }
            latch.countDown()
          }
        }

      val ws = KoyebHttpClient.streamingOkHttpClient.newWebSocket(buildRequest(token), listener)
      wsRef = ws
      val completed = latch.await(timeoutSeconds, TimeUnit.SECONDS)
      if (!completed && errorMessage == null) {
        errorMessage = "Command timed out after ${timeoutSeconds}s"
      }
      runCatching { wsRef?.close(1000, "done") }

      ExecResult(
        stdout = stdoutStream.toByteArray(),
        stderr = stderrStream.toByteArray(),
        exitCode = exitCode,
        errorMessage = errorMessage,
      )
    }

  /**
   * Opens an interactive shell session over WebSocket and delivers events via a Flow.
   */
  fun openInteractiveSession(
    token: String,
    instanceId: String,
    shellCommand: List<String> = listOf("/bin/sh"),
    onSessionReady: (ExecSession) -> Unit,
  ): Flow<TerminalEvent> =
    callbackFlow {
      trySend(TerminalEvent.Connecting)
      val closedFlag = AtomicBoolean(false)
      val listener =
        object : WebSocketListener() {
          override fun onOpen(webSocket: WebSocket, response: Response) {
            val session = ExecSession(webSocket, instanceId, closedFlag)
            onSessionReady(session)
            webSocket.send(buildStartFrame(instanceId, shellCommand, tty = true))
            trySend(TerminalEvent.Connected)
          }

          override fun onMessage(webSocket: WebSocket, text: String) {
            runCatching {
              val root = JSONObject(text)
              val errorObj = root.optJSONObject("error")
              if (errorObj != null) {
                trySend(TerminalEvent.Error(errorObj.optString("message", "Exec error")))
                return
              }
              val result = root.optJSONObject("result") ?: root
              result.optJSONObject("stdout")?.optString("data")?.takeIf { it.isNotEmpty() }?.let { b64 ->
                val decoded = String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                trySend(TerminalEvent.Stdout(stripAnsiControls(decoded)))
              }
              result.optJSONObject("stderr")?.optString("data")?.takeIf { it.isNotEmpty() }?.let { b64 ->
                val decoded = String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                trySend(TerminalEvent.Stderr(stripAnsiControls(decoded)))
              }
              if (result.optBoolean("exited", false)) {
                trySend(TerminalEvent.Exited(result.optInt("exit_code", 0)))
                closedFlag.set(true)
                close()
              }
            }
          }

          override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val codeHint = response?.code?.let { " (HTTP $it)" } ?: ""
            trySend(TerminalEvent.Error((t.message ?: "Shell connection failed") + codeHint))
            closedFlag.set(true)
            close()
          }

          override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            trySend(TerminalEvent.Closed)
            closedFlag.set(true)
            close()
          }
        }

      val ws = KoyebHttpClient.streamingOkHttpClient.newWebSocket(buildRequest(token), listener)

      awaitClose {
        if (closedFlag.compareAndSet(false, true)) {
          runCatching { ws.close(1000, "Session disposed") }
        }
      }
    }.flowOn(Dispatchers.IO)

  private val ansiRegex = Regex("""\u001B\[[0-9;?]*[ -/]*[@-~]""")

  internal fun stripAnsiControls(raw: String): String = raw.replace(ansiRegex, "").replace("\r\n", "\n")
}
