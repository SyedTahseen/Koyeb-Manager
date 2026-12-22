package com.example.data.remote

enum class HealthType {

  DEFAULT,
  TCP,
  HTTP,
}

data class PortConfig(
  val port: String = "8000",
  val protocol: String = "http",
  val public: Boolean = true,
  val path: String = "/",
  val proxy: Boolean = false,
)

data class ServiceOptions(
  val healthType: HealthType = HealthType.DEFAULT,
  val healthPort: String = "",
  val healthPath: String = "/",
  val gracePeriod: String = "",
  val interval: String = "",
  val timeout: String = "",
  val restartLimit: String = "",
  val tcpPorts: String = "",
  val volumeId: String = "",
  val volumePath: String = "/data",
  val registrySecret: String = "",
  val entrypoint: String = "",
  val command: String = "",
  val target: String = "",
  val workdir: String = "",
  val privileged: Boolean = false,
  val portList: List<PortConfig> = emptyList(),
) {
  fun tcpPortList(): List<Int>? {
    val parts = tcpPorts.split(',', ' ').filter { it.isNotBlank() }
    val ports = parts.mapNotNull { it.toIntOrNull()?.takeIf { p -> p in 1..65535 } }
    return if (ports.size == parts.size) ports.distinct() else null
  }

  fun inputError(): String? {
    if (healthType != HealthType.DEFAULT) {
      if (healthPort.toIntOrNull()?.takeIf { it in 1..65535 } == null) return "Health check needs a port from 1 to 65535"
      if (healthType == HealthType.HTTP && !healthPath.trim().startsWith("/")) return "Health check path must start with /"
      val numbers = listOf(gracePeriod, interval, timeout, restartLimit)
      if (numbers.any { it.isNotBlank() && it.toLongOrNull() == null }) return "Health check timings must be whole numbers"
    }
    if (healthType != HealthType.DEFAULT) {
      // Limits from Koyeb's health check docs. Blank keeps Koyeb's default.
      fun outside(text: String, range: LongRange) = text.toLongOrNull()?.let { it !in range } == true
      if (outside(gracePeriod, 5L..900L)) return "Grace period must be 5 to 900 seconds"
      if (outside(interval, 30L..300L)) return "Interval must be 30 to 300 seconds"
      if (outside(restartLimit, 1L..10L)) return "Restart limit must be 1 to 10"
    }
    if (portList.any { it.port.toIntOrNull()?.let { p -> p in 1..65535 } != true }) return "Each port must be 1 to 65535"
    if (portList.distinctBy { it.port }.size != portList.size) return "Each port can only be added once"
    val paths = portList.filter { it.public && it.protocol != "tcp" }.map { it.path.trim() }
    if (paths.any { !it.startsWith("/") }) return "Public path must start with /"
    if (paths.distinct().size != paths.size) return "Each public port needs its own path"
    if (tcpPortList() == null) return "TCP ports must be numbers from 1 to 65535, separated by commas"
    if (volumeId.isNotBlank() && !volumePath.trim().startsWith("/")) return "Volume mount path must start with /"
    return null
  }

  fun applyTo(definition: ServiceDefinitionDto, initial: ServiceOptions = ServiceOptions()): ServiceDefinitionDto {
    var result = definition

    val healthChanged =
      listOf(healthType, healthPort, healthPath, gracePeriod, interval, timeout, restartLimit) !=
        with(initial) {
          listOf(healthType, healthPort, healthPath, gracePeriod, interval, timeout, restartLimit)
        }
    if (healthChanged) {
      val old = definition.healthChecks.orEmpty()
      val previous = old.firstOrNull()
      val port = healthPort.toIntOrNull() ?: 0
      val check =
        if (healthType == HealthType.DEFAULT) null
        else
          HealthCheckDto(
            gracePeriod = gracePeriod.toLongOrNull(),
            interval = interval.toLongOrNull(),
            timeout = timeout.toLongOrNull(),
            restartLimit = restartLimit.toLongOrNull(),
            tcp = TcpCheckDto(port).takeIf { healthType == HealthType.TCP },
            http =
              if (healthType == HealthType.HTTP) {
                (previous?.http ?: HttpCheckDto()).copy(port = port, path = healthPath.trim())
              } else null,
          )
      result = result.copy(healthChecks = (listOfNotNull(check) + old.drop(1)).ifEmpty { null })
    }

    if (tcpPorts != initial.tcpPorts) {
      result = result.copy(proxyPorts = tcpPortList().orEmpty().map { ProxyPortDto(it) }.ifEmpty { null })
    }

    if (volumeId != initial.volumeId || volumePath != initial.volumePath) {
      val old = definition.volumes.orEmpty()
      val mount =
        if (volumeId.isBlank()) null
        else (old.firstOrNull { it.id == volumeId } ?: VolumeMountDto(id = volumeId)).copy(path = volumePath.trim())
      val others = old.drop(1).filter { it.id != volumeId }
      result = result.copy(volumes = (listOfNotNull(mount) + others).ifEmpty { null })
    }

    val docker = result.docker
    if (registrySecret != initial.registrySecret && docker != null) {
      result = result.copy(docker = docker.copy(imageRegistrySecret = registrySecret.ifBlank { null }))
    }
    result.git?.let { git ->
      val words = splitCommandLine(command)
      val entry = splitCommandLine(entrypoint)
      result = result.copy(
        git = git.copy(
          workdir = workdir.trim().ifEmpty { git.workdir },
          buildpack = git.buildpack?.let { if (privileged) it.copy(privileged = true) else it },
          docker = git.docker?.let {
            it.copy(
              entrypoint = if (entry.isEmpty()) it.entrypoint else RawJson(org.json.JSONArray(entry).toString()),
              command = words.firstOrNull() ?: it.command,
              args = words.drop(1).ifEmpty { it.args },
              target = target.trim().ifEmpty { it.target },
              privileged = if (privileged) true else it.privileged,
            )
          },
        )
      )
    }
    if (portList.isNotEmpty() && result.type == "WEB") {
      result = result.copy(
        ports = portList.map { PortDto(port = it.port.toIntOrNull() ?: 0, protocol = it.protocol) },
        routes = portList.filter { it.public && it.protocol != "tcp" }
          .map { RouteDto(port = it.port.toIntOrNull() ?: 0, path = it.path.trim()) }.ifEmpty { null },
        proxyPorts = portList.filter { it.proxy }.map { ProxyPortDto(it.port.toIntOrNull() ?: 0) }.ifEmpty { null },
      )
    }
    return result
  }

  companion object {
    fun from(definition: ServiceDefinitionDto): ServiceOptions {
      val check = definition.healthChecks?.firstOrNull()
      val volume = definition.volumes?.firstOrNull()
      val type =
        when {
          check?.http != null -> HealthType.HTTP
          check?.tcp != null -> HealthType.TCP
          else -> HealthType.DEFAULT
        }
      fun Long?.text() = this?.takeIf { it > 0 }?.toString().orEmpty()
      return ServiceOptions(
        healthType = type,
        healthPort = (check?.http?.port ?: check?.tcp?.port)?.toString().orEmpty(),
        healthPath = check?.http?.path?.ifBlank { null } ?: "/",
        gracePeriod = check?.gracePeriod.text(),
        interval = check?.interval.text(),
        timeout = check?.timeout.text(),
        restartLimit = check?.restartLimit.text(),
        tcpPorts = definition.proxyPorts.orEmpty().joinToString(", ") { it.port.toString() },
        volumeId = volume?.id.orEmpty(),
        volumePath = volume?.path?.ifBlank { null } ?: "/data",
        registrySecret = definition.docker?.imageRegistrySecret.orEmpty(),
      )
    }
  }
}

fun serviceRuleError(definition: ServiceDefinitionDto, volumes: List<VolumeDto>): String? {
  val web = definition.type.equals("WEB", true)
  if (!web && !definition.healthChecks.isNullOrEmpty()) return "Health checks are only for web services"
  if (!definition.proxyPorts.isNullOrEmpty()) {
    if (!web) return "Public TCP ports are only for web services"
    if (definition.scalings.any { it.min == 0 }) return "Public TCP ports do not work with scale-to-zero. Set Min Scale to 1"
  }
  if (definition.instanceTypes.firstOrNull()?.type == "free") {
    if (!web) return "The Free instance only runs web services"
    if (definition.regions != listOf("fra") && definition.regions != listOf("was")) {
      return "The Free instance needs exactly one region: FRA or WAS"
    }
    if (!definition.proxyPorts.isNullOrEmpty()) return "Public TCP ports do not work with the Free instance's scale-to-zero"
  }
  val mounts = definition.volumes.orEmpty()
  if (mounts.isNotEmpty()) {
    if (definition.scalings.any { it.min != 1 || it.max != 1 }) return "A volume needs Min and Max Scale set to 1"
    val type = definition.instanceTypes.firstOrNull()?.type.orEmpty()
    if (type == "free" || type.startsWith("eco-")) return "Volumes need a Standard or GPU instance, not $type"
    for (mount in mounts) {
      val volume = volumes.firstOrNull { it.id == mount.id } ?: continue
      if (definition.regions != listOf(volume.region)) {
        return "Volume ${volume.name} is in ${volume.region.uppercase()}. Select only that region"
      }
    }
  }
  return null
}
