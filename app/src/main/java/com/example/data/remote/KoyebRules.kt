package com.example.data.remote

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun splitCommandLine(line: String): List<String> {
  val words = mutableListOf<String>()
  val word = StringBuilder()
  var quote: Char? = null
  var started = false
  for (c in line) {
    when {
      quote != null -> if (c == quote) quote = null else word.append(c)
      c == '"' || c == '\'' -> {
        quote = c
        started = true
      }
      c.isWhitespace() -> {
        if (started) words.add(word.toString())
        word.clear()
        started = false
      }
      else -> {
        word.append(c)
        started = true
      }
    }
  }
  if (started) words.add(word.toString())
  return words
}

fun normalizeRepository(input: String): String {
  val path =
    input.trim()
      .removePrefix("https://")
      .removePrefix("http://")
      .removeSuffix("/")
      .removeSuffix(".git")
  return if (path.count { it == '/' } == 1) "github.com/$path" else path
}

private const val DEFAULT_CPU_TARGET = """[{"average_cpu":{"value":80}}]"""

fun ScalingDto.withValidTargets(): ScalingDto =
  when {
    min == max -> copy(targets = null)
    max > 1 && (targets == null || targets?.json == "[]") -> copy(targets = RawJson(DEFAULT_CPU_TARGET))
    else -> this
  }

fun hoursAgoIso(hours: Int, now: Long = System.currentTimeMillis()): String =
  SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    .apply { timeZone = TimeZone.getTimeZone("UTC") }
    .format(Date(now - hours * 3_600_000L))

fun normalizeSubdomain(input: String, domainSuffix: String): String =
  input.trim()
    .lowercase(Locale.US)
    .removePrefix("https://")
    .removePrefix("http://")
    .substringBefore('/')
    .removeSuffix(".$domainSuffix")
