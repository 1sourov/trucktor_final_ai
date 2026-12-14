package com.example.data.model

import com.example.ui.components.BengaliFormatters
import com.example.utils.LandGeometry
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlin.math.roundToLong

enum class PortalRole(val dbValue: String, val bengaliTitle: String) {
    DRIVER("driver", "ড্রাইভার"),
    OWNER("owner", "ড্রাইভার"),
    ADMIN("admin", "অ্যাডমিন");

    companion object {
        fun fromDb(value: String?): PortalRole = when (value?.lowercase()) {
            "admin" -> ADMIN
            else -> DRIVER
        }
    }
}

enum class AccountStatus(val dbValue: String, val bengaliLabel: String) {
    PENDING("pending", "অনুমোদনের অপেক্ষায়"),
    APPROVED("approved", "অনুমোদিত"),
    BLOCKED("blocked", "ব্লক করা হয়েছে");

    companion object {
        fun fromDb(value: String?): AccountStatus = when (value?.lowercase()) {
            "approved" -> APPROVED
            "blocked" -> BLOCKED
            else -> PENDING
        }
    }
}

enum class LandUnit(val label: String) {
    KATHA("কাঠা"),
    BIGHA("বিঘা")
}

enum class SubscriptionStatus(val dbValue: String, val bengaliLabel: String) {
    ACTIVE("active", "সক্রিয়"),
    EXPIRING_SOON("expiring_soon", "মেয়াদ শেষের পথে"),
    EXPIRED("expired", "মেয়াদ শেষ");

    companion object {
        fun fromDb(value: String?): SubscriptionStatus = when (value?.lowercase()) {
            "expired" -> EXPIRED
            "expiring_soon" -> EXPIRING_SOON
            else -> ACTIVE
        }
    }
}

@JsonClass(generateAdapter = true)
data class UserSubscription(
    @Json(name = "user_id") val userId: String = "",
    @Json(name = "package_name") val packageName: String = "বার্ষিক প্যাকেজ (১ বছর)",
    @Json(name = "package_duration_days") val packageDurationDays: Int = 365,
    @Json(name = "start_date") val startDate: String = "",
    @Json(name = "expiry_date") val expiryDate: String = "",
    val status: String = "active",
    @Json(name = "renewal_date") val renewalDate: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null
) {
    val statusEnum: SubscriptionStatus get() = SubscriptionStatus.fromDb(status)
}

@JsonClass(generateAdapter = true)
data class UserProfile(
    val id: String = "",
    @Json(name = "full_name") val fullName: String = "",
    val phone: String? = null,
    val email: String? = null,
    val role: String = "driver",
    @Json(name = "account_status") val accountStatus: String = "pending",
    @Json(name = "driver_code") val driverCode: String? = "TR-01",
    @Json(name = "is_online") val isOnline: Boolean = true,
    @Json(name = "created_at") val createdAt: String? = null,
    val subscription: UserSubscription? = null
) {
    val portalRole: PortalRole get() = PortalRole.fromDb(role)
    val statusEnum: AccountStatus get() = AccountStatus.fromDb(accountStatus)
}

@JsonClass(generateAdapter = true)
data class AccountingEntry(
    val id: String = "",
    @Json(name = "driver_id") val driverId: String? = null,
    @Json(name = "driver_name") val driverName: String = "",
    @Json(name = "driver_code") val driverCode: String? = "TR-01",
    @Json(name = "owner_name") val ownerName: String = "",
    @Json(name = "owner_phone") val ownerPhone: String? = null,
    @Json(name = "land_amount") val landAmount: Double = 0.0,
    @Json(name = "land_unit") val landUnit: String = "বিঘা",
    @Json(name = "land_shotok") val landShotok: Double? = null,
    @Json(name = "bigha_equivalent") val bighaEquivalent: Double = 0.0,
    @Json(name = "rate_per_bigha") val ratePerBigha: Double = 500.0,
    @Json(name = "total_amount") val totalAmount: Double = 0.0,
    @Json(name = "paid_amount") val paidAmount: Double = 0.0,
    @Json(name = "due_amount") val dueAmount: Double = 0.0,
    @Json(name = "payment_status") val paymentStatus: String = "পরিশোধ",
    @Json(name = "payment_date") val paymentDate: String = "",
    @Json(name = "entry_time") val entryTime: String? = null,
    val note: String? = "",
    @Json(name = "created_at") val createdAt: String? = null
) {
    val kathaEquivalent: Double
        get() = when {
            landUnit == "কাঠা" && landAmount > 0.0 -> (landAmount * 100.0).roundToLong() / 100.0
            landUnit == "বিঘা" && landAmount > 0.0 -> (landAmount * 20.0 * 100.0).roundToLong() / 100.0
            bighaEquivalent > 0.0 -> (bighaEquivalent * 20.0 * 100.0).roundToLong() / 100.0
            landAmount > 0.0 -> (landAmount * (20.0 / 33.0) * 100.0).roundToLong() / 100.0
            else -> 0.0
        }

    val effectiveDate: String
        get() = BengaliFormatters.normalizeDateDdMmYyyy(paymentDate).takeIf { it.isNotBlank() }
            ?: BengaliFormatters.extractDateDdMmYyyy(createdAt)

    val isPendingSync: Boolean
        get() = id.startsWith("local_")
}

@JsonClass(generateAdapter = true)
data class FuelEntry(
    val id: String = "",
    @Json(name = "driver_id") val driverId: String? = null,
    @Json(name = "driver_name") val driverName: String = "",
    val liters: Double = 0.0,
    @Json(name = "cost_amount") val costAmount: Double = 0.0,
    @Json(name = "entry_date") val entryDate: String = "",
    @Json(name = "entry_time") val entryTime: String? = null,
    val note: String? = "",
    @Json(name = "created_at") val createdAt: String? = null
) {
    val effectiveDate: String
        get() = BengaliFormatters.normalizeDateDdMmYyyy(entryDate).takeIf { it.isNotBlank() }
            ?: BengaliFormatters.extractDateDdMmYyyy(createdAt)

    val isPendingSync: Boolean
        get() = id.startsWith("local_")
}

@JsonClass(generateAdapter = true)
data class TractorLocation(
    val id: String = "",
    @Json(name = "driver_id") val driverId: String? = null,
    @Json(name = "driver_name") val driverName: String = "",
    @Json(name = "driver_code") val driverCode: String? = "TR-01",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @Json(name = "place_label") val placeLabel: String? = "",
    @Json(name = "is_active") val isActive: Boolean = true,
    @Json(name = "updated_at") val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class GpsCoordinate(
    val lat: Double,
    val lng: Double,
    val accuracy: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class LandMeasurement(
    val id: String = "",
    @Json(name = "driver_id") val driverId: String? = null,
    @Json(name = "driver_name") val driverName: String = "",
    @Json(name = "driver_code") val driverCode: String? = "TR-01",
    @Json(name = "land_shotok") val rawMeasuredAmount: Double = 0.0,
    @Json(name = "area_sq_meters") val areaSqMeters: Double = 0.0,
    @Json(name = "perimeter_meters") val perimeterMeters: Double = 0.0,
    @Json(name = "point_count") val pointCount: Int = 0,
    @Json(name = "boundary_points") val boundaryPoints: List<GpsCoordinate> = emptyList(),
    @Json(name = "started_at") val startedAt: String = "",
    @Json(name = "ended_at") val endedAt: String = "",
    @Json(name = "measured_date") val measuredDate: String = "",
    val note: String? = "",
    @Json(name = "created_at") val createdAt: String? = null
) {
    val kathaEquivalent: Double
        get() = when {
            areaSqMeters > 0.0 -> ((areaSqMeters / LandGeometry.SQ_METERS_PER_KATHA) * 100.0).roundToLong() / 100.0
            else -> rawMeasuredAmount
        }

    val effectiveDate: String
        get() = BengaliFormatters.normalizeDateDdMmYyyy(measuredDate).takeIf { it.isNotBlank() }
            ?: BengaliFormatters.extractDateDdMmYyyy(createdAt)

    val isPendingSync: Boolean
        get() = id.startsWith("local_")
}

@JsonClass(generateAdapter = true)
data class DeveloperProfile(
    val id: String = "main",
    @Json(name = "full_name") val fullName: String = "Sourov Khan",
    val age: Int = 24,
    val location: String = "Thakurgaon, Bangladesh",
    @Json(name = "photo_url") val photoUrl: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class AppSettings(
    val id: String = "main",
    @Json(name = "all_verification_enabled") val allVerificationEnabled: Boolean = false,
    @Json(name = "updated_at") val updatedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class UpsertAppSettingsRequest(
    val id: String = "main",
    @Json(name = "all_verification_enabled") val allVerificationEnabled: Boolean,
    @Json(name = "updated_at") val updatedAt: String
)

data class AppNotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val timeLabel: String
)

// --- Supabase Auth DTOs ---

@JsonClass(generateAdapter = true)
data class PhoneSignupRequest(
    val phone: String,
    val password: String,
    val data: Map<String, String>
)

@JsonClass(generateAdapter = true)
data class PhoneLoginRequest(
    val phone: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class EmailSignupRequest(
    val email: String,
    val password: String,
    val data: Map<String, String>
)

@JsonClass(generateAdapter = true)
data class EmailLoginRequest(
    val email: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class RegisterTractorUserRequest(
    @Json(name = "p_full_name") val fullName: String,
    @Json(name = "p_phone") val phone: String,
    @Json(name = "p_internal_email") val internalEmail: String,
    @Json(name = "p_password") val password: String,
    @Json(name = "p_role") val role: String,
    @Json(name = "p_driver_code") val driverCode: String
)

@JsonClass(generateAdapter = true)
data class UpdateAdminCredentialsRpcRequest(
    @Json(name = "p_new_email") val newEmail: String?,
    @Json(name = "p_new_password") val newPassword: String?
)

@JsonClass(generateAdapter = true)
data class SetupInitialAdminRpcRequest(
    @Json(name = "p_email") val email: String,
    @Json(name = "p_password") val password: String,
    @Json(name = "p_full_name") val fullName: String
)

@JsonClass(generateAdapter = true)
data class AuthUpdateUserRequest(
    val email: String? = null,
    val password: String? = null
)

@JsonClass(generateAdapter = true)
data class RefreshTokenRequest(
    @Json(name = "refresh_token") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class AuthUserDto(
    val id: String = "",
    val phone: String? = null,
    val email: String? = null,
    @Json(name = "user_metadata") val userMetadata: Map<String, Any?>? = null
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "expires_in") val expiresIn: Long? = null,
    val user: AuthUserDto? = null
)

@JsonClass(generateAdapter = true)
data class SupabaseErrorDto(
    val code: Int? = null,
    @Json(name = "error_code") val errorCode: String? = null,
    val msg: String? = null,
    val message: String? = null,
    val error: String? = null,
    @Json(name = "error_description") val errorDescription: String? = null
)

// --- PostgREST Mutations ---

@JsonClass(generateAdapter = true)
data class CreateAccountingRequest(
    val id: String? = null,
    @Json(name = "driver_id") val driverId: String,
    @Json(name = "driver_name") val driverName: String,
    @Json(name = "driver_code") val driverCode: String,
    @Json(name = "owner_name") val ownerName: String,
    @Json(name = "owner_phone") val ownerPhone: String = "",
    @Json(name = "land_amount") val landAmount: Double,
    @Json(name = "land_unit") val landUnit: String,
    @Json(name = "land_shotok") val legacyLandColumn: Double,
    @Json(name = "bigha_equivalent") val bighaEquivalent: Double,
    @Json(name = "rate_per_bigha") val ratePerBigha: Double,
    @Json(name = "total_amount") val totalAmount: Double,
    @Json(name = "paid_amount") val paidAmount: Double,
    @Json(name = "due_amount") val dueAmount: Double,
    @Json(name = "payment_status") val paymentStatus: String,
    @Json(name = "payment_date") val paymentDate: String,
    @Json(name = "entry_time") val entryTime: String,
    val note: String
)

@JsonClass(generateAdapter = true)
data class CreateAccountingLegacyRequest(
    val id: String? = null,
    @Json(name = "driver_id") val driverId: String,
    @Json(name = "driver_name") val driverName: String,
    @Json(name = "driver_code") val driverCode: String,
    @Json(name = "owner_name") val ownerName: String,
    @Json(name = "land_amount") val landAmount: Double,
    @Json(name = "land_unit") val landUnit: String,
    @Json(name = "bigha_equivalent") val bighaEquivalent: Double,
    @Json(name = "rate_per_bigha") val ratePerBigha: Double,
    @Json(name = "total_amount") val totalAmount: Double,
    @Json(name = "paid_amount") val paidAmount: Double,
    @Json(name = "due_amount") val dueAmount: Double,
    @Json(name = "payment_status") val paymentStatus: String,
    @Json(name = "payment_date") val paymentDate: String,
    val note: String
)

@JsonClass(generateAdapter = true)
data class UpdateAccountingEntryRequest(
    @Json(name = "owner_name") val ownerName: String,
    @Json(name = "owner_phone") val ownerPhone: String = "",
    @Json(name = "land_amount") val landAmount: Double,
    @Json(name = "land_unit") val landUnit: String,
    @Json(name = "land_shotok") val legacyLandColumn: Double,
    @Json(name = "bigha_equivalent") val bighaEquivalent: Double,
    @Json(name = "rate_per_bigha") val ratePerBigha: Double,
    @Json(name = "total_amount") val totalAmount: Double,
    @Json(name = "paid_amount") val paidAmount: Double,
    @Json(name = "due_amount") val dueAmount: Double,
    @Json(name = "payment_status") val paymentStatus: String,
    @Json(name = "payment_date") val paymentDate: String,
    val note: String
)

@JsonClass(generateAdapter = true)
data class UpdateAccountingEntryLegacyRequest(
    @Json(name = "owner_name") val ownerName: String,
    @Json(name = "land_amount") val landAmount: Double,
    @Json(name = "land_unit") val landUnit: String,
    @Json(name = "bigha_equivalent") val bighaEquivalent: Double,
    @Json(name = "rate_per_bigha") val ratePerBigha: Double,
    @Json(name = "total_amount") val totalAmount: Double,
    @Json(name = "paid_amount") val paidAmount: Double,
    @Json(name = "due_amount") val dueAmount: Double,
    @Json(name = "payment_status") val paymentStatus: String,
    @Json(name = "payment_date") val paymentDate: String,
    val note: String
)

@JsonClass(generateAdapter = true)
data class UpdateAccountingDueRequest(
    @Json(name = "paid_amount") val paidAmount: Double,
    @Json(name = "due_amount") val dueAmount: Double,
    @Json(name = "payment_status") val paymentStatus: String
)

@JsonClass(generateAdapter = true)
data class CreateFuelRequest(
    val id: String? = null,
    @Json(name = "driver_id") val driverId: String,
    @Json(name = "driver_name") val driverName: String,
    val liters: Double,
    @Json(name = "cost_amount") val costAmount: Double,
    @Json(name = "entry_date") val entryDate: String,
    @Json(name = "entry_time") val entryTime: String,
    val note: String
)

@JsonClass(generateAdapter = true)
data class CreateFuelLegacyRequest(
    val id: String? = null,
    @Json(name = "driver_id") val driverId: String,
    @Json(name = "driver_name") val driverName: String,
    val liters: Double,
    @Json(name = "cost_amount") val costAmount: Double,
    @Json(name = "entry_date") val entryDate: String,
    val note: String
)

@JsonClass(generateAdapter = true)
data class CreateLandMeasurementRequest(
    val id: String? = null,
    @Json(name = "driver_id") val driverId: String,
    @Json(name = "driver_name") val driverName: String,
    @Json(name = "driver_code") val driverCode: String,
    @Json(name = "land_shotok") val rawMeasuredAmount: Double,
    @Json(name = "area_sq_meters") val areaSqMeters: Double,
    @Json(name = "perimeter_meters") val perimeterMeters: Double,
    @Json(name = "point_count") val pointCount: Int,
    @Json(name = "boundary_points") val boundaryPoints: List<GpsCoordinate>,
    @Json(name = "started_at") val startedAt: String,
    @Json(name = "ended_at") val endedAt: String,
    @Json(name = "measured_date") val measuredDate: String,
    val note: String
)

@JsonClass(generateAdapter = true)
data class UpsertDeveloperProfileRequest(
    val id: String = "main",
    @Json(name = "full_name") val fullName: String = "Sourov Khan",
    val age: Int = 24,
    val location: String = "Thakurgaon, Bangladesh",
    @Json(name = "photo_url") val photoUrl: String,
    @Json(name = "updated_at") val updatedAt: String
)

@JsonClass(generateAdapter = true)
data class UpsertLocationRequest(
    @Json(name = "driver_id") val driverId: String,
    @Json(name = "driver_name") val driverName: String,
    @Json(name = "driver_code") val driverCode: String,
    val latitude: Double,
    val longitude: Double,
    @Json(name = "place_label") val placeLabel: String,
    @Json(name = "is_active") val isActive: Boolean,
    @Json(name = "updated_at") val updatedAt: String
)

@JsonClass(generateAdapter = true)
data class UpdateAccountStatusRequest(
    @Json(name = "account_status") val accountStatus: String
)

@JsonClass(generateAdapter = true)
data class UpdateProfileRequest(
    @Json(name = "driver_code") val driverCode: String? = null,
    @Json(name = "is_online") val isOnline: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class UpsertSubscriptionRequest(
    @Json(name = "user_id") val userId: String,
    @Json(name = "package_name") val packageName: String,
    @Json(name = "package_duration_days") val packageDurationDays: Int,
    @Json(name = "start_date") val startDate: String,
    @Json(name = "expiry_date") val expiryDate: String,
    val status: String,
    @Json(name = "renewal_date") val renewalDate: String? = null,
    @Json(name = "updated_at") val updatedAt: String
)

@JsonClass(generateAdapter = true)
data class UpdateSubscriptionStatusRequest(
    val status: String,
    @Json(name = "updated_at") val updatedAt: String
)

@JsonClass(generateAdapter = true)
data class RenewUserSubscriptionRpcRequest(
    @Json(name = "p_user_id") val userId: String
)

// --- Offline Sync Queue DTOs ---

enum class PendingSyncType {
    CREATE_ACCOUNTING,
    UPDATE_ACCOUNTING,
    DELETE_ACCOUNTING,
    SETTLE_DUE,
    CREATE_FUEL,
    DELETE_FUEL,
    CREATE_LAND_MEASUREMENT,
    DELETE_LAND_MEASUREMENT,
    UPSERT_LOCATION
}

@JsonClass(generateAdapter = true)
data class PendingSyncItem(
    val queueId: String,
    val userId: String = "",
    val type: PendingSyncType,
    val localRecordId: String = "",
    val targetEntryId: String? = null,
    val accountingRequest: CreateAccountingRequest? = null,
    val updateAccountingRequest: UpdateAccountingEntryRequest? = null,
    val settleEntryId: String? = null,
    val settleRequest: UpdateAccountingDueRequest? = null,
    val fuelRequest: CreateFuelRequest? = null,
    val measurementRequest: CreateLandMeasurementRequest? = null,
    val locationRequest: UpsertLocationRequest? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)
