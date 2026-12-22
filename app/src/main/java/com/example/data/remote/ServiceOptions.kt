package com.example.data.remote

enum class HealthType {
  /** Keep what Koyeb does on its own, or whatever is already configured and not editable here. */
  DEFAULT,
  TCP,
  HTTP,
}

/** The optional service settings, as typed into the form. */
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
) {
  fun tcpPortList(): List<Int>? {
    val parts = tcpPorts.split(',', ' ').filter { it.isNotBlank() }
    val ports = parts.mapNotNull { it.toIntOrNull()?.takeIf { p -> p in 1..65535 } }
    return if (ports.size == parts.size) ports.distinct() else null
  }

  /** A problem with what was typed, or null. */
  fun inputError(): String? {
    if (healthType != HealthType.DEFAULT) {
      if (healthPort.toIntOrNull()?.takeIf { it in 1..65535 } == null) return "Health check needs a port from 1 to 65535"
      if (healthType == HealthType.HTTP && !healthPath.trim().startsWith("/")) return "Health check path must start with /"
      val numbers = listOf(gracePeriod, interval, timeout, restartLimit)
      if (numbers.any { it.isNotBlank() && it.toLongOrNull() == null }) return "Health check timings must be whole numbers"
    }
    if (tcpPortList() == null) return "TCP ports must be numbers from 1 to 65535, separated by commas"
    if (volumeId.isNotBlank() && !volumePath.trim().startsWith("/")) return "Volume mount path must start with /"
    return null
  }

  /**
   * Writes these settings into [definition]. Only the parts that differ from [initial] are touched,
   * so settings this form cannot show (gRPC checks, extra checks, headers) survive an edit.
   */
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

/** Rules Koyeb documents for these settings, checked before anything is created. */
fun serviceRuleError(definition: ServiceDefinitionDto, volumes: List<VolumeDto>): String? {
  val web = definition.type.equals("WEB", true)
  if (!web && !definition.healthChecks.isNullOrEmpty()) return "Health checks are only for web services"
  if (!definition.proxyPorts.isNullOrEmpty()) {
    if (!web) return "Public TCP ports are only for web services"
    if (definition.scalings.any { it.min == 0 }) return "Public TCP ports do not work with scale-to-zero. Set Min Scale to 1"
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
