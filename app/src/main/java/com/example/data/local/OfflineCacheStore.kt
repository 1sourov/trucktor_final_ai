package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AccountingEntry
import com.example.data.model.DeveloperProfile
import com.example.data.model.FuelEntry
import com.example.data.model.LandMeasurement
import com.example.data.model.PendingSyncItem
import com.example.data.model.TractorLocation
import com.example.data.model.UserProfile
import com.example.data.remote.SupabaseClientFactory
import com.squareup.moshi.Types

class OfflineCacheStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.getSharedPreferences("tractor_bondhu_offline_cache", Context.MODE_PRIVATE)
    )

    private val moshi = SupabaseClientFactory.moshi

    private val accountingListType = Types.newParameterizedType(List::class.java, AccountingEntry::class.java)
    private val fuelListType = Types.newParameterizedType(List::class.java, FuelEntry::class.java)
    private val locationListType = Types.newParameterizedType(List::class.java, TractorLocation::class.java)
    private val measurementListType = Types.newParameterizedType(List::class.java, LandMeasurement::class.java)
    private val pendingListType = Types.newParameterizedType(List::class.java, PendingSyncItem::class.java)
    private val phoneMapType = Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)

    private val accountingAdapter = moshi.adapter<List<AccountingEntry>>(accountingListType)
    private val fuelAdapter = moshi.adapter<List<FuelEntry>>(fuelListType)
    private val locationAdapter = moshi.adapter<List<TractorLocation>>(locationListType)
    private val measurementAdapter = moshi.adapter<List<LandMeasurement>>(measurementListType)
    private val pendingAdapter = moshi.adapter<List<PendingSyncItem>>(pendingListType)
    private val phoneMapAdapter = moshi.adapter<Map<String, String>>(phoneMapType)
    private val developerAdapter = moshi.adapter(DeveloperProfile::class.java)
    private val userProfileAdapter = moshi.adapter(UserProfile::class.java)

    init {
        clearLegacyUnscopedCachesIfNeeded()
    }

    private fun clearLegacyUnscopedCachesIfNeeded() {
        if (prefs.getBoolean(KEY_USER_SCOPED_MIGRATED, false)) return
        prefs.edit()
            .remove(LEGACY_KEY_USER_PROFILE)
            .remove(LEGACY_KEY_ACCOUNTING)
            .remove(LEGACY_KEY_FUEL)
            .remove(LEGACY_KEY_LOCATIONS)
            .remove(LEGACY_KEY_MEASUREMENTS)
            .remove(LEGACY_KEY_LINKED_MEASUREMENTS)
            .remove(LEGACY_KEY_PENDING_QUEUE)
            .putBoolean(KEY_USER_SCOPED_MIGRATED, true)
            .apply()
    }

    private fun scopedKey(base: String, userId: String): String = "${base}_$userId"

    @Synchronized
    fun getCachedUserProfile(userId: String): UserProfile? {
        if (userId.isBlank()) return null
        val json = prefs.getString(scopedKey(KEY_USER_PROFILE, userId), null) ?: return null
        return runCatching { userProfileAdapter.fromJson(json) }
            .getOrNull()
            ?.takeIf { it.id == userId }
    }

    @Synchronized
    fun saveCachedUserProfile(userId: String, profile: UserProfile?) {
        if (userId.isBlank()) return
        val key = scopedKey(KEY_USER_PROFILE, userId)
        if (profile == null) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, userProfileAdapter.toJson(profile)).apply()
        }
    }

    @Synchronized
    fun getCachedAccounting(userId: String): List<AccountingEntry> {
        if (userId.isBlank()) return emptyList()
        val json = prefs.getString(scopedKey(KEY_ACCOUNTING, userId), null) ?: return emptyList()
        return runCatching { accountingAdapter.fromJson(json) }
            .getOrNull()
            .orEmpty()
            .filter { it.driverId.isNullOrBlank() || it.driverId == userId }
    }

    @Synchronized
    fun saveCachedAccounting(userId: String, items: List<AccountingEntry>) {
        if (userId.isBlank()) return
        val owned = items.filter { it.driverId.isNullOrBlank() || it.driverId == userId }
        prefs.edit().putString(scopedKey(KEY_ACCOUNTING, userId), accountingAdapter.toJson(owned)).apply()
    }

    @Synchronized
    fun getCachedFuel(userId: String): List<FuelEntry> {
        if (userId.isBlank()) return emptyList()
        val json = prefs.getString(scopedKey(KEY_FUEL, userId), null) ?: return emptyList()
        return runCatching { fuelAdapter.fromJson(json) }
            .getOrNull()
            .orEmpty()
            .filter { it.driverId.isNullOrBlank() || it.driverId == userId }
    }

    @Synchronized
    fun saveCachedFuel(userId: String, items: List<FuelEntry>) {
        if (userId.isBlank()) return
        val owned = items.filter { it.driverId.isNullOrBlank() || it.driverId == userId }
        prefs.edit().putString(scopedKey(KEY_FUEL, userId), fuelAdapter.toJson(owned)).apply()
    }

    @Synchronized
    fun getCachedLocations(userId: String): List<TractorLocation> {
        if (userId.isBlank()) return emptyList()
        val json = prefs.getString(scopedKey(KEY_LOCATIONS, userId), null) ?: return emptyList()
        return runCatching { locationAdapter.fromJson(json) }
            .getOrNull()
            .orEmpty()
            .filter { it.driverId.isNullOrBlank() || it.driverId == userId }
    }

    @Synchronized
    fun saveCachedLocations(userId: String, items: List<TractorLocation>) {
        if (userId.isBlank()) return
        val owned = items.filter { it.driverId.isNullOrBlank() || it.driverId == userId }
        prefs.edit().putString(scopedKey(KEY_LOCATIONS, userId), locationAdapter.toJson(owned)).apply()
    }

    @Synchronized
    fun getCachedMeasurements(userId: String): List<LandMeasurement> {
        if (userId.isBlank()) return emptyList()
        val json = prefs.getString(scopedKey(KEY_MEASUREMENTS, userId), null) ?: return emptyList()
        return runCatching { measurementAdapter.fromJson(json) }
            .getOrNull()
            .orEmpty()
            .filter { it.driverId.isNullOrBlank() || it.driverId == userId }
    }

    @Synchronized
    fun saveCachedMeasurements(userId: String, items: List<LandMeasurement>) {
        if (userId.isBlank()) return
        val owned = items.filter { it.driverId.isNullOrBlank() || it.driverId == userId }
        prefs.edit().putString(scopedKey(KEY_MEASUREMENTS, userId), measurementAdapter.toJson(owned)).apply()
    }

    @Synchronized
    fun getCachedDeveloperProfile(): DeveloperProfile {
        val json = prefs.getString(KEY_DEVELOPER, null) ?: return DeveloperProfile()
        val parsed = runCatching { developerAdapter.fromJson(json) }.getOrNull() ?: return DeveloperProfile()
        val normalizedName = if (parsed.fullName.isBlank() || parsed.fullName.contains("Saurav", ignoreCase = true)) {
            "Sourov Khan"
        } else {
            parsed.fullName
        }
        return parsed.copy(fullName = normalizedName)
    }

    @Synchronized
    fun saveCachedDeveloperProfile(profile: DeveloperProfile) {
        val normalized = if (profile.fullName.isBlank() || profile.fullName.contains("Saurav", ignoreCase = true)) {
            profile.copy(fullName = "Sourov Khan")
        } else {
            profile
        }
        prefs.edit().putString(KEY_DEVELOPER, developerAdapter.toJson(normalized)).apply()
    }

    @Synchronized
    fun getCachedAllVerification(): Boolean = prefs.getBoolean(KEY_ALL_VERIFICATION, false)

    @Synchronized
    fun saveCachedAllVerification(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALL_VERIFICATION, enabled).apply()
    }

    @Synchronized
    fun getLinkedMeasurementIds(userId: String): Set<String> {
        if (userId.isBlank()) return emptySet()
        return prefs.getStringSet(scopedKey(KEY_LINKED_MEASUREMENTS, userId), emptySet())?.toSet().orEmpty()
    }

    @Synchronized
    fun markMeasurementLinked(userId: String, measurementId: String) {
        if (userId.isBlank() || measurementId.isBlank()) return
        val updated = getLinkedMeasurementIds(userId).toMutableSet()
        updated.add(measurementId)
        prefs.edit().putStringSet(scopedKey(KEY_LINKED_MEASUREMENTS, userId), updated).apply()
    }

    @Synchronized
    fun remapLinkedMeasurementId(userId: String, oldId: String, newId: String) {
        if (userId.isBlank()) return
        val existing = getLinkedMeasurementIds(userId)
        if (!existing.contains(oldId)) return
        val updated = existing.toMutableSet()
        updated.remove(oldId)
        updated.add(newId)
        prefs.edit().putStringSet(scopedKey(KEY_LINKED_MEASUREMENTS, userId), updated).apply()
    }

    @Synchronized
    fun getCustomerPhones(userId: String): Map<String, String> {
        if (userId.isBlank()) return emptyMap()
        val json = prefs.getString(scopedKey(KEY_CUSTOMER_PHONES, userId), null) ?: return emptyMap()
        return runCatching { phoneMapAdapter.fromJson(json) }.getOrNull().orEmpty()
    }

    @Synchronized
    fun saveCustomerPhone(userId: String, ownerName: String, phone: String?) {
        if (userId.isBlank()) return
        val key = normalizeCustomerKey(ownerName)
        if (key.isBlank()) return
        val cleanPhone = phone?.trim().orEmpty()
        val current = getCustomerPhones(userId).toMutableMap()
        if (cleanPhone.isBlank()) {
            // Only remove if explicitly cleared? Keep existing if user didn't provide one on a later entry;
            // explicit edits call updateCustomerPhone when overwriting.
            return
        }
        current[key] = cleanPhone
        prefs.edit().putString(scopedKey(KEY_CUSTOMER_PHONES, userId), phoneMapAdapter.toJson(current)).apply()
    }

    @Synchronized
    fun setCustomerPhoneExplicit(userId: String, ownerName: String, phone: String?) {
        if (userId.isBlank()) return
        val key = normalizeCustomerKey(ownerName)
        if (key.isBlank()) return
        val cleanPhone = phone?.trim().orEmpty()
        val current = getCustomerPhones(userId).toMutableMap()
        if (cleanPhone.isBlank()) {
            current.remove(key)
        } else {
            current[key] = cleanPhone
        }
        prefs.edit().putString(scopedKey(KEY_CUSTOMER_PHONES, userId), phoneMapAdapter.toJson(current)).apply()
    }

    @Synchronized
    fun getPendingQueue(userId: String): List<PendingSyncItem> {
        if (userId.isBlank()) return emptyList()
        val json = prefs.getString(scopedKey(KEY_PENDING_QUEUE, userId), null) ?: return emptyList()
        return runCatching { pendingAdapter.fromJson(json) }
            .getOrNull()
            .orEmpty()
            .filter { it.userId.isBlank() || it.userId == userId }
    }

    @Synchronized
    fun savePendingQueue(userId: String, items: List<PendingSyncItem>) {
        if (userId.isBlank()) return
        val owned = items
            .filter { it.userId.isBlank() || it.userId == userId }
            .map { if (it.userId.isBlank()) it.copy(userId = userId) else it }
        prefs.edit().putString(scopedKey(KEY_PENDING_QUEUE, userId), pendingAdapter.toJson(owned)).apply()
    }

    @Synchronized
    fun enqueuePending(userId: String, item: PendingSyncItem) {
        if (userId.isBlank()) return
        val scopedItem = item.copy(userId = userId)
        val updated = getPendingQueue(userId) + scopedItem
        savePendingQueue(userId, updated)
    }

    @Synchronized
    fun removePendingByQueueId(userId: String, queueId: String) {
        if (userId.isBlank()) return
        val updated = getPendingQueue(userId).filterNot { it.queueId == queueId }
        savePendingQueue(userId, updated)
    }

    @Synchronized
    fun removePendingForLocalRecord(userId: String, localRecordId: String) {
        if (userId.isBlank()) return
        val updated = getPendingQueue(userId).filterNot {
            it.localRecordId == localRecordId ||
                it.settleEntryId == localRecordId ||
                it.targetEntryId == localRecordId
        }
        savePendingQueue(userId, updated)
    }

    @Synchronized
    fun remapPendingTargetIds(userId: String, oldId: String, newId: String) {
        if (userId.isBlank() || oldId.isBlank() || newId.isBlank() || oldId == newId) return
        val existing = getPendingQueue(userId)
        var changed = false
        val updated = existing.map { item ->
            var next = item
            if (next.targetEntryId == oldId) {
                next = next.copy(targetEntryId = newId)
                changed = true
            }
            if (next.settleEntryId == oldId) {
                next = next.copy(settleEntryId = newId)
                changed = true
            }
            next
        }
        if (changed) {
            savePendingQueue(userId, updated)
        }
    }

    /**
     * Clears synced caches for a specific user when needed while optionally preserving unsynced offline records.
     */
    @Synchronized
    fun clearUserDataCaches(userId: String, preservePendingOffline: Boolean = true) {
        if (userId.isBlank()) return
        if (!preservePendingOffline) {
            prefs.edit()
                .remove(scopedKey(KEY_USER_PROFILE, userId))
                .remove(scopedKey(KEY_ACCOUNTING, userId))
                .remove(scopedKey(KEY_FUEL, userId))
                .remove(scopedKey(KEY_LOCATIONS, userId))
                .remove(scopedKey(KEY_MEASUREMENTS, userId))
                .remove(scopedKey(KEY_LINKED_MEASUREMENTS, userId))
                .remove(scopedKey(KEY_CUSTOMER_PHONES, userId))
                .remove(scopedKey(KEY_PENDING_QUEUE, userId))
                .apply()
            return
        }
        // Keep only pending-sync local records and pending queue scoped safely to userId
        saveCachedAccounting(userId, getCachedAccounting(userId).filter { it.isPendingSync })
        saveCachedFuel(userId, getCachedFuel(userId).filter { it.isPendingSync })
        saveCachedMeasurements(userId, getCachedMeasurements(userId).filter { it.isPendingSync })
        prefs.edit()
            .remove(scopedKey(KEY_LOCATIONS, userId))
            .apply()
    }

    companion object {
        private const val KEY_USER_SCOPED_MIGRATED = "user_scoped_cache_migrated_v1"

        private const val LEGACY_KEY_USER_PROFILE = "cached_user_profile"
        private const val LEGACY_KEY_ACCOUNTING = "cached_accounting"
        private const val LEGACY_KEY_FUEL = "cached_fuel"
        private const val LEGACY_KEY_LOCATIONS = "cached_locations"
        private const val LEGACY_KEY_MEASUREMENTS = "cached_measurements"
        private const val LEGACY_KEY_LINKED_MEASUREMENTS = "linked_measurement_ids"
        private const val LEGACY_KEY_PENDING_QUEUE = "pending_sync_queue"

        private const val KEY_USER_PROFILE = "user_cached_profile"
        private const val KEY_ACCOUNTING = "user_cached_accounting"
        private const val KEY_FUEL = "user_cached_fuel"
        private const val KEY_LOCATIONS = "user_cached_locations"
        private const val KEY_MEASUREMENTS = "user_cached_measurements"
        private const val KEY_LINKED_MEASUREMENTS = "user_linked_measurements"
        private const val KEY_CUSTOMER_PHONES = "user_customer_phones"
        private const val KEY_PENDING_QUEUE = "user_pending_sync_queue"

        private const val KEY_DEVELOPER = "cached_developer"
        private const val KEY_ALL_VERIFICATION = "cached_all_verification"

        fun normalizeCustomerKey(ownerName: String): String =
            ownerName.trim().replace(Regex("\\s+"), " ").lowercase()
    }
}
