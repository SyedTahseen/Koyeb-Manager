package com.example.data.remote

import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson

data class RawJson(val json: String)

object RawJsonAdapter {
  @FromJson
  fun fromJson(reader: JsonReader): RawJson? =
    if (reader.peek() == JsonReader.Token.NULL) reader.nextNull()
    else RawJson(reader.nextSource().use { it.readUtf8() })

  @ToJson
  fun toJson(writer: JsonWriter, value: RawJson?) {
    if (value == null) writer.nullValue() else writer.valueSink().use { it.writeUtf8(value.json) }
  }
}
