package com.example.data.repository

import android.util.Log
import com.example.data.local.AccountEntity
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.KoyebDao
import com.example.data.remote.AppDto
import com.example.data.remote.VolumeDto
import com.example.data.remote.RepositoryDto
import com.example.data.remote.RegistryAuthDto
import com.example.data.remote.CreateVolumeRequest
import com.example.data.remote.CreateRegistrySecretRequest
import com.example.data.remote.BranchDto
import com.example.data.remote.CreateAppRequest
import com.example.data.remote.CreateArchiveRequest
import com.example.data.remote.CreateDomainRequest
import com.example.data.remote.CreateSecretRequest
import com.example.data.remote.CreateServiceRequest
import com.example.data.remote.DeploymentDto
import com.example.data.remote.DomainDto
import com.example.data.remote.InstanceDto
import com.example.data.remote.InstanceTypeDto
import com.example.data.remote.KoyebApiService
import com.example.data.remote.KoyebHttpClient
import com.example.data.remote.LogLine
import com.example.data.remote.OrganizationDto
import com.example.data.remote.RedeployServiceRequest
import com.example.data.remote.RegionDto
import com.example.data.remote.SecretDto
import com.example.data.remote.ServiceDefinitionDto
import com.example.data.remote.ServiceDto
import com.example.data.remote.UpdateSecretRequest
import com.example.data.remote.UpdateServiceRequest
import com.example.data.security.TokenCipher
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import retrofit2.Response

data class ServiceUsage(
  val cpuPercent: Double?,
  val memoryMb: Double?,
  val memoryLimitMb: Double?,
  val error: String? = null,
)

data class EnrichedService(
  val service: ServiceDto,
  val appName: String,
  val primaryDomain: String,
  val activeDeployment: DeploymentDto? = null,
  val instances: List<InstanceDto> = emptyList(),
) {
  val regions: List<String>
    get() = activeDeployment?.definition?.regions.orEmpty().ifEmpty {
      instances.mapNotNull { it.region.takeIf(String::isNotBlank) }.distinct()
    }
  val instanceType: String
    get() = activeDeployment?.definition?.instanceTypes?.firstOrNull()?.type ?: "—"
  val sourceLabel: String
    get() {
      val def = activeDeployment?.definition ?: return service.type.ifBlank { "WEB" }
      return when {
        def.docker?.image?.isNotBlank() == true -> def.docker.image
        def.git?.repository?.isNotBlank() == true ->
          "${def.git.repository.removePrefix("github.com/")} @ ${def.git.branch ?: def.git.tag.orEmpty()}"
        def.archive?.id?.isNotBlank() == true -> "Archive ${def.archive.id.take(8)}"
        else -> service.type.ifBlank { "WEB" }
      }
    }

  val preferredInstance: InstanceDto?
    get() = instances.firstOrNull { it.status.equals("HEALTHY", true) } ?: instances.firstOrNull()
  val publicUrl: String?
    get() = primaryDomain.takeIf { it.isNotBlank() }?.let { "https://$it" }
}

data class AccountDashboardData(
  val apps: List<AppDto>,
  val services: List<EnrichedService>,
  val secrets: List<SecretDto>,
  val domains: List<DomainDto>,
  val regions: List<RegionDto>,
  val instanceTypes: List<InstanceTypeDto>,
  val volumes: List<VolumeDto>,
)

class KoyebRepository(
  private val dao: KoyebDao,
  private val api: KoyebApiService = KoyebHttpClient.apiService,
) {
  val accountsFlow: Flow<List<AccountEntity>> = dao.observeAccounts()

  fun commandHistoryFlow(accountId: Long): Flow<List<CommandHistoryEntity>> =
    dao.observeCommandHistory(accountId)

  suspend fun recordCommand(accountId: Long, command: String) {
    val clean = command.trim()
    if (clean.isEmpty()) return
    dao.removeDuplicateCommand(accountId, clean)
    dao.insertCommandHistory(CommandHistoryEntity(accountId = accountId, command = clean))
  }

  suspend fun deleteCommandHistory(id: Long) = dao.deleteCommandHistory(id)

  suspend fun decryptToken(account: AccountEntity): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching { TokenCipher.decrypt(account.encryptedToken) }
    }

  suspend fun verifyToken(rawToken: String): Result<OrganizationDto> =
    executeCall {
      val clean = rawToken.trim()
      require(clean.length >= 10) { "Please enter a valid Koyeb API token." }
      val auth = KoyebHttpClient.bearer(clean)
      val resp = api.getOrganization(auth)
      when {
        resp.isSuccessful -> resp.body()?.organization ?: OrganizationDto(name = "Koyeb Organization")

        api.listApps(auth, limit = 1).isSuccessful -> OrganizationDto()
        else -> error(parseError(resp))
      }
    }

  suspend fun addAccount(label: String, rawToken: String): Result<AccountEntity> {
    val org = verifyToken(rawToken).getOrElse { return Result.failure(it) }
    return executeCall {
      val cleanToken = rawToken.trim()
      val account =
        AccountEntity(
          label = label.trim().ifEmpty { org.name.ifEmpty { "API Token" } },
          encryptedToken = TokenCipher.encrypt(cleanToken),
          tokenHint = TokenCipher.maskHint(cleanToken),
          orgId = org.id,
          orgName = org.name,
          orgPlan = org.plan,
          isActive = true,
          lastVerifiedAt = System.currentTimeMillis(),
        )
      account.copy(id = dao.insertActiveAccount(account))
    }
  }

  suspend fun renameAccount(account: AccountEntity, newLabel: String) {
    val clean = newLabel.trim()
    if (clean.isEmpty()) return
    dao.updateAccount(account.copy(label = clean))
  }

  suspend fun reverifyAccount(account: AccountEntity): Result<OrganizationDto> {
    val token = decryptToken(account).getOrElse { return Result.failure(it) }
    val orgResult = verifyToken(token)
    orgResult.onSuccess { org ->
      dao.updateAccount(
        account.copy(
          orgId = org.id.ifEmpty { account.orgId },
          orgName = org.name.ifEmpty { account.orgName },
          orgPlan = org.plan.ifEmpty { account.orgPlan },
          lastVerifiedAt = System.currentTimeMillis(),
        )
      )
    }
    return orgResult
  }

  suspend fun switchActiveAccount(accountId: Long) {
    dao.setActiveAccount(accountId)
  }

  suspend fun deleteAccount(accountId: Long) {
    val wasActive = dao.getAccountById(accountId)?.isActive == true
    dao.deleteAccountById(accountId)
    if (wasActive) {
      dao.getMostRecentAccount()?.let { dao.setActiveAccount(it.id) }
    }
  }

  suspend fun loadDashboard(token: String): Result<AccountDashboardData> =
    executeCall {
      val auth = KoyebHttpClient.bearer(token)
      coroutineScope {

        val appsCall = async { allPages { api.listApps(auth, offset = it).bodyOrThrow().apps } }
        val servicesCall = async { allPages { api.listServices(auth, offset = it).bodyOrThrow().services } }
        val deploymentsCall = async { optional("deployments") { api.listDeployments(auth, limit = 100).bodyOrThrow().deployments } }
        val instancesCall = async { optional("instances") { api.listInstances(auth, statuses = LIVE_INSTANCE_STATUSES, limit = 100).bodyOrThrow().instances } }
        val secretsCall = async { optional("secrets") { allPages { api.listSecrets(auth, offset = it).bodyOrThrow().secrets } } }
        val domainsCall = async { optional("domains") { allPages { api.listDomains(auth, offset = it).bodyOrThrow().domains } } }
        val regionsCall = async { optional("regions") { api.listRegions(auth).bodyOrThrow().regions } }
        val volumesCall = async { optional("volumes") { allPages { api.listVolumes(auth, offset = it).bodyOrThrow().volumes } } }
        val typesCall = async { optional("instance types") { api.listInstanceTypes(auth).bodyOrThrow().instanceTypes } }

        val apps = appsCall.await()
        val appById = apps.associateBy { it.id }
        val deployments = deploymentsCall.await()
        val deploymentById = deployments.associateBy { it.id }
        val deploymentsByService = deployments.groupBy { it.serviceId }
        val instancesByService = instancesCall.await().groupBy { it.serviceId }
        val domains = domainsCall.await()

        val enriched =
          servicesCall.await().map { svc ->
            val app = appById[svc.appId]
            EnrichedService(
              service = svc,
              appName = app?.name ?: "default",
              primaryDomain =
                app?.domains?.firstOrNull { it.type == "AUTOASSIGNED" }?.name
                  ?: app?.domains?.firstOrNull()?.name
                  ?: domains.firstOrNull { it.appId == svc.appId }?.name
                  ?: "",
              activeDeployment =
                deploymentById[svc.activeDeploymentId]
                  ?: deploymentById[svc.latestDeploymentId]
                  ?: deploymentsByService[svc.id]?.firstOrNull(),
              instances = instancesByService[svc.id].orEmpty(),
            )
          }

        AccountDashboardData(
          apps = apps,
          services = enriched,
          secrets = secretsCall.await(),
          domains = domains,
          regions = regionsCall.await(),
          instanceTypes = typesCall.await(),
          volumes = volumesCall.await(),
        )
      }
    }

  suspend fun fetchServiceDeployments(token: String, serviceId: String): Result<List<DeploymentDto>> =
    executeCall {
      api.listDeployments(KoyebHttpClient.bearer(token), serviceId = serviceId, limit = 40).bodyOrThrow().deployments
    }

  suspend fun fetchServiceInstances(token: String, serviceId: String): Result<List<InstanceDto>> =
    executeCall {
      api.listInstances(
        KoyebHttpClient.bearer(token),
        serviceId = serviceId,
        statuses = LIVE_INSTANCE_STATUSES,
        limit = 40,
      ).bodyOrThrow().instances
    }

  suspend fun fetchServiceUsage(token: String, serviceId: String, instanceType: String): Result<ServiceUsage> =
    executeCall {
      val auth = KoyebHttpClient.bearer(token)
      var failure: String? = null
      // Each metric is loaded on its own, so one failure doesn't hide the other.
      suspend fun latest(metric: String): Double? =
        try {
          api.getMetrics(auth, serviceId, metric).bodyOrThrow().metrics.orEmpty()
            .sumOf { series -> series.samples.orEmpty().mapNotNull { it.value }.lastOrNull() ?: 0.0 }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w(TAG, "Could not load $metric: ${e.message}")
          failure = "$metric: ${e.message}"
          null
        }
      val memory =
        optional("instance types") { api.listInstanceTypes(auth).bodyOrThrow().instanceTypes }
          .firstOrNull { it.id == instanceType || it.type == instanceType }
          ?.memory
      val limitMb =
        memory?.let { m ->
          m.takeWhile { it.isDigit() || it == '.' }.toDoubleOrNull()?.let { if (m.contains("G", true)) it * 1024 else it }
        }
      val cpu = latest("CPU_TOTAL_PERCENT")
      val memoryBytes = latest("MEM_RSS")
      ServiceUsage(cpu, memoryBytes?.div(1048576.0), limitMb, failure)
    }

  suspend fun redeployService(token: String, serviceId: String, useCache: Boolean = true): Result<Unit> =
    command { api.redeployService(KoyebHttpClient.bearer(token), serviceId, RedeployServiceRequest(useCache = useCache)) }

  suspend fun pauseService(token: String, serviceId: String): Result<Unit> =
    command { api.pauseService(KoyebHttpClient.bearer(token), serviceId) }

  suspend fun resumeService(token: String, serviceId: String): Result<Unit> =
    command { api.resumeService(KoyebHttpClient.bearer(token), serviceId) }

  suspend fun deleteService(token: String, serviceId: String): Result<Unit> =
    command { api.deleteService(KoyebHttpClient.bearer(token), serviceId) }

  suspend fun updateServiceDefinition(token: String, serviceId: String, definition: ServiceDefinitionDto): Result<Unit> =
    command { api.updateService(KoyebHttpClient.bearer(token), serviceId, UpdateServiceRequest(definition)) }

  suspend fun cancelDeployment(token: String, deploymentId: String): Result<Unit> =
    command { api.cancelDeployment(KoyebHttpClient.bearer(token), deploymentId) }

  suspend fun createApp(token: String, name: String): Result<AppDto> =
    executeCall {
      api.createApp(KoyebHttpClient.bearer(token), CreateAppRequest(name.trim())).bodyOrThrow().app
        ?: error("Koyeb returned an empty app response")
    }

  suspend fun deleteApp(token: String, appId: String): Result<Unit> =
    command { api.deleteApp(KoyebHttpClient.bearer(token), appId) }

  suspend fun createService(token: String, appId: String, definition: ServiceDefinitionDto): Result<ServiceDto> =
    executeCall {
      api.createService(KoyebHttpClient.bearer(token), CreateServiceRequest(appId, definition)).bodyOrThrow().service
        ?: error("Koyeb returned an empty service response")
    }

  suspend fun uploadArchiveAndGetId(token: String, tarGzBytes: ByteArray): Result<String> =
    executeCall {
      val request = CreateArchiveRequest(size = tarGzBytes.size.toLong())
      val archive =
        api.createArchive(KoyebHttpClient.bearer(token), request).bodyOrThrow().archive
          ?: error("Missing archive metadata from Koyeb")
      check(archive.uploadUrl.isNotBlank()) { "Missing upload URL from Koyeb" }
      val headers =
        archive.uploadHeaders?.let { raw ->
          val obj = JSONObject(raw.json)
          obj.keys().asSequence().associateWith { obj.getString(it) }
        }.orEmpty()
      KoyebHttpClient.uploadArchiveBytes(archive.uploadUrl, tarGzBytes, headers).getOrThrow()
      archive.id
    }

  suspend fun createSecret(token: String, name: String, value: String): Result<Unit> =
    command { api.createSecret(KoyebHttpClient.bearer(token), CreateSecretRequest(name.trim(), value)) }

  suspend fun updateSecret(token: String, id: String, value: String): Result<Unit> =
    command { api.updateSecret(KoyebHttpClient.bearer(token), id, UpdateSecretRequest(value = value)) }

  suspend fun deleteSecret(token: String, id: String): Result<Unit> =
    command { api.deleteSecret(KoyebHttpClient.bearer(token), id) }

  suspend fun createRegistrySecret(
    token: String,
    name: String,
    provider: String,
    url: String,
    username: String,
    password: String,
  ): Result<Unit> =
    command {
      val auth = RegistryAuthDto(username.trim(), password, url.trim().takeIf { provider == "private" })
      api.createRegistrySecret(
        KoyebHttpClient.bearer(token),
        CreateRegistrySecretRequest(
          name = name.trim(),
          dockerHub = auth.takeIf { provider == "dockerhub" },
          github = auth.takeIf { provider == "github" },
          gitlab = auth.takeIf { provider == "gitlab" },
          privateRegistry = auth.takeIf { provider == "private" },
        ),
      )
    }

  suspend fun pauseApp(token: String, appId: String): Result<Unit> =
    command { api.pauseApp(KoyebHttpClient.bearer(token), appId) }

  suspend fun resumeApp(token: String, appId: String): Result<Unit> =
    command { api.resumeApp(KoyebHttpClient.bearer(token), appId) }

  suspend fun createVolume(token: String, name: String, region: String, sizeGb: Long): Result<Unit> =
    command { api.createVolume(KoyebHttpClient.bearer(token), CreateVolumeRequest(name.trim(), region, sizeGb)) }

  suspend fun deleteVolume(token: String, id: String): Result<Unit> =
    command { api.deleteVolume(KoyebHttpClient.bearer(token), id) }

  suspend fun searchRepositories(token: String, query: String): Result<List<RepositoryDto>> =
    executeCall {
      api.listRepositories(KoyebHttpClient.bearer(token), name = query.trim().ifEmpty { null })
        .bodyOrThrow().repositories
    }

  suspend fun searchBranches(token: String, repositoryId: String, query: String): Result<List<BranchDto>> =
    executeCall {
      api.listBranches(KoyebHttpClient.bearer(token), repositoryId, name = query.trim().ifEmpty { null })
        .bodyOrThrow().branches
    }

  suspend fun createDomain(token: String, name: String, appId: String): Result<Unit> =
    command { api.createDomain(KoyebHttpClient.bearer(token), CreateDomainRequest(name.trim(), appId)) }

  suspend fun refreshDomain(token: String, domainId: String): Result<Unit> =
    command { api.refreshDomain(KoyebHttpClient.bearer(token), domainId) }

  suspend fun deleteDomain(token: String, domainId: String): Result<Unit> =
    command { api.deleteDomain(KoyebHttpClient.bearer(token), domainId) }

  suspend fun queryHistoricalLogs(
    token: String,
    serviceId: String? = null,
    deploymentId: String? = null,
    type: String = "runtime",
    limit: Int = 200,
    start: String? = null,
  ): Result<List<LogLine>> =
    executeCall {
      suspend fun query(from: String?) =
        api.queryLogs(
          auth = KoyebHttpClient.bearer(token),
          serviceId = if (deploymentId.isNullOrBlank()) serviceId else null,
          deploymentId = deploymentId,
          type = type,
          limit = limit,
          start = from,
        )

      val first = query(start)
      val logs = (if (!first.isSuccessful && start != null) query(null) else first).bodyOrThrow().data
      logs.reversed().mapIndexed { idx, dto ->
        LogLine(
          id = "hist-$idx-${dto.createdAt}-${dto.msg.hashCode()}",
          message = dto.msg,
          timestamp = dto.createdAt,
          stream = dto.labels?.stream ?: "stdout",
          instanceId = dto.labels?.instanceId ?: "",
          region = dto.labels?.region ?: "",
        )
      }
    }

  private suspend fun <T> executeCall(block: suspend () -> T): Result<T> =
    withContext(Dispatchers.IO) {
      runCatching { block() }
        .onFailure {
          if (it is CancellationException) throw it
          Log.w(TAG, "Koyeb request failed: ${it.message}")
        }
    }

  private suspend fun command(request: suspend () -> Response<*>): Result<Unit> =
    executeCall {
      val resp = request()
      if (!resp.isSuccessful) error(parseError(resp))
    }

  private suspend fun <T> optional(what: String, block: suspend () -> List<T>): List<T> =
    try {
      block()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Could not load $what: ${e.message}")
      emptyList()
    }

  private suspend fun <T> allPages(fetch: suspend (offset: Int) -> List<T>): List<T> {
    val all = mutableListOf<T>()
    do {
      val page = fetch(all.size)
      all += page
    } while (page.size == PAGE_SIZE && all.size < MAX_ITEMS)
    return all
  }

  private fun <T> Response<T>.bodyOrThrow(): T {
    if (!isSuccessful) error(parseError(this))
    return body() ?: error("Koyeb returned an empty response")
  }

  private fun parseError(response: Response<*>): String {
    val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
    val extracted =
      runCatching {
        if (raw.startsWith("{")) {
          val obj = JSONObject(raw)
          val message = obj.optString("message").ifBlank { obj.optString("error") }
          // Validation errors list the rejected settings in "fields".
          val fields = obj.optJSONArray("fields")
          val details =
            (0 until (fields?.length() ?: 0)).mapNotNull { i ->
              fields?.optJSONObject(i)?.let { "${it.optString("field")}: ${it.optString("description")}" }
            }
          (listOf(message) + details).filter { it.isNotBlank() }.joinToString("\n")
        } else {
          ""
        }
      }.getOrDefault("")
    return when {
      extracted.isNotBlank() -> "$extracted (HTTP ${response.code()})"
      response.code() == 401 -> "Invalid or expired API token (HTTP 401)"
      response.code() == 403 -> "Token lacks permission for this action (HTTP 403)"
      response.code() == 404 -> "Resource not found (HTTP 404)"
      response.code() == 429 -> "Rate limit reached — please wait a moment (HTTP 429)"
      else -> "Request failed (HTTP ${response.code()})"
    }
  }

  private companion object {
    const val TAG = "KoyebRepository"
    const val PAGE_SIZE = 100
    const val MAX_ITEMS = 1000

    val LIVE_INSTANCE_STATUSES = listOf("ALLOCATING", "STARTING", "HEALTHY", "UNHEALTHY", "STOPPING", "SLEEPING")
  }
}
