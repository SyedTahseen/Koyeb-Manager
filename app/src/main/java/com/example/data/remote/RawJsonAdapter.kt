package com.example.data.remote

import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonQualifier
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson

/**
 * Marks a JSON value the app never edits. It is kept verbatim so that updating a service
 * definition does not erase settings such as health checks, volumes or autoscaling targets.
 */
@Retention(AnnotationRetention.RUNTIME)
@JsonQualifier
annotation class RawJson

object RawJsonAdapter {
  @FromJson
  @RawJson
  fun fromJson(reader: JsonReader): String? =
    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull()
    else reader.nextSource().use { it.readUtf8() }

  @ToJson
  fun toJson(writer: JsonWriter, @RawJson value: String?) {
    if (value == null) writer.nullValue() else writer.valueSink().use { it.writeUtf8(value) }
  }
}
