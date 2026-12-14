package com.example

import android.content.SharedPreferences
import com.example.data.local.OfflineCacheStore
import com.example.data.model.AccountStatus
import com.example.data.model.AccountingEntry
import com.example.data.model.CreateAccountingRequest
import com.example.data.model.FuelEntry
import com.example.data.model.PendingSyncItem
import com.example.data.model.PendingSyncType
import com.example.data.model.UpdateAccountingDueRequest
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UserIsolationAndSyncTest {

    private lateinit var prefs: InMemorySharedPreferences
    private lateinit var cacheStore: OfflineCacheStore

    @Before
    fun setup() {
        prefs = InMemorySharedPreferences()
        cacheStore = OfflineCacheStore(prefs)
    }

    @Test
    fun offlineCache_strictlyIsolatesUsersAndNewUserStartsBlank() {
        val userA = "user-uuid-a"
        val userB = "user-uuid-b"
        val userC = "user-uuid-c-new"

        val entryA = AccountingEntry(
            id = "acc-a-1",
            driverId = userA,
            driverName = "Driver A",
            ownerName = "Owner A",
            landAmount = 1.0,
            landUnit = "বিঘা",
            totalAmount = 500.0,
            paidAmount = 500.0,
            dueAmount = 0.0,
            paymentDate = "26-11-2026"
        )
        val fuelB = FuelEntry(
            id = "fuel-b-1",
            driverId = userB,
            driverName = "Driver B",
            liters = 15.0,
            costAmount = 1650.0,
            entryDate = "26-11-2026"
        )

        cacheStore.saveCachedAccounting(userA, listOf(entryA))
        cacheStore.saveCachedFuel(userB, listOf(fuelB))

        assertEquals(1, cacheStore.getCachedAccounting(userA).size)
        assertEquals("acc-a-1", cacheStore.getCachedAccounting(userA).first().id)

        // User B must never see User A's accounting data
        assertTrue(cacheStore.getCachedAccounting(userB).isEmpty())
        assertEquals(1, cacheStore.getCachedFuel(userB).size)
        assertTrue(cacheStore.getCachedFuel(userA).isEmpty())

        // Brand-new User C starts completely blank
        assertTrue(cacheStore.getCachedAccounting(userC).isEmpty())
        assertTrue(cacheStore.getCachedFuel(userC).isEmpty())
        assertTrue(cacheStore.getCachedMeasurements(userC).isEmpty())
        assertTrue(cacheStore.getCachedLocations(userC).isEmpty())
        assertTrue(cacheStore.getPendingQueue(userC).isEmpty())
        assertNull(cacheStore.getCachedUserProfile(userC))
    }

    @Test
    fun logoutAndSwitch_preservesPendingQueueUnderOriginalUserWithoutLeaking() {
        val userA = "user-uuid-a"
        val userB = "user-uuid-b"
        val localId = "local_11111111-1111-1111-1111-111111111111"

        val pendingLocal = AccountingEntry(
            id = localId,
            driverId = userA,
            driverName = "Driver A",
            ownerName = "Offline Farmer",
            landAmount = 2.0,
            landUnit = "বিঘা",
            totalAmount = 1000.0,
            paidAmount = 400.0,
            dueAmount = 600.0,
            paymentDate = "26-11-2026"
        )
        val syncedRemote = AccountingEntry(
            id = "22222222-2222-2222-2222-222222222222",
            driverId = userA,
            driverName = "Driver A",
            ownerName = "Synced Farmer",
            landAmount = 1.0,
            landUnit = "বিঘা",
            totalAmount = 500.0,
            paidAmount = 500.0,
            dueAmount = 0.0,
            paymentDate = "26-11-2026"
        )

        cacheStore.saveCachedAccounting(userA, listOf(pendingLocal, syncedRemote))
        cacheStore.enqueuePending(
            userA,
            PendingSyncItem(
                queueId = "q-1",
                userId = userA,
                type = PendingSyncType.CREATE_ACCOUNTING,
                localRecordId = localId,
                accountingRequest = CreateAccountingRequest(
                    id = "11111111-1111-1111-1111-111111111111",
                    driverId = userA,
                    driverName = "Driver A",
                    driverCode = "TR-01",
                    ownerName = "Offline Farmer",
                    landAmount = 2.0,
                    landUnit = "বিঘা",
                    legacyLandColumn = 40.0,
                    bighaEquivalent = 2.0,
                    ratePerBigha = 500.0,
                    totalAmount = 1000.0,
                    paidAmount = 400.0,
                    dueAmount = 600.0,
                    paymentStatus = "বাকি",
                    paymentDate = "26-11-2026",
                    entryTime = "10:00 AM",
                    note = ""
                )
            )
        )

        // Logout clears synced remote cache for userA while safely preserving userA's offline pending data
        cacheStore.clearUserDataCaches(userA, preservePendingOffline = true)

        assertTrue(cacheStore.getCachedAccounting(userB).isEmpty())
        assertTrue(cacheStore.getPendingQueue(userB).isEmpty())

        val remainingA = cacheStore.getCachedAccounting(userA)
        assertEquals(1, remainingA.size)
        assertEquals(localId, remainingA.first().id)
        assertEquals(1, cacheStore.getPendingQueue(userA).size)
    }

    @Test
    fun remapPendingTargetIds_rewritesLocalReferencesAfterCreateSync() {
        val userA = "user-uuid-a"
        val localId = "local_aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
        val remoteId = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"

        cacheStore.enqueuePending(
            userA,
            PendingSyncItem(
                queueId = "q-settle",
                userId = userA,
                type = PendingSyncType.SETTLE_DUE,
                settleEntryId = localId,
                settleRequest = UpdateAccountingDueRequest(
                    paidAmount = 1000.0,
                    dueAmount = 0.0,
                    paymentStatus = "পরিশোধ"
                )
            )
        )

        cacheStore.remapPendingTargetIds(userA, localId, remoteId)
        val updatedQueue = cacheStore.getPendingQueue(userA)
        assertEquals(1, updatedQueue.size)
        assertEquals(remoteId, updatedQueue.first().settleEntryId)
    }

    @Test
    fun legacyUnscopedKeys_areClearedOnStoreInitialization() {
        val legacyPrefs = InMemorySharedPreferences()
        legacyPrefs.edit()
            .putString("cached_accounting", "[{\"id\":\"leak\"}]")
            .putString("pending_sync_queue", "[{\"queueId\":\"leak-q\"}]")
            .apply()

        val freshStore = OfflineCacheStore(legacyPrefs)
        assertEquals(null, legacyPrefs.getString("cached_accounting", null))
        assertEquals(null, legacyPrefs.getString("pending_sync_queue", null))
        assertTrue(freshStore.getCachedAccounting("any-user").isEmpty())
    }

    @Test
    fun blockedProfileStatus_mapsCorrectlyPerUser() {
        val blocked = UserProfile(id = "u1", fullName = "Blocked Driver", accountStatus = "blocked")
        val approved = UserProfile(id = "u2", fullName = "Active Driver", accountStatus = "approved")
        assertEquals(AccountStatus.BLOCKED, blocked.statusEnum)
        assertEquals(AccountStatus.APPROVED, approved.statusEnum)
    }
}

private class InMemorySharedPreferences : SharedPreferences {
    private val map = linkedMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = map.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? = (map[key] as? String) ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (map[key] as? Set<String>)?.toMutableSet() ?: defValues
    override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
    override fun contains(key: String?): Boolean = map.containsKey(key)

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = linkedMapOf<String, Any?>()
        private val removals = linkedSetOf<String>()
        private var clearAll = false

        override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
            if (key != null) pending[key] = values?.toSet()
        }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
        override fun remove(key: String?) = apply { if (key != null) removals.add(key) }
        override fun clear() = apply { clearAll = true }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clearAll) map.clear()
            removals.forEach { map.remove(it) }
            pending.forEach { (k, v) ->
                if (v == null) map.remove(k) else map[k] = v
            }
        }
    }

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
}
