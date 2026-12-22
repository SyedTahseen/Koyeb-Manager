package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface KoyebApiService {
  // --- Account & Organization ---
  @GET("v1/account/organization")
  suspend fun getOrganization(
    @Header("Authorization") auth: String,
  ): Response<OrganizationResponse>

  // --- Apps ---
  @GET("v1/apps")
  suspend fun listApps(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
    @Query("offset") offset: Int = 0,
  ): Response<AppsListResponse>

  @POST("v1/apps")
  suspend fun createApp(
    @Header("Authorization") auth: String,
    @Body request: CreateAppRequest,
  ): Response<AppResponse>

  @PATCH("v1/apps/{id}")
  suspend fun updateApp(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
    @Body request: CreateAppRequest,
  ): Response<AppResponse>

  @DELETE("v1/apps/{id}")
  suspend fun deleteApp(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  // --- Services ---
  @GET("v1/services")
  suspend fun listServices(
    @Header("Authorization") auth: String,
    @Query("app_id") appId: String? = null,
    @Query("limit") limit: Int = 100,
    @Query("offset") offset: Int = 0,
  ): Response<ServicesListResponse>

  @GET("v1/services/{id}")
  suspend fun getService(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<ServiceResponse>

  @POST("v1/services")
  suspend fun createService(
    @Header("Authorization") auth: String,
    @Body request: CreateServiceRequest,
  ): Response<ServiceResponse>

  @PATCH("v1/services/{id}")
  suspend fun updateService(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
    @Body request: UpdateServiceRequest,
  ): Response<ServiceResponse>

  @DELETE("v1/services/{id}")
  suspend fun deleteService(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  @POST("v1/services/{id}/redeploy")
  suspend fun redeployService(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
    @Body request: RedeployServiceRequest = RedeployServiceRequest(),
  ): Response<DeploymentResponse>

  @POST("v1/services/{id}/pause")
  suspend fun pauseService(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  @POST("v1/services/{id}/resume")
  suspend fun resumeService(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  // --- Deployments ---
  @GET("v1/deployments")
  suspend fun listDeployments(
    @Header("Authorization") auth: String,
    @Query("service_id") serviceId: String? = null,
    @Query("app_id") appId: String? = null,
    @Query("limit") limit: Int = 30,
  ): Response<DeploymentsListResponse>

  @GET("v1/deployments/{id}")
  suspend fun getDeployment(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<DeploymentResponse>

  @POST("v1/deployments/{id}/cancel")
  suspend fun cancelDeployment(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  // --- Metrics ---
  @GET("v1/streams/metrics")
  suspend fun getMetrics(
    @Header("Authorization") auth: String,
    @Query("service_id") serviceId: String,
    @Query("name") name: String,
  ): Response<MetricsResponse>

  // --- Instances ---
  @GET("v1/instances")
  suspend fun listInstances(
    @Header("Authorization") auth: String,
    @Query("service_id") serviceId: String? = null,
    @Query("deployment_id") deploymentId: String? = null,
    @Query("statuses") statuses: List<String>? = null,
    @Query("limit") limit: Int = 50,
  ): Response<InstancesListResponse>

  // --- Secrets ---
  @GET("v1/secrets")
  suspend fun listSecrets(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
  ): Response<SecretsListResponse>

  @POST("v1/secrets")
  suspend fun createSecret(
    @Header("Authorization") auth: String,
    @Body request: CreateSecretRequest,
  ): Response<SecretResponse>

  @PATCH("v1/secrets/{id}")
  suspend fun updateSecret(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
    @Body request: UpdateSecretRequest,
  ): Response<SecretResponse>

  @DELETE("v1/secrets/{id}")
  suspend fun deleteSecret(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  // --- Domains ---
  @GET("v1/domains")
  suspend fun listDomains(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
  ): Response<DomainsListResponse>

  @POST("v1/domains")
  suspend fun createDomain(
    @Header("Authorization") auth: String,
    @Body request: CreateDomainRequest,
  ): Response<DomainResponse>

  @POST("v1/domains/{id}/refresh")
  suspend fun refreshDomain(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<DomainResponse>

  @DELETE("v1/domains/{id}")
  suspend fun deleteDomain(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  // --- Catalog ---
  @GET("v1/catalog/regions")
  suspend fun listRegions(
    @Header("Authorization") auth: String,
  ): Response<RegionsListResponse>

  @GET("v1/catalog/instance-types")
  suspend fun listInstanceTypes(
    @Header("Authorization") auth: String,
  ): Response<InstanceTypesListResponse>

  // --- Archives ---
  @POST("v1/archives")
  suspend fun createArchive(
    @Header("Authorization") auth: String,
    @Body request: CreateArchiveRequest,
  ): Response<CreateArchiveResponse>

  // --- Historical Logs ---
  @GET("v1/streams/logs/query")
  suspend fun queryLogs(
    @Header("Authorization") auth: String,
    @Query("service_id") serviceId: String? = null,
    @Query("deployment_id") deploymentId: String? = null,
    @Query("type") type: String = "runtime",
    @Query("limit") limit: Int = 200,
    @Query("order") order: String = "desc",
  ): Response<LogsQueryResponse>
}
