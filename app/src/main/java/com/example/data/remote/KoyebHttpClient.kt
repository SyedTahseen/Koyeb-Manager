package com.example.data.remote

import com.squareup.moshi.Moshi
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

object KoyebHttpClient {
  const val BASE_URL = "https://app.koyeb.com/"
  const val WS_EXEC_URL = "wss://app.koyeb.com/v1/streams/instances/exec"

  val moshi: Moshi = Moshi.Builder().add(RawJsonAdapter).build()

  val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .writeTimeout(45, TimeUnit.SECONDS)
      .build()

  val streamingOkHttpClient: OkHttpClient =
    okHttpClient
      .newBuilder()
      .readTimeout(0, TimeUnit.MILLISECONDS)
      .pingInterval(20, TimeUnit.SECONDS)
      .build()

  val apiService: KoyebApiService =
    Retrofit.Builder()
      .baseUrl(BASE_URL)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(KoyebApiService::class.java)

  fun bearer(token: String): String = "Bearer ${token.trim()}"

  suspend fun uploadArchiveBytes(
    uploadUrl: String,
    bytes: ByteArray,
    uploadHeaders: Map<String, String> = emptyMap(),
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val parsed = uploadUrl.toHttpUrlOrNull()
          ?: error("Invalid upload URL returned by Koyeb")
        require(parsed.isHttps) { "Archive upload URL must use HTTPS" }
        val request =
          Request.Builder()
            .url(parsed)
            .put(bytes.toRequestBody("application/octet-stream".toMediaType()))
            // The signed storage URL requires this header; Koyeb's CLI sends the same one.
            .header("x-goog-content-length-range", "${bytes.size},${bytes.size}")
            .apply { uploadHeaders.forEach { (name, value) -> header(name, value) } }
            .build()
        okHttpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            error("Archive upload failed (HTTP ${response.code})")
          }
        }
      }
    }
}
