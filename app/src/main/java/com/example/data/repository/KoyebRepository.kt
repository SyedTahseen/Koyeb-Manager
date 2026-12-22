package com.example.data.repository

import com.example.data.local.AccountEntity
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.KoyebDao
import com.example.data.remote.AppDto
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import retrofit2.Response

data class ServiceUsage(
  val cpuPercent: Double,
  val memoryMb: Double,
  val memoryLimitMb: Double?,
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
          "${def.git.repository.removePrefix("github.com/")} @ ${def.git.branch}"
        def.archive?.id?.isNotBlank() == true -> "Archive ${def.archive.id.take(8)}"
        else -> service.type.ifBlank { "WEB" }
      }
    }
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
)

class KoyebRepository(
  private val dao: KoyebDao,
  private val api: KoyebApiService = KoyebHttpClient.apiService,
) {
  val accountsFlow: Flow<List<AccountEntity>> = dao.observeAccounts()
  val activeAccountFlow: Flow<AccountEntity?> = dao.observeActiveAccount()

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
    withContext(Dispatchers.IO) {
      val clean = rawToken.trim()
      if (clean.length < 10) {
        return@withContext Result.failure(IllegalArgumentException("Please enter a valid Koyeb API token."))
      }
      val auth = KoyebHttpClient.bearer(clean)
      runCatching {
        val resp = api.getOrganization(auth)
        if (resp.isSuccessful) {
          resp.body()?.organization ?: OrganizationDto(name = "Koyeb Organization")
        } else {
          // Some scoped tokens may lack org permission but can list apps
          val fallback = api.listApps(auth, limit = 1)
          if (fallback.isSuccessful) {
            OrganizationDto(name = "Scoped API Token", plan = "API")
          } else {
            throw IllegalStateException(parseError(resp))
          }
        }
      }
    }

  suspend fun addAccount(label: String, rawToken: String): Result<AccountEntity> =
    withContext(Dispatchers.IO) {
      val orgResult = verifyToken(rawToken)
      val org = orgResult.getOrElse { return@withContext Result.failure(it) }
      runCatching {
        val cleanToken = rawToken.trim()
        val encrypted = TokenCipher.encrypt(cleanToken)
        val finalLabel = label.trim().ifEmpty { org.name.ifEmpty { "Koyeb Account" } }
        val account =
          AccountEntity(
            label = finalLabel,
            encryptedToken = encrypted,
            tokenHint = TokenCipher.maskHint(cleanToken),
            orgId = org.id,
            orgName = org.name,
            orgPlan = org.plan,
            isActive = true,
            lastVerifiedAt = System.currentTimeMillis(),
          )
        dao.clearActiveAccount()
        val newId = dao.insertAccount(account)
        account.copy(id = newId)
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
    withContext(Dispatchers.IO) {
      val auth = KoyebHttpClient.bearer(token)
      runCatching {
        val appsResp = api.listApps(auth)
        if (!appsResp.isSuccessful) throw IllegalStateException(parseError(appsResp))
        val apps = appsResp.body()?.apps.orEmpty()
        val appById = apps.associateBy { it.id }

        val servicesResp = api.listServices(auth)
        if (!servicesResp.isSuccessful) throw IllegalStateException(parseError(servicesResp))
        val rawServices = servicesResp.body()?.services.orEmpty()

        val deployments =
          runCatching { api.listDeployments(auth, limit = 100).body()?.deployments.orEmpty() }
            .getOrDefault(emptyList())
        val deploymentById = deployments.associateBy { it.id }
        val latestDeploymentByService = deployments.groupBy { it.serviceId }

        val instances =
          runCatching { api.listInstances(auth, limit = 100).body()?.instances.orEmpty() }
            .getOrDefault(emptyList())
        val instancesByService = instances.groupBy { it.serviceId }

        val secrets =
          runCatching { api.listSecrets(auth).body()?.secrets.orEmpty() }
            .getOrDefault(emptyList())
        val domains =
          runCatching { api.listDomains(auth).body()?.domains.orEmpty() }
            .getOrDefault(emptyList())
        val regions =
          runCatching { api.listRegions(auth).body()?.regions.orEmpty() }
            .getOrDefault(emptyList())
        val instanceTypes =
          runCatching { api.listInstanceTypes(auth).body()?.instanceTypes.orEmpty() }
            .getOrDefault(emptyList())

        val enriched =
          rawServices.map { svc ->
            val app = appById[svc.appId]
            val activeDep =
              deploymentById[svc.activeDeploymentId]
                ?: deploymentById[svc.latestDeploymentId]
                ?: latestDeploymentByService[svc.id]?.firstOrNull()
            val primaryDomain =
              app?.domains?.firstOrNull { it.type == "AUTOASSIGNED" }?.name
                ?: app?.domains?.firstOrNull()?.name
                ?: domains.firstOrNull { it.appId == svc.appId }?.name
                ?: ""
            EnrichedService(
              service = svc,
              appName = app?.name ?: "default",
              primaryDomain = primaryDomain,
              activeDeployment = activeDep,
              instances = instancesByService[svc.id].orEmpty(),
            )
          }

        AccountDashboardData(
          apps = apps,
          services = enriched,
          secrets = secrets,
          domains = domains,
          regions = regions,
          instanceTypes = instanceTypes,
        )
      }
    }

  suspend fun fetchServiceDeployments(token: String, serviceId: String): Result<List<DeploymentDto>> =
    executeCall { api.listDeployments(KoyebHttpClient.bearer(token), serviceId = serviceId, limit = 40).let { resp ->
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.deployments.orEmpty()
    } }

  suspend fun fetchServiceInstances(token: String, serviceId: String): Result<List<InstanceDto>> =
    executeCall { api.listInstances(KoyebHttpClient.bearer(token), serviceId = serviceId, limit = 40).let { resp ->
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.instances.orEmpty()
    } }

  suspend fun fetchServiceUsage(token: String, serviceId: String, instanceType: String): Result<ServiceUsage> =
    executeCall {
      val auth = KoyebHttpClient.bearer(token)
      val cpu = api.getMetrics(auth, serviceId, "CPU_TOTAL_PERCENT").body()?.metrics.orEmpty()
        .sumOf { it.samples.lastOrNull()?.value ?: 0.0 }
      val mem = api.getMetrics(auth, serviceId, "MEM_RSS").body()?.metrics.orEmpty()
        .sumOf { it.samples.lastOrNull()?.value ?: 0.0 } / 1048576.0
      val limit =
        runCatching {
          api.listInstanceTypes(auth).body()?.instanceTypes.orEmpty()
            .firstOrNull { it.id == instanceType || it.type == instanceType }?.memory
        }.getOrNull()?.let { m ->
          m.takeWhile { it.isDigit() || it == '.' }.toDoubleOrNull()?.let { n -> if (m.contains("G", true)) n * 1024 else n }
        }
      ServiceUsage(cpu, mem, limit)
    }

  suspend fun redeployService(token: String, serviceId: String, useCache: Boolean = true): Result<DeploymentDto?> =
    executeCall {
      val resp = api.redeployService(KoyebHttpClient.bearer(token), serviceId, RedeployServiceRequest(useCache = useCache))
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.deployment
    }

  suspend fun pauseService(token: String, serviceId: String): Result<Unit> =
    executeCall {
      val resp = api.pauseService(KoyebHttpClient.bearer(token), serviceId)
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
    }

  suspend fun resumeService(token: String, serviceId: String): Result<Unit> =
    executeCall {
      val resp = api.resumeService(KoyebHttpClient.bearer(token), serviceId)
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
    }

  suspend fun deleteService(token: String, serviceId: String): Result<Unit> =
    executeCall {
      val resp = api.deleteService(KoyebHttpClient.bearer(token), serviceId)
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
    }

  suspend fun updateServiceDefinition(
    token: String,
    serviceId: String,
    definition: ServiceDefinitionDto,
  ): Result<ServiceDto?> =
    executeCall {
      val resp = api.updateService(KoyebHttpClient.bearer(token), serviceId, UpdateServiceRequest(definition))
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.service
    }

  suspend fun cancelDeployment(token: String, deploymentId: String): Result<Unit> =
    executeCall {
      val resp = api.cancelDeployment(KoyebHttpClient.bearer(token), deploymentId)
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
    }

  suspend fun createApp(token: String, name: String): Result<AppDto> =
    executeCall {
      val resp = api.createApp(KoyebHttpClient.bearer(token), CreateAppRequest(name.trim()))
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.app ?: error("Koyeb returned an empty app response")
    }

  suspend fun deleteApp(token: String, appId: String): Result<Unit> =
    executeCall {
      val resp = api.deleteApp(KoyebHttpClient.bearer(token), appId)
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
    }

  suspend fun createService(
    token: String,
    appId: String,
    definition: ServiceDefinitionDto,
  ): Result<ServiceDto> =
    executeCall {
      val resp = api.createService(KoyebHttpClient.bearer(token), CreateServiceRequest(appId, definition))
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.service ?: error("Koyeb returned an empty service response")
    }

  suspend fun uploadArchiveAndGetId(token: String, tarGzBytes: ByteArray): Result<String> =
    withContext(Dispatchers.IO) {
      val auth = KoyebHttpClient.bearer(token)
      val createResp =
        runCatching { api.createArchive(auth, CreateArchiveRequest(size = tarGzBytes.size.toLong())) }
          .getOrElse { return@withContext Result.failure(it) }
      if (!createResp.isSuccessful) {
        return@withContext Result.failure(IllegalStateException(parseError(createResp)))
      }
      val archive = createResp.body()?.archive
        ?: return@withContext Result.failure(IllegalStateException("Missing archive metadata from Koyeb"))
      if (archive.uploadUrl.isBlank()) {
        return@withContext Result.failure(IllegalStateException("Missing upload URL from Koyeb"))
      }
      val uploadResult = KoyebHttpClient.uploadArchiveBytes(archive.uploadUrl, tarGzBytes)
      uploadResult.map { archive.id }
    }

  suspend fun createSecret(token: String, name: String, value: String): Result<SecretDto?> =
    executeCall {
      val resp = api.createSecret(KoyebHttpClient.bearer(token), CreateSecretRequest(name.trim(), value))
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.secret
    }

  suspend fun updateSecret(token: String, id: String, value: String): Result<SecretDto?> =
    executeCall {
      val resp = api.updateSecret(KoyebHttpClient.bearer(token), id, UpdateSecretRequest(value = value))
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.secret
    }

  suspend fun deleteSecret(token: String, id: String): Result<Unit> =
    executeCall {
      val resp = api.deleteSecret(KoyebHttpClient.bearer(token), id)
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
    }

  suspend fun createDomain(token: String, name: String, appId: String): Result<DomainDto?> =
    executeCall {
      val resp = api.createDomain(KoyebHttpClient.bearer(token), CreateDomainRequest(name.trim(), appId))
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.domain
    }

  suspend fun refreshDomain(token: String, domainId: String): Result<DomainDto?> =
    executeCall {
      val resp = api.refreshDomain(KoyebHttpClient.bearer(token), domainId)
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.domain
    }

  suspend fun deleteDomain(token: String, domainId: String): Result<Unit> =
    executeCall {
      val resp = api.deleteDomain(KoyebHttpClient.bearer(token), domainId)
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
    }

  suspend fun queryHistoricalLogs(
    token: String,
    serviceId: String? = null,
    deploymentId: String? = null,
    type: String = "runtime",
    limit: Int = 200,
  ): Result<List<LogLine>> =
    executeCall {
      val resp =
        api.queryLogs(
          auth = KoyebHttpClient.bearer(token),
          serviceId = if (deploymentId.isNullOrBlank()) serviceId else null,
          deploymentId = deploymentId,
          type = type,
          limit = limit,
        )
      if (!resp.isSuccessful) throw IllegalStateException(parseError(resp))
      resp.body()?.data.orEmpty().reversed().mapIndexed { idx, dto ->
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
    withContext(Dispatchers.IO) { runCatching { block() } }

  private fun parseError(response: Response<*>): String {
    val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
    val extracted =
      runCatching {
        if (raw.startsWith("{")) {
          val obj = JSONObject(raw)
          obj.optString("message").ifBlank { obj.optString("error") }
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
}
