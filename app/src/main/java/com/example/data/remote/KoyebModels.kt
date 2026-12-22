package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OrganizationResponse(
  val organization: OrganizationDto? = null,
)

@JsonClass(generateAdapter = true)
data class OrganizationDto(
  val id: String = "",
  val name: String = "",
  val plan: String = "",
  val status: String = "",
  @param:Json(name = "address_1") val address1: String = "",
)

@JsonClass(generateAdapter = true)
data class AppsListResponse(
  val apps: List<AppDto> = emptyList(),
  val limit: Int = 0,
  val offset: Int = 0,
  val count: Int = 0,
)

@JsonClass(generateAdapter = true)
data class AppResponse(
  val app: AppDto? = null,
)

@JsonClass(generateAdapter = true)
data class AppDto(
  val id: String = "",
  val name: String = "",
  val status: String = "",
  val domains: List<DomainSummaryDto> = emptyList(),
  @param:Json(name = "created_at") val createdAt: String = "",
  @param:Json(name = "updated_at") val updatedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class DomainSummaryDto(
  val id: String = "",
  val name: String = "",
  val type: String = "",
  val status: String = "",
)

@JsonClass(generateAdapter = true)
data class CreateAppRequest(
  val name: String,
)

@JsonClass(generateAdapter = true)
data class ServicesListResponse(
  val services: List<ServiceDto> = emptyList(),
  val limit: Int = 0,
  val offset: Int = 0,
  val count: Int = 0,
)

@JsonClass(generateAdapter = true)
data class ServiceResponse(
  val service: ServiceDto? = null,
)

@JsonClass(generateAdapter = true)
data class ServiceDto(
  val id: String = "",
  val name: String = "",
  val type: String = "",
  @param:Json(name = "app_id") val appId: String = "",
  val status: String = "",
  @param:Json(name = "active_deployment_id") val activeDeploymentId: String = "",
  @param:Json(name = "latest_deployment_id") val latestDeploymentId: String = "",
  @param:Json(name = "last_provisioned_deployment_id") val lastProvisionedDeploymentId: String = "",
  @param:Json(name = "created_at") val createdAt: String = "",
  @param:Json(name = "updated_at") val updatedAt: String = "",
  @param:Json(name = "paused_at") val pausedAt: String? = null,
  @param:Json(name = "resumed_at") val resumedAt: String? = null,
  val messages: List<String> = emptyList(),
  val state: ServiceStateDto? = null,
)

@JsonClass(generateAdapter = true)
data class ServiceStateDto(
  @param:Json(name = "desired_deployment") val desiredDeployment: DesiredDeploymentDto? = null,
  @param:Json(name = "auto_release") val autoRelease: AutoReleaseDto? = null,
)

@JsonClass(generateAdapter = true)
data class DesiredDeploymentDto(
  val groups: List<DeploymentGroupDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DeploymentGroupDto(
  val name: String = "",
  @param:Json(name = "deployment_ids") val deploymentIds: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AutoReleaseDto(
  val groups: List<AutoReleaseGroupDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AutoReleaseGroupDto(
  val name: String = "",
  @param:Json(name = "repository") val repository: String = "",
  @param:Json(name = "branch") val branch: String = "",
)

@JsonClass(generateAdapter = true)
data class CreateServiceRequest(
  @param:Json(name = "app_id") val appId: String,
  val definition: ServiceDefinitionDto,
)

@JsonClass(generateAdapter = true)
data class UpdateServiceRequest(
  val definition: ServiceDefinitionDto,
)

@JsonClass(generateAdapter = true)
data class RedeployServiceRequest(
  @param:Json(name = "deployment_group") val deploymentGroup: String = "default",
  @param:Json(name = "use_cache") val useCache: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class ServiceDefinitionDto(
  val name: String = "",
  val type: String = "WEB",
  val routes: List<RouteDto>? = null,
  val ports: List<PortDto>? = null,
  val env: List<EnvVarDto>? = null,
  // No invented defaults: whatever Koyeb did not send must not be written back on update.
  val regions: List<String> = emptyList(),
  val scalings: List<ScalingDto> = emptyList(),
  @param:Json(name = "instance_types") val instanceTypes: List<InstanceTypeScopeDto> = emptyList(),
  val docker: DockerSourceDto? = null,
  val git: GitSourceDto? = null,
  val archive: ArchiveSourceDto? = null,
  @param:Json(name = "health_checks") val healthChecks: List<HealthCheckDto>? = null,
  val volumes: List<VolumeMountDto>? = null,
  @param:Json(name = "config_files") @RawJson val configFiles: String? = null,
  @param:Json(name = "proxy_ports") val proxyPorts: List<ProxyPortDto>? = null,
  @RawJson val strategy: String? = null,
  @param:Json(name = "skip_cache") @RawJson val skipCache: String? = null,
  @RawJson val mesh: String? = null,
  @RawJson val database: String? = null,
  @param:Json(name = "network_policy") @RawJson val networkPolicy: String? = null,
  @param:Json(name = "kill_timeout_secs") @RawJson val killTimeoutSecs: String? = null,
  @param:Json(name = "container_runtime") val containerRuntime: String? = null,
  @param:Json(name = "image_volumes") @RawJson val imageVolumes: String? = null,
  @RawJson val model: String? = null,
)

@JsonClass(generateAdapter = true)
data class RouteDto(
  val port: Int = 8000,
  val path: String = "/",
  @param:Json(name = "security_policies") @RawJson val securityPolicies: String? = null,
)

@JsonClass(generateAdapter = true)
data class PortDto(
  val port: Int = 8000,
  val protocol: String = "http",
)

@JsonClass(generateAdapter = true)
data class EnvVarDto(
  val key: String = "",
  val value: String? = null,
  val secret: String? = null,
  val scopes: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class ScalingDto(
  // Koyeb may omit zero values, so a missing "min" means scale-to-zero, not 1.
  val min: Int = 0,
  val max: Int = 0,
  val scopes: List<String>? = null,
  @RawJson val targets: String? = null,
)

@JsonClass(generateAdapter = true)
data class InstanceTypeScopeDto(
  val type: String = "nano",
  val scopes: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class DockerSourceDto(
  val image: String = "",
  val command: String? = null,
  val args: List<String>? = null,
  @param:Json(name = "image_registry_secret") val imageRegistrySecret: String? = null,
  val privileged: Boolean? = null,
  @RawJson val entrypoint: String? = null,
)

@JsonClass(generateAdapter = true)
data class GitSourceDto(
  val repository: String = "",
  val branch: String? = null,
  val tag: String? = null,
  val sha: String? = null,
  @param:Json(name = "build_command") val buildCommand: String? = null,
  @param:Json(name = "run_command") val runCommand: String? = null,
  @param:Json(name = "credential_source") val credentialSource: String? = null,
  @param:Json(name = "skip_submodules") val skipSubmodules: Boolean? = null,
  @param:Json(name = "no_deploy_on_push") val noDeployOnPush: Boolean? = null,
  val workdir: String? = null,
  val buildpack: GitBuildpackDto? = null,
  val docker: GitDockerDto? = null,
)

@JsonClass(generateAdapter = true)
data class GitBuildpackDto(
  @param:Json(name = "build_command") val buildCommand: String? = null,
  @param:Json(name = "run_command") val runCommand: String? = null,
  val privileged: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class GitDockerDto(
  val dockerfile: String? = null,
  val target: String? = null,
  val command: String? = null,
  @RawJson val entrypoint: String? = null,
  val args: List<String>? = null,
  val privileged: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class ArchiveSourceDto(
  val id: String = "",
  val buildpack: GitBuildpackDto? = null,
  val docker: GitDockerDto? = null,
)

@JsonClass(generateAdapter = true)
data class DeploymentsListResponse(
  val deployments: List<DeploymentDto> = emptyList(),
  val limit: Int = 0,
  val offset: Int = 0,
  val count: Int = 0,
)

@JsonClass(generateAdapter = true)
data class DeploymentResponse(
  val deployment: DeploymentDto? = null,
)

@JsonClass(generateAdapter = true)
data class DeploymentDto(
  val id: String = "",
  @param:Json(name = "app_id") val appId: String = "",
  @param:Json(name = "service_id") val serviceId: String = "",
  val status: String = "",
  val messages: List<String> = emptyList(),
  val definition: ServiceDefinitionDto? = null,
  val metadata: DeploymentMetadataDto? = null,
  @param:Json(name = "created_at") val createdAt: String = "",
  @param:Json(name = "updated_at") val updatedAt: String = "",
  @param:Json(name = "started_at") val startedAt: String? = null,
  @param:Json(name = "finished_at") val finishedAt: String? = null,
  @param:Json(name = "provisioning_info") val provisioningInfo: ProvisioningInfoDto? = null,
)

@JsonClass(generateAdapter = true)
data class DeploymentMetadataDto(
  val trigger: DeploymentTriggerDto? = null,
  @param:Json(name = "proxy_ports") val proxyPorts: List<PublicPortDto>? = null,
)

@JsonClass(generateAdapter = true)
data class DeploymentTriggerDto(
  val type: String = "",
  val actor: String = "",
  val git: GitTriggerDto? = null,
)

@JsonClass(generateAdapter = true)
data class GitTriggerDto(
  val repository: String = "",
  val branch: String = "",
  val sha: String = "",
  val message: String = "",
)

@JsonClass(generateAdapter = true)
data class ProvisioningInfoDto(
  val stages: List<ProvisioningStageDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ProvisioningStageDto(
  val name: String = "",
  val status: String = "",
  val messages: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class InstancesListResponse(
  val instances: List<InstanceDto> = emptyList(),
  val limit: Int = 0,
  val offset: Int = 0,
  val count: Int = 0,
)

@JsonClass(generateAdapter = true)
data class InstanceDto(
  val id: String = "",
  @param:Json(name = "service_id") val serviceId: String = "",
  @param:Json(name = "regional_deployment_id") val regionalDeploymentId: String = "",
  @param:Json(name = "allocation_id") val allocationId: String = "",
  val region: String = "",
  val datacenter: String = "",
  val status: String = "",
  val messages: List<String> = emptyList(),
  @param:Json(name = "created_at") val createdAt: String = "",
  @param:Json(name = "updated_at") val updatedAt: String = "",
  @param:Json(name = "xyz_deployment_name") val xyzDeploymentName: String = "",
)

@JsonClass(generateAdapter = true)
data class SecretsListResponse(
  val secrets: List<SecretDto> = emptyList(),
  val count: Int = 0,
)

@JsonClass(generateAdapter = true)
data class SecretResponse(
  val secret: SecretDto? = null,
)

@JsonClass(generateAdapter = true)
data class SecretDto(
  val id: String = "",
  val name: String = "",
  val type: String = "SIMPLE",
  @param:Json(name = "created_at") val createdAt: String = "",
  @param:Json(name = "updated_at") val updatedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class CreateSecretRequest(
  val name: String,
  val value: String,
  val type: String = "SIMPLE",
)

@JsonClass(generateAdapter = true)
data class UpdateSecretRequest(
  val name: String? = null,
  val value: String? = null,
  val type: String = "SIMPLE",
)

@JsonClass(generateAdapter = true)
data class DomainsListResponse(
  val domains: List<DomainDto> = emptyList(),
  val count: Int = 0,
)

@JsonClass(generateAdapter = true)
data class DomainResponse(
  val domain: DomainDto? = null,
)

@JsonClass(generateAdapter = true)
data class DomainDto(
  val id: String = "",
  val name: String = "",
  val type: String = "",
  val status: String = "",
  @param:Json(name = "app_id") val appId: String = "",
  @param:Json(name = "deployment_group") val deploymentGroup: String = "",
  val messages: List<String> = emptyList(),
  @param:Json(name = "intended_cname") val intendedCname: String = "",
  @param:Json(name = "created_at") val createdAt: String = "",
  @param:Json(name = "updated_at") val updatedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class CreateDomainRequest(
  val name: String,
  @param:Json(name = "app_id") val appId: String,
  val type: String = "CUSTOM",
)

@JsonClass(generateAdapter = true)
data class RegionsListResponse(
  val regions: List<RegionDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RegionDto(
  val id: String = "",
  val name: String = "",
  val domain: String = "",
  @param:Json(name = "first_deploy_enabled") val firstDeployEnabled: Boolean = true,
  val status: String = "",
  val scope: String = "",
)

@JsonClass(generateAdapter = true)
data class InstanceTypesListResponse(
  @param:Json(name = "instances") val instanceTypes: List<InstanceTypeDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class InstanceTypeDto(
  val id: String = "",
  @param:Json(name = "display_name") val displayName: String = "",
  val status: String = "",
  val vcpu: Double = 0.0,
  val memory: String = "",
  val disk: String = "",
  @param:Json(name = "price_hourly") val priceHourly: String = "",
  @param:Json(name = "price_monthly") val priceMonthly: String = "",
  val regions: List<String> = emptyList(),
  val type: String = "",
)

@JsonClass(generateAdapter = true)
data class CreateArchiveRequest(
  val size: Long,
)

@JsonClass(generateAdapter = true)
data class CreateArchiveResponse(
  val archive: ArchiveDto? = null,
)

@JsonClass(generateAdapter = true)
data class ArchiveDto(
  val id: String = "",
  @param:Json(name = "upload_url") val uploadUrl: String = "",
  @param:Json(name = "upload_headers") @RawJson val uploadHeaders: String? = null,
  val size: String = "",
)

@JsonClass(generateAdapter = true)
data class LogsQueryResponse(
  val data: List<LogEntryDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class LogEntryDto(
  val msg: String = "",
  @param:Json(name = "created_at") val createdAt: String = "",
  val labels: LogLabelsDto? = null,
)

@JsonClass(generateAdapter = true)
data class LogLabelsDto(
  val stream: String = "",
  val level: String = "",
  @param:Json(name = "instance_id") val instanceId: String = "",
  @param:Json(name = "region") val region: String = "",
  @param:Json(name = "service_id") val serviceId: String = "",
  @param:Json(name = "deployment_id") val deploymentId: String = "",
)

@JsonClass(generateAdapter = true)
data class MetricsResponse(
  val metrics: List<MetricSeriesDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class MetricSeriesDto(
  val samples: List<MetricSampleDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class MetricSampleDto(
  val value: Double = 0.0,
)

@JsonClass(generateAdapter = true)
data class HealthCheckDto(
  @param:Json(name = "grace_period") val gracePeriod: Long? = null,
  val interval: Long? = null,
  @param:Json(name = "restart_limit") val restartLimit: Long? = null,
  val timeout: Long? = null,
  val tcp: TcpCheckDto? = null,
  val http: HttpCheckDto? = null,
  @RawJson val grpc: String? = null,
)

@JsonClass(generateAdapter = true)
data class TcpCheckDto(
  val port: Int = 0,
)

@JsonClass(generateAdapter = true)
data class HttpCheckDto(
  val port: Int = 0,
  val path: String? = null,
  val method: String? = null,
  @RawJson val headers: String? = null,
)

@JsonClass(generateAdapter = true)
data class VolumeMountDto(
  val id: String = "",
  val path: String = "",
  @param:Json(name = "replica_index") val replicaIndex: Int? = null,
  val scopes: List<String>? = null,
)

@JsonClass(generateAdapter = true)
data class ProxyPortDto(
  val port: Int = 0,
  val protocol: String = "tcp",
)

@JsonClass(generateAdapter = true)
data class PublicPortDto(
  val host: String = "",
  @param:Json(name = "public_port") val publicPort: Int = 0,
  val port: Int = 0,
)

@JsonClass(generateAdapter = true)
data class VolumesListResponse(
  val volumes: List<VolumeDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class VolumeDto(
  val id: String = "",
  val name: String = "",
  val region: String = "",
  @param:Json(name = "service_id") val serviceId: String = "",
  @param:Json(name = "max_size") val maxSizeGb: Long = 0,
  val status: String = "",
)

@JsonClass(generateAdapter = true)
data class CreateVolumeRequest(
  val name: String,
  val region: String,
  @param:Json(name = "max_size") val maxSizeGb: Long,
  @param:Json(name = "volume_type") val volumeType: String = "PERSISTENT_VOLUME_BACKING_STORE_LOCAL_BLK",
)

@JsonClass(generateAdapter = true)
data class RepositoriesResponse(
  val repositories: List<RepositoryDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RepositoryDto(
  val id: String = "",
  val name: String = "",
  val url: String = "",
  @param:Json(name = "default_branch") val defaultBranch: String = "",
  @param:Json(name = "is_private") val isPrivate: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class BranchesResponse(
  val branches: List<BranchDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class BranchDto(
  val name: String = "",
)

@JsonClass(generateAdapter = true)
data class RegistryAuthDto(
  val username: String,
  val password: String,
  val url: String? = null,
)

@JsonClass(generateAdapter = true)
data class CreateRegistrySecretRequest(
  val name: String,
  val type: String = "REGISTRY",
  @param:Json(name = "docker_hub_registry") val dockerHub: RegistryAuthDto? = null,
  @param:Json(name = "github_registry") val github: RegistryAuthDto? = null,
  @param:Json(name = "gitlab_registry") val gitlab: RegistryAuthDto? = null,
  @param:Json(name = "private_registry") val privateRegistry: RegistryAuthDto? = null,
)
