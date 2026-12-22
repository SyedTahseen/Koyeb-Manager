package com.example.data.remote

import com.squareup.moshi.Moshi
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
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
}
