package com.example.ui.components

import com.example.data.remote.InstanceDto
import com.example.data.repository.EnrichedService

data class InstanceTarget(val service: EnrichedService, val instance: InstanceDto) {
  val label: String =
    "${service.service.name} · ${formatShortId(instance.id)} (${instance.region.uppercase()})"
}

fun instanceTargets(services: List<EnrichedService>): List<InstanceTarget> =
  services.flatMap { service -> service.instances.map { InstanceTarget(service, it) } }
