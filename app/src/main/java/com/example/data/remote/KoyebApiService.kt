package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface KoyebApiService {
  @GET("v1/account/organization")
  suspend fun getOrganization(
    @Header("Authorization") auth: String,
  ): Response<OrganizationResponse>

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
    @Body request: UpdateAppRequest,
  ): Response<AppResponse>

  @DELETE("v1/apps/{id}")
  suspend fun deleteApp(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  @GET("v1/services")
  suspend fun listServices(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
    @Query("offset") offset: Int = 0,
  ): Response<ServicesListResponse>

  @POST("v1/services")
  suspend fun createService(
    @Header("Authorization") auth: String,
    @Body request: CreateServiceRequest,
  ): Response<ServiceResponse>

  @PUT("v1/services/{id}")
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

  @GET("v1/deployments")
  suspend fun listDeployments(
    @Header("Authorization") auth: String,
    @Query("service_id") serviceId: String? = null,
    @Query("limit") limit: Int = 30,
  ): Response<DeploymentsListResponse>

  @POST("v1/deployments/{id}/cancel")
  suspend fun cancelDeployment(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  @GET("v1/streams/metrics")
  suspend fun getMetrics(
    @Header("Authorization") auth: String,
    @Query("service_id") serviceId: String,
    @Query("name") name: String,
  ): Response<MetricsResponse>

  @GET("v1/instances")
  suspend fun listInstances(
    @Header("Authorization") auth: String,
    @Query("service_id") serviceId: String? = null,
    @Query("deployment_id") deploymentId: String? = null,
    @Query("statuses") statuses: List<String>? = null,
    @Query("limit") limit: Int = 50,
  ): Response<InstancesListResponse>

  @GET("v1/secrets")
  suspend fun listSecrets(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
    @Query("offset") offset: Int = 0,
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

  @GET("v1/domains")
  suspend fun listDomains(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
    @Query("offset") offset: Int = 0,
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

  @PATCH("v1/domains/{id}")
  suspend fun updateDomain(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
    @Body request: UpdateDomainRequest,
  ): Response<DomainResponse>

  @DELETE("v1/domains/{id}")
  suspend fun deleteDomain(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  @GET("v1/catalog/regions")
  suspend fun listRegions(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
  ): Response<RegionsListResponse>

  @GET("v1/catalog/instances")
  suspend fun listInstanceTypes(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
  ): Response<InstanceTypesListResponse>

  @GET("v1/streams/logs/query")
  suspend fun queryLogs(
    @Header("Authorization") auth: String,
    @Query("service_id") serviceId: String? = null,
    @Query("deployment_id") deploymentId: String? = null,
    @Query("type") type: String = "runtime",
    @Query("limit") limit: Int = 200,
    @Query("order") order: String = "desc",
    @Query("start") start: String? = null,
  ): Response<LogsQueryResponse>

  @POST("v1/secrets")
  suspend fun createRegistrySecret(
    @Header("Authorization") auth: String,
    @Body request: CreateRegistrySecretRequest,
  ): Response<SecretResponse>

  @POST("v1/apps/{id}/pause")
  suspend fun pauseApp(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  @POST("v1/apps/{id}/resume")
  suspend fun resumeApp(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  @GET("v1/volumes")
  suspend fun listVolumes(
    @Header("Authorization") auth: String,
    @Query("limit") limit: Int = 100,
    @Query("offset") offset: Int = 0,
  ): Response<VolumesListResponse>

  @POST("v1/volumes")
  suspend fun createVolume(
    @Header("Authorization") auth: String,
    @Body request: CreateVolumeRequest,
  ): Response<Unit>

  @DELETE("v1/volumes/{id}")
  suspend fun deleteVolume(
    @Header("Authorization") auth: String,
    @Path("id") id: String,
  ): Response<Unit>

  @GET("v1/git/repositories")
  suspend fun listRepositories(
    @Header("Authorization") auth: String,
    @Query("name") name: String? = null,
    @Query("limit") limit: Int = 100,
  ): Response<RepositoriesResponse>

  @GET("v1/git/branches")
  suspend fun listBranches(
    @Header("Authorization") auth: String,
    @Query("repository_id") repositoryId: String,
    @Query("name") name: String? = null,
    @Query("limit") limit: Int = 100,
  ): Response<BranchesResponse>
}
