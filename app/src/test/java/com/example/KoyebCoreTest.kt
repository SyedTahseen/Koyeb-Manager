package com.example

import com.example.data.remote.KoyebHttpClient
import com.example.data.remote.RemoteFileManager
import com.example.data.remote.ScalingDto
import com.example.data.remote.serviceRuleError
import com.example.data.remote.VolumeMountDto
import com.example.data.remote.VolumeDto
import com.example.data.remote.TcpCheckDto
import com.example.data.remote.ServiceOptions
import com.example.data.remote.ProxyPortDto
import com.example.data.remote.InstanceTypeScopeDto
import com.example.data.remote.HealthType
import com.example.data.remote.HealthCheckDto
import com.example.data.remote.RawJson
import com.example.data.remote.normalizeRepository
import com.example.data.remote.splitCommandLine
import com.example.data.remote.withValidTargets
import com.example.data.remote.ServiceDefinitionDto
import com.example.data.remote.TarGzPackager
import com.example.data.security.TokenCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KoyebCoreTest {

  @Test
  fun shellQuoteEscapesSingleQuotesSafely() {
    assertEquals("'hello world'", RemoteFileManager.shellQuote("hello world"))
    assertEquals("'it'\\''s safe; rm -rf /'", RemoteFileManager.shellQuote("it's safe; rm -rf /"))
  }

  @Test
  fun pathNormalizationHandlesDotSegments() {
    assertEquals("/", RemoteFileManager.normalizePath("/"))
    assertEquals("/", RemoteFileManager.normalizePath(""))
    assertEquals("/app/config", RemoteFileManager.normalizePath("/app/foo/../config/./"))
    assertEquals("/app", RemoteFileManager.parentPath("/app/config.json"))
    assertEquals("/", RemoteFileManager.parentPath("/app"))
    assertEquals("/etc/nginx/nginx.conf", RemoteFileManager.joinPath("/etc/nginx", "nginx.conf"))
  }

  @Test
  fun parseLsOutputSupportsIsoAndBusyBoxFormats() {
    val isoSample =
      """
      total 12
      drwxr-xr-x 2 root root 4096 2026-12-01 09:30 .
      drwxr-xr-x 1 root root 4096 2026-12-01 09:30 ..
      drwxr-xr-x 3 root root 4096 2026-12-01 09:35 src
      -rw-r--r-- 1 root root 1284 2026-12-01 10:15 package.json
      lrwxrwxrwx 1 root root   11 2026-12-01 09:30 latest -> src/app.js
      """.trimIndent()

    val entries = RemoteFileManager.parseLsOutput(isoSample, "/app")
    assertEquals(3, entries.size)
    assertTrue(entries[0].isDirectory)
    assertEquals("src", entries[0].name)
    assertEquals("/app/src", entries[0].fullPath)
    val pkg = entries.first { it.name == "package.json" }
    assertFalse(pkg.isDirectory)
    assertEquals(1284L, pkg.sizeBytes)
    val link = entries.first { it.name == "latest" }
    assertTrue(link.isSymlink)
    assertEquals("src/app.js", link.symlinkTarget)

    val bsdSample =
      """
      total 8
      -rwxr-xr-x 1 app app 512 Dec 21 08:00 start.sh
      """.trimIndent()
    val bsdEntries = RemoteFileManager.parseLsOutput(bsdSample, "/")
    assertEquals(1, bsdEntries.size)
    assertEquals("start.sh", bsdEntries[0].name)
    assertEquals(512L, bsdEntries[0].sizeBytes)
  }

  @Test
  fun tarGzPackagerProducesValidGzipHeader() {
    val archive =
      TarGzPackager.packSingleFiles(
        mapOf("server.js" to "console.log('ok')".toByteArray())
      )
    assertTrue(archive.size > 32)
    assertEquals(0x1F.toByte(), archive[0])
    assertEquals(0x8B.toByte(), archive[1])
  }

  @Test(expected = IllegalArgumentException::class)
  fun tarGzPackagerRejectsNamesOverHundredBytes() {
    TarGzPackager.packSingleFiles(mapOf("é".repeat(51) to ByteArray(0)))
  }

  @Test
  fun serviceDefinitionKeepsSettingsTheAppDoesNotEdit() {
    val adapter = KoyebHttpClient.moshi.adapter(ServiceDefinitionDto::class.java)
    val json =
      """{"name":"api","health_checks":[{"http":{"port":8000}}],"scalings":[{"min":1,"max":2,"targets":[{"requests_per_second":{"value":5}}]}]}"""
    val output = adapter.toJson(adapter.fromJson(json)!!.copy(name = "renamed"))
    assertTrue(output.contains(""""health_checks":[{"http":{"port":8000}}]"""))
    assertTrue(output.contains(""""targets":[{"requests_per_second":{"value":5}}]"""))
    assertFalse(output.contains("volumes"))
  }

  @Test
  fun tokenMaskHintRedactsMiddleSecret() {
    assertEquals("kyb_••••9999", TokenCipher.maskHint("kyb_1234567890_9999"))
    assertEquals("••••ab", TokenCipher.maskHint("1234ab"))
  }

  @Test
  fun commandLineKeepsQuotedArgumentsTogether() {
    assertEquals(listOf("/bin/sh", "-c", "node server.js"), splitCommandLine("/bin/sh -c 'node server.js'"))
    assertEquals(emptyList<String>(), splitCommandLine("   "))
  }

  @Test
  fun repositoryIsNormalizedForKoyeb() {
    assertEquals("github.com/me/app", normalizeRepository("https://github.com/me/app.git"))
    assertEquals("github.com/me/app", normalizeRepository("me/app"))
  }

  @Test
  fun scalingTargetsMatchTheRange() {
    assertEquals(null, ScalingDto(min = 2, max = 2, targets = RawJson("[{}]")).withValidTargets().targets)
    assertTrue(ScalingDto(min = 1, max = 3).withValidTargets().targets!!.json.contains("average_cpu"))
    assertEquals(null, ScalingDto(min = 0, max = 1).withValidTargets().targets)
  }

  private val web =
    ServiceDefinitionDto(
      type = "WEB",
      regions = listOf("fra"),
      scalings = listOf(ScalingDto(min = 1, max = 1)),
      instanceTypes = listOf(InstanceTypeScopeDto("nano")),
    )

  @Test
  fun serviceOptionsAreWrittenAndReadBack() {
    val options =
      ServiceOptions(healthType = HealthType.HTTP, healthPort = "8000", healthPath = "/health", tcpPorts = "5432, 22")
    val result = options.applyTo(web)
    assertEquals("/health", result.healthChecks!!.single().http!!.path)
    assertEquals(listOf(5432, 22), result.proxyPorts!!.map { it.port })
    assertEquals(options, ServiceOptions.from(result))
  }

  @Test
  fun unchangedSettingsSurviveAnEdit() {
    val existing = web.copy(healthChecks = listOf(HealthCheckDto(grpc = RawJson("{}")), HealthCheckDto(tcp = TcpCheckDto(9000))))
    val initial = ServiceOptions.from(existing)
    assertEquals(existing.healthChecks, initial.copy(tcpPorts = "22").applyTo(existing, initial).healthChecks)
  }

  @Test
  fun invalidOptionsAreRejected() {
    assertTrue(ServiceOptions(tcpPorts = "abc").inputError() != null)
    assertTrue(ServiceOptions(healthType = HealthType.TCP).inputError() != null)
    val disk = VolumeDto(id = "v", name = "data", region = "was")
    val mounted = web.copy(volumes = listOf(VolumeMountDto("v", "/data")))
    assertTrue(serviceRuleError(mounted, listOf(disk))!!.contains("WAS"))
    assertEquals(null, serviceRuleError(mounted.copy(regions = listOf("was")), listOf(disk)))
    val sleeping = web.copy(proxyPorts = listOf(ProxyPortDto(22)), scalings = listOf(ScalingDto(min = 0, max = 1)))
    assertTrue(serviceRuleError(sleeping, emptyList()) != null)
  }
}
