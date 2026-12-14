package com.example.data.remote

import com.example.data.model.AccountingEntry
import com.example.data.model.AuthSessionResponse
import com.example.data.model.AuthUserDto
import com.example.data.model.CreateAccountingRequest
import com.example.data.model.CreateFuelRequest
import com.example.data.model.EmailLoginRequest
import com.example.data.model.FuelEntry
import com.example.data.model.PhoneLoginRequest
import com.example.data.model.PhoneSignupRequest
import com.example.data.model.RefreshTokenRequest
import com.example.data.model.TractorLocation
import com.example.data.model.UpdateAccountStatusRequest
import com.example.data.model.UpdateAccountingDueRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.model.UpsertLocationRequest
import com.example.data.model.UserProfile
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

interface SupabaseAuthApi {

    @POST("auth/v1/signup")
    suspend fun signUpWithPhone(
        @Header("apikey") apiKey: String,
        @Body request: PhoneSignupRequest
    ): Response<AuthSessionResponse>

    @POST("auth/v1/signup")
    suspend fun signUpWithEmail(
        @Header("apikey") apiKey: String,
        @Body request: com.example.data.model.EmailSignupRequest
    ): Response<AuthSessionResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun signInWithPhone(
        @Header("apikey") apiKey: String,
        @Body request: PhoneLoginRequest
    ): Response<AuthSessionResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun signInWithEmail(
        @Header("apikey") apiKey: String,
        @Body request: EmailLoginRequest
    ): Response<AuthSessionResponse>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshSession(
        @Header("apikey") apiKey: String,
        @Body request: RefreshTokenRequest
    ): Response<AuthSessionResponse>

    @GET("auth/v1/user")
    suspend fun getCurrentUser(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String
    ): Response<AuthUserDto>

    @retrofit2.http.PUT("auth/v1/user")
    suspend fun updateCurrentUser(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Body request: com.example.data.model.AuthUpdateUserRequest
    ): Response<AuthUserDto>

    @POST("auth/v1/logout")
    suspend fun signOut(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String
    ): Response<Unit>
}

interface SupabaseRestApi {

    @POST("rest/v1/rpc/register_tractor_user")
    suspend fun registerTractorUser(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String?,
        @Body request: com.example.data.model.RegisterTractorUserRequest
    ): Response<Unit>

    @POST("rest/v1/rpc/update_my_admin_credentials")
    suspend fun updateAdminCredentialsRpc(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Body request: com.example.data.model.UpdateAdminCredentialsRpcRequest
    ): Response<Unit>

    @POST("rest/v1/rpc/has_admin_account")
    suspend fun hasAdminAccountRpc(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String?
    ): Response<Boolean>

    @POST("rest/v1/rpc/setup_initial_admin")
    suspend fun setupInitialAdminRpc(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String?,
        @Body request: com.example.data.model.SetupInitialAdminRpcRequest
    ): Response<Unit>

    @GET("rest/v1/profiles")
    suspend fun getProfileById(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("id") idFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<UserProfile>>

    @GET("rest/v1/profiles")
    suspend fun getAllManageableProfiles(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("role") roleFilter: String = "in.(driver,owner)",
        @Query("order") order: String = "created_at.desc",
        @Query("select") select: String = "*"
    ): Response<List<UserProfile>>

    @PATCH("rest/v1/profiles")
    suspend fun updateAccountStatus(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("id") idFilter: String,
        @Body body: UpdateAccountStatusRequest
    ): Response<List<UserProfile>>

    @PATCH("rest/v1/profiles")
    suspend fun updateProfile(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("id") idFilter: String,
        @Body body: UpdateProfileRequest
    ): Response<List<UserProfile>>

    @GET("rest/v1/user_subscriptions")
    suspend fun getSubscriptionByUserId(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("user_id") userIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<com.example.data.model.UserSubscription>>

    @GET("rest/v1/user_subscriptions")
    suspend fun getAllSubscriptions(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("order") order: String = "expiry_date.asc",
        @Query("select") select: String = "*"
    ): Response<List<com.example.data.model.UserSubscription>>

    @POST("rest/v1/user_subscriptions?on_conflict=user_id")
    suspend fun upsertSubscription(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Body body: com.example.data.model.UpsertSubscriptionRequest
    ): Response<List<com.example.data.model.UserSubscription>>

    @PATCH("rest/v1/user_subscriptions")
    suspend fun updateSubscriptionStatus(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("user_id") userIdFilter: String,
        @Body body: com.example.data.model.UpdateSubscriptionStatusRequest
    ): Response<List<com.example.data.model.UserSubscription>>

    @POST("rest/v1/rpc/renew_user_subscription")
    suspend fun renewUserSubscriptionRpc(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Body request: com.example.data.model.RenewUserSubscriptionRpcRequest
    ): Response<List<com.example.data.model.UserSubscription>>

    @POST("rest/v1/rpc/sync_expired_subscriptions")
    suspend fun syncExpiredSubscriptionsRpc(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String
    ): Response<Int>

    @GET("rest/v1/accounting_entries")
    suspend fun getAccountingEntries(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("driver_id") driverIdFilter: String,
        @Query("order") order: String = "created_at.desc",
        @Query("select") select: String = "*"
    ): Response<List<AccountingEntry>>

    @GET("rest/v1/accounting_entries")
    suspend fun getAccountingEntryById(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<AccountingEntry>>

    @POST("rest/v1/accounting_entries")
    suspend fun createAccountingEntry(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body body: CreateAccountingRequest
    ): Response<List<AccountingEntry>>

    @POST("rest/v1/accounting_entries")
    suspend fun createAccountingEntryLegacy(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body body: com.example.data.model.CreateAccountingLegacyRequest
    ): Response<List<AccountingEntry>>

    @PATCH("rest/v1/accounting_entries")
    suspend fun updateAccountingDue(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String,
        @Body body: UpdateAccountingDueRequest
    ): Response<List<AccountingEntry>>

    @PATCH("rest/v1/accounting_entries")
    suspend fun updateAccountingEntry(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String,
        @Body body: com.example.data.model.UpdateAccountingEntryRequest
    ): Response<List<AccountingEntry>>

    @PATCH("rest/v1/accounting_entries")
    suspend fun updateAccountingEntryLegacy(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String,
        @Body body: com.example.data.model.UpdateAccountingEntryLegacyRequest
    ): Response<List<AccountingEntry>>

    @DELETE("rest/v1/accounting_entries")
    suspend fun deleteAccountingEntry(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String
    ): Response<Unit>

    @GET("rest/v1/fuel_entries")
    suspend fun getFuelEntries(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("driver_id") driverIdFilter: String,
        @Query("order") order: String = "created_at.desc",
        @Query("select") select: String = "*"
    ): Response<List<FuelEntry>>

    @GET("rest/v1/fuel_entries")
    suspend fun getFuelEntryById(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<FuelEntry>>

    @POST("rest/v1/fuel_entries")
    suspend fun createFuelEntry(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body body: CreateFuelRequest
    ): Response<List<FuelEntry>>

    @POST("rest/v1/fuel_entries")
    suspend fun createFuelEntryLegacy(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body body: com.example.data.model.CreateFuelLegacyRequest
    ): Response<List<FuelEntry>>

    @DELETE("rest/v1/fuel_entries")
    suspend fun deleteFuelEntry(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String
    ): Response<Unit>

    @GET("rest/v1/land_measurements")
    suspend fun getLandMeasurements(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("driver_id") driverIdFilter: String,
        @Query("order") order: String = "created_at.desc",
        @Query("select") select: String = "*"
    ): Response<List<com.example.data.model.LandMeasurement>>

    @GET("rest/v1/land_measurements")
    suspend fun getLandMeasurementById(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String,
        @Query("select") select: String = "*"
    ): Response<List<com.example.data.model.LandMeasurement>>

    @POST("rest/v1/land_measurements")
    suspend fun createLandMeasurement(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body body: com.example.data.model.CreateLandMeasurementRequest
    ): Response<List<com.example.data.model.LandMeasurement>>

    @DELETE("rest/v1/land_measurements")
    suspend fun deleteLandMeasurement(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("id") idFilter: String,
        @Query("driver_id") driverIdFilter: String
    ): Response<Unit>

    @GET("rest/v1/developer_profile")
    suspend fun getDeveloperProfile(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String?,
        @Query("id") idFilter: String = "eq.main",
        @Query("select") select: String = "*"
    ): Response<List<com.example.data.model.DeveloperProfile>>

    @POST("rest/v1/developer_profile?on_conflict=id")
    suspend fun upsertDeveloperProfile(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Body body: com.example.data.model.UpsertDeveloperProfileRequest
    ): Response<List<com.example.data.model.DeveloperProfile>>

    @GET("rest/v1/app_settings")
    suspend fun getAppSettings(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String?,
        @Query("id") idFilter: String = "eq.main",
        @Query("select") select: String = "*"
    ): Response<List<com.example.data.model.AppSettings>>

    @POST("rest/v1/app_settings?on_conflict=id")
    suspend fun upsertAppSettings(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Body body: com.example.data.model.UpsertAppSettingsRequest
    ): Response<List<com.example.data.model.AppSettings>>

    @GET("rest/v1/tractor_locations")
    suspend fun getTractorLocations(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Query("driver_id") driverIdFilter: String,
        @Query("order") order: String = "updated_at.desc",
        @Query("select") select: String = "*"
    ): Response<List<TractorLocation>>

    @POST("rest/v1/tractor_locations?on_conflict=driver_id")
    suspend fun upsertTractorLocation(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("Prefer") prefer: String = "resolution=merge-duplicates,return=representation",
        @Body body: UpsertLocationRequest
    ): Response<List<TractorLocation>>

    @POST("storage/v1/object/developer-assets/{fileName}")
    suspend fun uploadDeveloperAsset(
        @Header("apikey") apiKey: String,
        @Header("Authorization") bearerToken: String,
        @Header("x-upsert") upsert: String = "true",
        @Header("Content-Type") contentType: String = "image/jpeg",
        @retrofit2.http.Path("fileName") fileName: String,
        @Body body: okhttp3.RequestBody
    ): Response<Unit>
}
