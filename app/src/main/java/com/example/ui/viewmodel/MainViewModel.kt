package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.OfflineCacheStore
import com.example.data.local.SessionStore
import com.example.data.model.AccountStatus
import com.example.data.model.AccountingEntry
import com.example.data.model.AppNotificationItem
import com.example.data.model.CreateAccountingRequest
import com.example.data.model.CreateFuelRequest
import com.example.data.model.CreateLandMeasurementRequest
import com.example.data.model.DeveloperProfile
import com.example.data.model.FuelEntry
import com.example.data.model.GpsCoordinate
import com.example.data.model.LandMeasurement
import com.example.data.model.LandUnit
import com.example.data.model.PortalRole
import com.example.data.model.TractorLocation
import com.example.data.model.UpdateAccountingEntryRequest
import com.example.data.model.UserProfile
import com.example.data.repository.RepoResult
import com.example.data.repository.TractorRepository
import com.example.ui.components.BengaliFormatters
import com.example.ui.voice.CashMemoReport
import com.example.ui.voice.CashMemoReportBuilder
import com.example.ui.voice.BengaliSpeechParser
import com.example.ui.voice.PendingLandEntryDraft
import com.example.ui.voice.TopEntryNotificationBanner
import com.example.ui.voice.VoiceAiEngine
import com.example.ui.voice.VoiceChatMessage
import com.example.ui.voice.VoiceIntentAction
import com.example.ui.voice.VoiceSender
import com.example.utils.SubscriptionCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

enum class AppPhase {
    SPLASH,
    AUTH,
    ADMIN_AUTH,
    ACCOUNT_GATE,
    BLOCKED,
    EXPIRED,
    MAIN_APP,
    ADMIN_PANEL
}

data class MainUiState(
    val appPhase: AppPhase = AppPhase.SPLASH,
    val selectedAuthPortal: PortalRole = PortalRole.DRIVER,
    val isSignUpMode: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isBackendConfigured: Boolean = false,
    val isOnlineNetwork: Boolean = true,
    val pendingSyncCount: Int = 0,
    val currentUser: UserProfile? = null,
    val accountingEntries: List<AccountingEntry> = emptyList(),
    val fuelEntries: List<FuelEntry> = emptyList(),
    val tractorLocations: List<TractorLocation> = emptyList(),
    val landMeasurements: List<LandMeasurement> = emptyList(),
    val linkedMeasurementIds: Set<String> = emptySet(),
    val customerPhones: Map<String, String> = emptyMap(),
    val developerProfile: DeveloperProfile = DeveloperProfile(),
    val adminAccounts: List<UserProfile> = emptyList(),
    val allVerificationEnabled: Boolean = false,
    val adminAccountExists: Boolean? = null,
    val isCheckingAdminSetup: Boolean = false,
    val ratePerBigha: Double = 500.0,
    val todayDate: String = BengaliFormatters.todayDateDdMmYyyy(),
    val selectedDashboardDate: String = BengaliFormatters.todayDateDdMmYyyy(),
    val isCustomDashboardDate: Boolean = false,
    val subscriptionClockMillis: Long = System.currentTimeMillis(),
    val isVoicePopupVisible: Boolean = false,
    val isVoiceBusy: Boolean = false,
    val isReturnVoiceEnabled: Boolean = true,
    val voiceChatMessages: List<VoiceChatMessage> = defaultVoiceWelcomeMessages(),
    val pendingVoiceLandDraft: PendingLandEntryDraft? = null,
    val lastVoiceReferencedCustomer: String? = null,
    val topNotificationBanner: TopEntryNotificationBanner? = null,
    val activeCashMemoReport: CashMemoReport? = null
) {
    val isViewingToday: Boolean
        get() = BengaliFormatters.isSameDate(selectedDashboardDate, todayDate)

    val todayAccountingEntries: List<AccountingEntry>
        get() = accountingEntries.filter { BengaliFormatters.isSameDate(it.effectiveDate, selectedDashboardDate) }

    val unlinkedTodayMeasurements: List<LandMeasurement>
        get() = landMeasurements.filter {
            BengaliFormatters.isSameDate(it.effectiveDate, selectedDashboardDate) && !linkedMeasurementIds.contains(it.id)
        }

    val unlinkedAllMeasurements: List<LandMeasurement>
        get() = landMeasurements.filter { !linkedMeasurementIds.contains(it.id) }

    val todayTotalKatha: Double
        get() = todayAccountingEntries.sumOf { it.kathaEquivalent } +
            unlinkedTodayMeasurements.sumOf { it.kathaEquivalent }

    val todayTotalBigha: Double
        get() = todayTotalKatha / 20.0

    val todayTotalAmount: Double
        get() = todayAccountingEntries.sumOf { it.totalAmount }

    val todayCashAmount: Double
        get() = todayAccountingEntries.sumOf { it.paidAmount }

    val todayDueAmount: Double
        get() = todayAccountingEntries.sumOf { it.dueAmount }

    val todayFuelLiters: Double
        get() = fuelEntries.filter { BengaliFormatters.isSameDate(it.effectiveDate, selectedDashboardDate) }.sumOf { it.liters }

    val totalAllKatha: Double
        get() = accountingEntries.sumOf { it.kathaEquivalent } +
            unlinkedAllMeasurements.sumOf { it.kathaEquivalent }

    val totalAllBigha: Double
        get() = totalAllKatha / 20.0

    val totalAllAmount: Double
        get() = accountingEntries.sumOf { it.totalAmount }

    val totalAllCash: Double
        get() = accountingEntries.sumOf { it.paidAmount }

    val totalAllDue: Double
        get() = accountingEntries.sumOf { it.dueAmount }

    val totalAllFuelLiters: Double
        get() = fuelEntries.sumOf { it.liters }

    val totalAllFuelCost: Double
        get() = fuelEntries.sumOf { it.costAmount }

    val notifications: List<AppNotificationItem>
        get() {
            val items = mutableListOf<AppNotificationItem>()
            accountingEntries.take(4).forEach { entry ->
                items.add(
                    AppNotificationItem(
                        id = "acc_${entry.id}",
                        title = "নতুন চাষের হিসাব • ${entry.ownerName}",
                        message = "${BengaliFormatters.formatBighaKatha(entry.kathaEquivalent)} • মোট ${BengaliFormatters.formatTaka(entry.totalAmount)} (${entry.paymentStatus})",
                        timeLabel = entry.effectiveDate
                    )
                )
            }
            fuelEntries.take(2).forEach { fuel ->
                val timePart = BengaliFormatters.extractTimeLabel(fuel.entryTime, fuel.createdAt)
                items.add(
                    AppNotificationItem(
                        id = "fuel_${fuel.id}",
                        title = "তেলের হিসাব যুক্ত হয়েছে",
                        message = "${BengaliFormatters.formatDecimal(fuel.liters)} লিটার • ${BengaliFormatters.formatTaka(fuel.costAmount)}",
                        timeLabel = if (timePart.isNotBlank()) "${fuel.effectiveDate} • $timePart" else fuel.effectiveDate
                    )
                )
            }
            tractorLocations.firstOrNull()?.let { loc ->
                items.add(
                    AppNotificationItem(
                        id = "loc_${loc.id}",
                        title = "ট্রাক্টরের অবস্থান আপডেট",
                        message = "${loc.driverName} (${loc.driverCode ?: "TR-01"}) অবস্থান আপডেট করেছেন",
                        timeLabel = BengaliFormatters.formatIsoTimeShort(loc.updatedAt)
                    )
                )
            }
            return items
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionStore = SessionStore(application.applicationContext)
    private val offlineCache = OfflineCacheStore(application.applicationContext)
    private val repository = TractorRepository(sessionStore, offlineCache)

    private val _uiState = MutableStateFlow(
        MainUiState(
            isBackendConfigured = repository.isBackendConfigured(),
            pendingSyncCount = 0,
            developerProfile = repository.getCachedDeveloperProfile(),
            allVerificationEnabled = repository.getCachedAllVerification()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var realtimeSyncJob: Job? = null
    private var statusPollJob: Job? = null
    private val voiceAiEngine by lazy { VoiceAiEngine() }
    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        registerNetworkMonitor()
        initializeApp()
    }

    private fun isCurrentlyConnected(): Boolean {
        val cm = connectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerNetworkMonitor() {
        val cm = connectivityManager ?: return
        _uiState.update { it.copy(isOnlineNetwork = isCurrentlyConnected()) }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _uiState.update { it.copy(isOnlineNetwork = true) }
                when (_uiState.value.appPhase) {
                    AppPhase.MAIN_APP -> syncPendingAndRefresh(silent = true)
                    AppPhase.BLOCKED, AppPhase.ACCOUNT_GATE, AppPhase.EXPIRED -> checkAccountStatusSilent()
                    else -> Unit
                }
            }

            override fun onLost(network: Network) {
                _uiState.update { it.copy(isOnlineNetwork = isCurrentlyConnected()) }
            }
        }
        networkCallback = callback
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    override fun onCleared() {
        super.onCleared()
        realtimeSyncJob?.cancel()
        statusPollJob?.cancel()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
    }

    private fun refreshClockDates(state: MainUiState): MainUiState {
        val currentDeviceDate = BengaliFormatters.todayDateDdMmYyyy()
        val nowMillis = System.currentTimeMillis()
        val updatedSelected = if (!state.isCustomDashboardDate) {
            currentDeviceDate
        } else {
            state.selectedDashboardDate
        }
        return state.copy(
            todayDate = currentDeviceDate,
            selectedDashboardDate = updatedSelected,
            subscriptionClockMillis = nowMillis
        )
    }

    fun selectDashboardDate(dateInput: String) {
        val normalized = BengaliFormatters.normalizeDateDdMmYyyy(dateInput)
        if (normalized.isBlank()) return
        val currentDeviceDate = BengaliFormatters.todayDateDdMmYyyy()
        val isCustom = !BengaliFormatters.isSameDate(normalized, currentDeviceDate)
        _uiState.update {
            it.copy(
                todayDate = currentDeviceDate,
                selectedDashboardDate = normalized,
                isCustomDashboardDate = isCustom
            )
        }
    }

    fun resetDashboardDateToToday() {
        val currentDeviceDate = BengaliFormatters.todayDateDdMmYyyy()
        _uiState.update {
            it.copy(
                todayDate = currentDeviceDate,
                selectedDashboardDate = currentDeviceDate,
                isCustomDashboardDate = false
            )
        }
    }

    fun onAppResumed() {
        _uiState.update { refreshClockDates(it) }
        val user = _uiState.value.currentUser
        if (_uiState.value.appPhase == AppPhase.MAIN_APP &&
            user != null &&
            user.portalRole != PortalRole.ADMIN &&
            SubscriptionCalculator.evaluate(user).isExpired
        ) {
            routeByProfile(user)
            return
        }
        if (!isCurrentlyConnected()) return
        when (_uiState.value.appPhase) {
            AppPhase.MAIN_APP -> syncPendingAndRefresh(silent = true)
            AppPhase.BLOCKED, AppPhase.ACCOUNT_GATE, AppPhase.EXPIRED -> checkAccountStatusSilent()
            else -> Unit
        }
    }

    private fun startRealtimeSyncLoop() {
        realtimeSyncJob?.cancel()
        realtimeSyncJob = viewModelScope.launch {
            while (isActive && _uiState.value.appPhase == AppPhase.MAIN_APP) {
                delay(12_000L)
                _uiState.update { refreshClockDates(it) }
                val currentUser = _uiState.value.currentUser
                if (currentUser != null &&
                    currentUser.portalRole != PortalRole.ADMIN &&
                    SubscriptionCalculator.evaluate(currentUser).isExpired
                ) {
                    routeByProfile(currentUser)
                    break
                }
                if (_uiState.value.appPhase == AppPhase.MAIN_APP && isCurrentlyConnected()) {
                    syncPendingAndRefresh(silent = true)
                }
            }
        }
    }

    private fun startStatusPollLoop() {
        statusPollJob?.cancel()
        statusPollJob = viewModelScope.launch {
            while (
                isActive &&
                (
                    _uiState.value.appPhase == AppPhase.BLOCKED ||
                        _uiState.value.appPhase == AppPhase.ACCOUNT_GATE ||
                        _uiState.value.appPhase == AppPhase.EXPIRED
                    )
            ) {
                delay(12_000L)
                if (isCurrentlyConnected()) {
                    checkAccountStatusSilent()
                }
            }
        }
    }

    private fun checkAccountStatusSilent() {
        val phase = _uiState.value.appPhase
        if (phase != AppPhase.BLOCKED && phase != AppPhase.ACCOUNT_GATE && phase != AppPhase.EXPIRED) return
        viewModelScope.launch {
            when (val res = repository.refreshCurrentProfile()) {
                is RepoResult.Success -> {
                    val latest = res.data
                    val existing = _uiState.value.currentUser
                    val currentStatus = existing?.statusEnum
                    val wasExpired = existing?.let { SubscriptionCalculator.evaluate(it).isExpired } ?: false
                    val isNowExpired = SubscriptionCalculator.evaluate(latest).isExpired
                    if (latest.statusEnum != currentStatus ||
                        latest.subscription?.expiryDate != existing?.subscription?.expiryDate ||
                        isNowExpired != wasExpired ||
                        (latest.statusEnum == AccountStatus.APPROVED && !isNowExpired && phase != AppPhase.MAIN_APP && phase != AppPhase.ADMIN_PANEL)
                    ) {
                        routeByProfile(latest)
                    }
                }
                is RepoResult.Error -> Unit
            }
        }
    }

    private fun initializeApp() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBackendConfigured = repository.isBackendConfigured(),
                    developerProfile = repository.getCachedDeveloperProfile()
                )
            }
            delay(1000L)
            when (val restored = repository.restoreSession()) {
                is RepoResult.Success -> {
                    val profile = restored.data
                    if (profile == null) {
                        _uiState.update { it.copy(appPhase = AppPhase.AUTH) }
                    } else {
                        routeByProfile(profile)
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update {
                        it.copy(
                            appPhase = AppPhase.AUTH,
                            errorMessage = null
                        )
                    }
                }
            }
        }
    }

    private fun routeByProfile(profile: UserProfile) {
        if (profile.statusEnum == AccountStatus.BLOCKED) {
            realtimeSyncJob?.cancel()
            _uiState.update { state ->
                MainUiState(
                    appPhase = AppPhase.BLOCKED,
                    selectedAuthPortal = state.selectedAuthPortal,
                    isBackendConfigured = state.isBackendConfigured,
                    isOnlineNetwork = state.isOnlineNetwork,
                    currentUser = profile,
                    developerProfile = state.developerProfile,
                    allVerificationEnabled = state.allVerificationEnabled
                )
            }
            startStatusPollLoop()
            return
        }

        when (profile.portalRole) {
            PortalRole.ADMIN -> {
                realtimeSyncJob?.cancel()
                if (profile.statusEnum == AccountStatus.APPROVED) {
                    statusPollJob?.cancel()
                    _uiState.update {
                        it.copy(
                            currentUser = profile,
                            appPhase = AppPhase.ADMIN_PANEL,
                            accountingEntries = emptyList(),
                            fuelEntries = emptyList(),
                            tractorLocations = emptyList(),
                            landMeasurements = emptyList(),
                            linkedMeasurementIds = emptySet(),
                            pendingSyncCount = 0,
                            errorMessage = null
                        )
                    }
                    loadAdminAccounts()
                    loadDeveloperProfile()
                } else {
                    _uiState.update {
                        it.copy(
                            currentUser = profile,
                            appPhase = AppPhase.ACCOUNT_GATE,
                            accountingEntries = emptyList(),
                            fuelEntries = emptyList(),
                            tractorLocations = emptyList(),
                            landMeasurements = emptyList(),
                            linkedMeasurementIds = emptySet(),
                            pendingSyncCount = 0
                        )
                    }
                    startStatusPollLoop()
                }
            }
            PortalRole.DRIVER, PortalRole.OWNER -> {
                if (profile.statusEnum == AccountStatus.APPROVED) {
                    val now = System.currentTimeMillis()
                    val subSnapshot = SubscriptionCalculator.evaluate(profile, now)
                    if (subSnapshot.isExpired) {
                        realtimeSyncJob?.cancel()
                        _uiState.update { state ->
                            state.copy(
                                currentUser = profile,
                                appPhase = AppPhase.EXPIRED,
                                subscriptionClockMillis = now,
                                accountingEntries = emptyList(),
                                fuelEntries = emptyList(),
                                tractorLocations = emptyList(),
                                landMeasurements = emptyList(),
                                linkedMeasurementIds = emptySet(),
                                pendingSyncCount = 0,
                                errorMessage = null
                            )
                        }
                        startStatusPollLoop()
                        return
                    }
                    statusPollJob?.cancel()
                    val userId = profile.id
                    viewModelScope.launch {
                        val savedRate = repository.getSavedRatePerBigha(userId)
                        _uiState.update { state ->
                            refreshClockDates(state).copy(
                                currentUser = profile,
                                appPhase = AppPhase.MAIN_APP,
                                ratePerBigha = savedRate,
                                accountingEntries = repository.getCachedAccountingEntries(userId),
                                fuelEntries = repository.getCachedFuelEntries(userId),
                                tractorLocations = repository.getCachedLocations(userId),
                                landMeasurements = repository.getCachedLandMeasurements(userId),
                                linkedMeasurementIds = repository.getLinkedMeasurementIds(userId),
                                customerPhones = repository.getCustomerPhones(userId),
                                developerProfile = repository.getCachedDeveloperProfile(),
                                pendingSyncCount = repository.getPendingSyncCount(userId),
                                errorMessage = null
                            )
                        }
                        syncPendingAndRefresh(silent = true)
                        startRealtimeSyncLoop()
                    }
                } else {
                    realtimeSyncJob?.cancel()
                    _uiState.update {
                        it.copy(
                            currentUser = profile,
                            appPhase = AppPhase.ACCOUNT_GATE,
                            accountingEntries = emptyList(),
                            fuelEntries = emptyList(),
                            tractorLocations = emptyList(),
                            landMeasurements = emptyList(),
                            linkedMeasurementIds = emptySet(),
                            pendingSyncCount = 0
                        )
                    }
                    startStatusPollLoop()
                }
            }
        }
    }

    fun openAdminLogin() {
        _uiState.update {
            it.copy(
                appPhase = AppPhase.ADMIN_AUTH,
                selectedAuthPortal = PortalRole.ADMIN,
                isSignUpMode = false,
                errorMessage = null,
                successMessage = null
            )
        }
        checkAdminSetupStatus()
    }

    fun backToUserLogin() {
        _uiState.update {
            it.copy(
                appPhase = AppPhase.AUTH,
                selectedAuthPortal = PortalRole.DRIVER,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun selectAuthPortal(portal: PortalRole) {
        val safePortal = if (portal == PortalRole.ADMIN) PortalRole.ADMIN else PortalRole.DRIVER
        _uiState.update {
            it.copy(
                selectedAuthPortal = safePortal,
                isSignUpMode = if (safePortal == PortalRole.ADMIN) false else it.isSignUpMode,
                errorMessage = null,
                successMessage = null
            )
        }
        if (safePortal == PortalRole.ADMIN) {
            checkAdminSetupStatus()
        }
    }

    fun checkAdminSetupStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingAdminSetup = true) }
            val exists = repository.hasAdminAccount()
            _uiState.update {
                it.copy(
                    isCheckingAdminSetup = false,
                    adminAccountExists = exists
                )
            }
        }
    }

    fun toggleAuthMode(isSignUp: Boolean) {
        _uiState.update {
            it.copy(
                isSignUpMode = isSignUp,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun signUp(fullName: String, phone: String, password: String) {
        val trimmedName = fullName.trim()
        val trimmedPhone = TractorRepository.convertIndicDigitsToAscii(phone).trim()
        val phoneDigitsCount = trimmedPhone.count { it in '0'..'9' }
        if (trimmedName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "অনুগ্রহ করে আপনার নাম লিখুন।") }
            return
        }
        if (phoneDigitsCount < 10) {
            _uiState.update { it.copy(errorMessage = "সঠিক ১১ সংখ্যার ফোন নম্বর লিখুন।") }
            return
        }
        if (password.length < 6) {
            _uiState.update { it.copy(errorMessage = "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।") }
            return
        }

        val role = PortalRole.DRIVER

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.signUpDriverOrOwner(trimmedName, trimmedPhone, password, role)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "অ্যাকাউন্ট সফলভাবে তৈরি হয়েছে।"
                        )
                    }
                    routeByProfile(res.data)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun signInDriverOrOwner(phone: String, password: String) {
        val trimmedPhone = TractorRepository.convertIndicDigitsToAscii(phone).trim()
        val phoneDigitsCount = trimmedPhone.count { it in '0'..'9' }
        if (!trimmedPhone.contains("@") && phoneDigitsCount < 10) {
            _uiState.update { it.copy(errorMessage = "সঠিক ফোন নম্বর লিখুন।") }
            return
        }
        if (password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "পাসওয়ার্ড লিখুন।") }
            return
        }
        val expectedRole = PortalRole.DRIVER
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.signInDriverOrOwner(trimmedPhone, password, expectedRole)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    routeByProfile(res.data)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun setupInitialAdmin(
        fullName: String,
        adminId: String,
        password: String,
        confirmPassword: String
    ) {
        val trimmedId = adminId.trim()
        val resolvedEmail = TractorRepository.normalizeAdminIdToEmail(trimmedId)
        if (trimmedId.length < 3 || resolvedEmail.isBlank()) {
            _uiState.update { it.copy(errorMessage = "সঠিক অ্যাডমিন আইডি (কমপক্ষে ৩ অক্ষর) অথবা ইমেইল লিখুন।") }
            return
        }
        if (password.length < 6) {
            _uiState.update { it.copy(errorMessage = "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।") }
            return
        }
        if (password != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "পাসওয়ার্ড দুটি মিলছে না।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.setupInitialAdmin(trimmedId, password, fullName)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            adminAccountExists = true,
                            successMessage = "অ্যাডমিন অ্যাকাউন্ট সফলভাবে সেট হয়েছে।"
                        )
                    }
                    routeByProfile(res.data)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun signInAdmin(adminId: String, password: String) {
        val trimmedId = adminId.trim()
        val resolvedEmail = TractorRepository.normalizeAdminIdToEmail(trimmedId)
        if (trimmedId.length < 3 || resolvedEmail.isBlank()) {
            _uiState.update { it.copy(errorMessage = "সঠিক অ্যাডমিন আইডি লিখুন।") }
            return
        }
        if (password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "অ্যাডমিন পাসওয়ার্ড লিখুন।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.signInAdmin(trimmedId, password)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    routeByProfile(res.data)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun refreshAccountStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.refreshCurrentProfile()) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    routeByProfile(res.data)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun loadDashboardData() {
        syncPendingAndRefresh(silent = false)
    }

    fun syncPendingAndRefresh(silent: Boolean) {
        val activeUserId = _uiState.value.currentUser?.id ?: return
        if (_uiState.value.appPhase != AppPhase.MAIN_APP) return

        viewModelScope.launch {
            if (!silent) {
                _uiState.update {
                    refreshClockDates(it).copy(isRefreshing = true)
                }
            } else {
                _uiState.update { refreshClockDates(it) }
            }

            // Verify live account status and subscription expiry so admin blocks or expiry take effect immediately
            var latestProfileForState = _uiState.value.currentUser
            val profileRes = repository.refreshCurrentProfile()
            if (profileRes is RepoResult.Success) {
                val latestProfile = profileRes.data
                if (latestProfile.id != activeUserId) return@launch
                if (latestProfile.statusEnum != AccountStatus.APPROVED ||
                    SubscriptionCalculator.evaluate(latestProfile).isExpired
                ) {
                    routeByProfile(latestProfile)
                    return@launch
                }
                latestProfileForState = latestProfile
            } else if (latestProfileForState != null && SubscriptionCalculator.evaluate(latestProfileForState).isExpired) {
                routeByProfile(latestProfileForState)
                return@launch
            }

            repository.syncPendingQueue()
            val accDeferred = async { repository.getAccountingEntries() }
            val fuelDeferred = async { repository.getFuelEntries() }
            val locDeferred = async { repository.getTractorLocations() }
            val measDeferred = async { repository.getLandMeasurements() }
            val devDeferred = async { repository.getDeveloperProfile() }

            val accRes = accDeferred.await()
            val fuelRes = fuelDeferred.await()
            val locRes = locDeferred.await()
            val measRes = measDeferred.await()
            val devProfile = devDeferred.await()

            if (_uiState.value.currentUser?.id != activeUserId || _uiState.value.appPhase != AppPhase.MAIN_APP) {
                return@launch
            }

            _uiState.update { state ->
                var error: String? = null
                val accList = if (accRes is RepoResult.Success) accRes.data else {
                    if (!silent) error = (accRes as RepoResult.Error).message
                    state.accountingEntries
                }
                val fuelList = if (fuelRes is RepoResult.Success) fuelRes.data else {
                    if (!silent && error == null) error = (fuelRes as RepoResult.Error).message
                    state.fuelEntries
                }
                val locList = if (locRes is RepoResult.Success) locRes.data else state.tractorLocations
                val measList = if (measRes is RepoResult.Success) measRes.data else state.landMeasurements

                state.copy(
                    isRefreshing = false,
                    currentUser = latestProfileForState ?: state.currentUser,
                    subscriptionClockMillis = System.currentTimeMillis(),
                    accountingEntries = accList,
                    fuelEntries = fuelList,
                    tractorLocations = locList,
                    landMeasurements = measList,
                    linkedMeasurementIds = repository.getLinkedMeasurementIds(activeUserId),
                    customerPhones = repository.getCustomerPhones(activeUserId),
                    developerProfile = devProfile,
                    pendingSyncCount = repository.getPendingSyncCount(activeUserId),
                    errorMessage = error
                )
            }
        }
    }

    fun createAccountingEntry(
        ownerName: String,
        ownerPhone: String = "",
        bighaCount: Double,
        kathaCount: Double,
        ratePerBigha: Double,
        totalAmount: Double,
        paidAmount: Double,
        paymentDate: String,
        note: String,
        linkedMeasurementId: String? = null,
        onSuccess: () -> Unit
    ) {
        val user = _uiState.value.currentUser ?: return
        if (ownerName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "মালিকের নাম লিখুন।") }
            return
        }
        val totalKatha = (bighaCount.coerceAtLeast(0.0) * 20.0) + kathaCount.coerceAtLeast(0.0)
        if (totalKatha <= 0.0 || totalAmount <= 0.0) {
            _uiState.update { it.copy(errorMessage = "সঠিক বিঘা/কাঠা ও টাকার অঙ্ক লিখুন।") }
            return
        }

        val bighaEquivalent = ((totalKatha / 20.0) * 10000.0).roundToLong() / 10000.0
        val clampedPaid = paidAmount.coerceIn(0.0, totalAmount)
        val dueAmount = (totalAmount - clampedPaid).coerceAtLeast(0.0)
        val paymentStatus = if (dueAmount <= 0.0) "পরিশোধ" else "বাকি"
        val currentTime = BengaliFormatters.nowTimeFormatted()
        val normalizedDate = BengaliFormatters.normalizeDateDdMmYyyy(paymentDate)
        val cleanPhone = TractorRepository.sanitizeDialablePhone(ownerPhone)

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.saveRatePerBigha(user.id, ratePerBigha)
            val request = CreateAccountingRequest(
                driverId = user.id,
                driverName = user.fullName,
                driverCode = user.driverCode ?: "TR-01",
                ownerName = ownerName.trim(),
                ownerPhone = cleanPhone,
                landAmount = bighaEquivalent,
                landUnit = LandUnit.BIGHA.label,
                legacyLandColumn = (totalKatha * 100.0).roundToLong() / 100.0,
                bighaEquivalent = bighaEquivalent,
                ratePerBigha = ratePerBigha,
                totalAmount = totalAmount,
                paidAmount = clampedPaid,
                dueAmount = dueAmount,
                paymentStatus = paymentStatus,
                paymentDate = normalizedDate,
                entryTime = currentTime,
                note = note.trim()
            )
            when (val res = repository.createAccountingEntry(request)) {
                is RepoResult.Success -> {
                    if (!linkedMeasurementId.isNullOrBlank()) {
                        repository.markMeasurementLinked(user.id, linkedMeasurementId)
                    }
                    _uiState.update { state ->
                        val updatedEntries = listOf(res.data) + state.accountingEntries.filterNot { existing -> existing.id == res.data.id }
                        val userEntries = updatedEntries.filter {
                            it.ownerName.equals(res.data.ownerName, ignoreCase = true)
                        }
                        val memo = CashMemoReportBuilder.buildReport(
                            title = "${res.data.ownerName} — ক্যাশ মেমো",
                            entries = userEntries.ifEmpty { listOf(res.data) },
                            customerFilter = res.data.ownerName,
                            dateRangeLabel = res.data.effectiveDate,
                            driverName = user.fullName,
                            driverCode = user.driverCode ?: "TR-01",
                            ratePerBigha = ratePerBigha
                        )
                        refreshClockDates(state).copy(
                            isLoading = false,
                            ratePerBigha = ratePerBigha,
                            accountingEntries = updatedEntries,
                            linkedMeasurementIds = repository.getLinkedMeasurementIds(user.id),
                            customerPhones = repository.getCustomerPhones(user.id),
                            pendingSyncCount = repository.getPendingSyncCount(user.id),
                            successMessage = "হিসাব সফলভাবে সংরক্ষণ করা হয়েছে।",
                            topNotificationBanner = TopEntryNotificationBanner(
                                title = "এন্ট্রি সংরক্ষিত • ${res.data.ownerName}",
                                subtitle = "${BengaliFormatters.formatBighaKatha(res.data.kathaEquivalent)} • মোট ${BengaliFormatters.formatTaka(res.data.totalAmount)}",
                                report = memo
                            )
                        )
                    }
                    onSuccess()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun updateAccountingEntry(
        entry: AccountingEntry,
        ownerName: String,
        ownerPhone: String = entry.ownerPhone.orEmpty(),
        bighaCount: Double,
        kathaCount: Double,
        ratePerBigha: Double,
        totalAmount: Double,
        paidAmount: Double,
        paymentDate: String,
        note: String,
        onSuccess: () -> Unit
    ) {
        val user = _uiState.value.currentUser ?: return
        if (ownerName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "মালিকের নাম লিখুন।") }
            return
        }
        val totalKatha = (bighaCount.coerceAtLeast(0.0) * 20.0) + kathaCount.coerceAtLeast(0.0)
        if (totalKatha <= 0.0 || totalAmount <= 0.0) {
            _uiState.update { it.copy(errorMessage = "সঠিক বিঘা/কাঠা ও টাকার অঙ্ক লিখুন।") }
            return
        }

        val bighaEquivalent = ((totalKatha / 20.0) * 10000.0).roundToLong() / 10000.0
        val clampedPaid = paidAmount.coerceIn(0.0, totalAmount)
        val dueAmount = (totalAmount - clampedPaid).coerceAtLeast(0.0)
        val paymentStatus = if (dueAmount <= 0.0) "পরিশোধ" else "বাকি"
        val normalizedDate = BengaliFormatters.normalizeDateDdMmYyyy(paymentDate)
        val cleanPhone = TractorRepository.sanitizeDialablePhone(ownerPhone)

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.saveRatePerBigha(user.id, ratePerBigha)
            val request = UpdateAccountingEntryRequest(
                ownerName = ownerName.trim(),
                ownerPhone = cleanPhone,
                landAmount = bighaEquivalent,
                landUnit = LandUnit.BIGHA.label,
                legacyLandColumn = (totalKatha * 100.0).roundToLong() / 100.0,
                bighaEquivalent = bighaEquivalent,
                ratePerBigha = ratePerBigha,
                totalAmount = totalAmount,
                paidAmount = clampedPaid,
                dueAmount = dueAmount,
                paymentStatus = paymentStatus,
                paymentDate = normalizedDate,
                note = note.trim()
            )
            when (val res = repository.updateAccountingEntry(entry, request)) {
                is RepoResult.Success -> {
                    val refreshedPhones = repository.getCustomerPhones(user.id)
                    val customerKey = OfflineCacheStore.normalizeCustomerKey(res.data.ownerName)
                    _uiState.update { state ->
                        refreshClockDates(state).copy(
                            isLoading = false,
                            ratePerBigha = ratePerBigha,
                            accountingEntries = state.accountingEntries.map {
                                when {
                                    it.id == entry.id -> res.data
                                    OfflineCacheStore.normalizeCustomerKey(it.ownerName) == customerKey ->
                                        it.copy(ownerPhone = cleanPhone.ifBlank { null })
                                    else -> it
                                }
                            },
                            customerPhones = refreshedPhones,
                            pendingSyncCount = repository.getPendingSyncCount(user.id),
                            successMessage = "হিসাব সফলভাবে আপডেট হয়েছে।"
                        )
                    }
                    onSuccess()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun deleteAccountingEntry(entry: AccountingEntry) {
        val userId = _uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            _uiState.update { state ->
                refreshClockDates(state).copy(
                    isLoading = true,
                    errorMessage = null,
                    accountingEntries = state.accountingEntries.filterNot { it.id == entry.id }
                )
            }
            when (val res = repository.deleteAccountingEntry(entry)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingSyncCount = repository.getPendingSyncCount(userId),
                            successMessage = "হিসাব মুছে ফেলা হয়েছে।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            accountingEntries = repository.getCachedAccountingEntries(userId),
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun deleteFuelEntry(fuel: FuelEntry) {
        val userId = _uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            _uiState.update { state ->
                refreshClockDates(state).copy(
                    isLoading = true,
                    errorMessage = null,
                    fuelEntries = state.fuelEntries.filterNot { it.id == fuel.id }
                )
            }
            when (val res = repository.deleteFuelEntry(fuel)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingSyncCount = repository.getPendingSyncCount(userId),
                            successMessage = "তেলের হিসাব মুছে ফেলা হয়েছে।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            fuelEntries = repository.getCachedFuelEntries(userId),
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun deleteLandMeasurement(measurement: LandMeasurement) {
        val userId = _uiState.value.currentUser?.id ?: return
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = true,
                    errorMessage = null,
                    landMeasurements = state.landMeasurements.filterNot { it.id == measurement.id }
                )
            }
            when (val res = repository.deleteLandMeasurement(measurement)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingSyncCount = repository.getPendingSyncCount(userId),
                            successMessage = "জমির পরিমাপ মুছে ফেলা হয়েছে।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            landMeasurements = repository.getCachedLandMeasurements(userId),
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun settleDuePayment(entry: AccountingEntry, additionalPayment: Double) {
        val userId = _uiState.value.currentUser?.id ?: return
        if (additionalPayment <= 0.0) {
            _uiState.update { it.copy(errorMessage = "সঠিক জমার পরিমাণ লিখুন।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.settleDuePayment(entry, additionalPayment)) {
                is RepoResult.Success -> {
                    _uiState.update { state ->
                        refreshClockDates(state).copy(
                            isLoading = false,
                            accountingEntries = state.accountingEntries.map {
                                if (it.id == entry.id) res.data else it
                            },
                            pendingSyncCount = repository.getPendingSyncCount(userId),
                            successMessage = "বাকি টাকা সফলভাবে আপডেট হয়েছে।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun settleCustomerDue(ownerName: String, additionalPayment: Double) {
        val userId = _uiState.value.currentUser?.id ?: return
        if (additionalPayment <= 0.0) {
            _uiState.update { it.copy(errorMessage = "সঠিক জমার পরিমাণ লিখুন।") }
            return
        }
        val matchingOpen = findCustomerEntries(_uiState.value.accountingEntries, ownerName)
            .filter { it.dueAmount > 0.0 }
            .reversed()
        if (matchingOpen.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "এই কাস্টমারের কোনো বাকি টাকা নেই।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            var remaining = additionalPayment
            var updatedEntries = _uiState.value.accountingEntries
            for (entry in matchingOpen) {
                if (remaining <= 0.0) break
                val payPart = remaining.coerceAtMost(entry.dueAmount)
                when (val res = repository.settleDuePayment(entry, payPart)) {
                    is RepoResult.Success -> {
                        updatedEntries = updatedEntries.map { if (it.id == entry.id) res.data else it }
                        remaining -= payPart
                    }
                    is RepoResult.Error -> {
                        _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                        return@launch
                    }
                }
            }
            _uiState.update { state ->
                refreshClockDates(state).copy(
                    isLoading = false,
                    accountingEntries = updatedEntries,
                    pendingSyncCount = repository.getPendingSyncCount(userId),
                    successMessage = "${ownerName.trim()}-এর বাকি টাকা আপডেট হয়েছে।"
                )
            }
        }
    }

    fun saveCustomerPhone(ownerName: String, rawPhone: String) {
        val userId = _uiState.value.currentUser?.id ?: return
        val cleanName = ownerName.trim()
        if (cleanName.isBlank()) return
        val cleanPhone = TractorRepository.sanitizeDialablePhone(rawPhone)
        val customerKey = OfflineCacheStore.normalizeCustomerKey(cleanName)

        repository.setCustomerPhoneExplicit(userId, cleanName, cleanPhone)
        val latestSyncedEntry = findCustomerEntries(_uiState.value.accountingEntries, cleanName)
            .firstOrNull { !it.isPendingSync }

        _uiState.update { state ->
            state.copy(
                customerPhones = repository.getCustomerPhones(userId),
                accountingEntries = state.accountingEntries.map { entry ->
                    if (OfflineCacheStore.normalizeCustomerKey(entry.ownerName) == customerKey) {
                        entry.copy(ownerPhone = cleanPhone.ifBlank { null })
                    } else entry
                },
                successMessage = if (cleanPhone.isNotBlank()) {
                    "$cleanName-এর ফোন নম্বর সংরক্ষিত হয়েছে।"
                } else {
                    "$cleanName-এর ফোন নম্বর মুছে ফেলা হয়েছে।"
                }
            )
        }

        viewModelScope.launch {
            repository.updateCustomerPhoneForEntries(
                userId = userId,
                ownerName = cleanName,
                rawPhone = cleanPhone,
                latestSyncedEntry = latestSyncedEntry
            )
            _uiState.update { state ->
                state.copy(
                    customerPhones = repository.getCustomerPhones(userId),
                    pendingSyncCount = repository.getPendingSyncCount(userId)
                )
            }
        }
    }

    fun createFuelEntry(
        liters: Double,
        costAmount: Double,
        entryDate: String,
        entryTime: String,
        note: String,
        onSuccess: () -> Unit
    ) {
        val user = _uiState.value.currentUser ?: return
        if (liters <= 0.0) {
            _uiState.update { it.copy(errorMessage = "তেলের পরিমাণ (লিটার) লিখুন।") }
            return
        }
        val safeTime = entryTime.trim().ifBlank { BengaliFormatters.nowTimeFormatted() }
        val normalizedDate = BengaliFormatters.normalizeDateDdMmYyyy(entryDate)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val request = CreateFuelRequest(
                driverId = user.id,
                driverName = user.fullName,
                liters = liters,
                costAmount = costAmount.coerceAtLeast(0.0),
                entryDate = normalizedDate,
                entryTime = safeTime,
                note = note.trim()
            )
            when (val res = repository.createFuelEntry(request)) {
                is RepoResult.Success -> {
                    _uiState.update { state ->
                        val updatedFuel = listOf(res.data) + state.fuelEntries.filterNot { existing -> existing.id == res.data.id }
                        val todayEntries = state.accountingEntries.filter {
                            BengaliFormatters.isSameDate(it.effectiveDate, res.data.effectiveDate)
                        }
                        val memo = CashMemoReportBuilder.buildReport(
                            title = "দৈনিক ট্রেড ও তেলের ক্যাশ মেমো",
                            entries = todayEntries,
                            fuelEntries = listOf(res.data),
                            dateRangeLabel = res.data.effectiveDate,
                            driverName = user.fullName,
                            driverCode = user.driverCode ?: "TR-01",
                            ratePerBigha = state.ratePerBigha
                        )
                        refreshClockDates(state).copy(
                            isLoading = false,
                            fuelEntries = updatedFuel,
                            pendingSyncCount = repository.getPendingSyncCount(user.id),
                            successMessage = "হিসাব সংরক্ষণ করা হয়েছে।",
                            topNotificationBanner = TopEntryNotificationBanner(
                                title = "ট্রেড / তেল এন্ট্রি • ${BengaliFormatters.formatTaka(res.data.costAmount)}",
                                subtitle = "${res.data.effectiveDate} • ${res.data.note ?: "নতুন এন্ট্রি"}",
                                report = memo
                            )
                        )
                    }
                    onSuccess()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun saveLandMeasurement(
        points: List<GpsCoordinate>,
        areaKatha: Double,
        areaSqMeters: Double,
        perimeterMeters: Double,
        startedAt: String,
        endedAt: String,
        note: String,
        onSuccess: (LandMeasurement) -> Unit
    ) {
        val user = _uiState.value.currentUser ?: return
        if (points.size < 3 || areaKatha <= 0.0) {
            _uiState.update { it.copy(errorMessage = "সঠিক পরিমাপের জন্য কমপক্ষে ৩টি জিপিএস সীমানা বিন্দু প্রয়োজন।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val request = CreateLandMeasurementRequest(
                driverId = user.id,
                driverName = user.fullName,
                driverCode = user.driverCode ?: "TR-01",
                rawMeasuredAmount = areaKatha,
                areaSqMeters = areaSqMeters,
                perimeterMeters = perimeterMeters,
                pointCount = points.size,
                boundaryPoints = points,
                startedAt = startedAt,
                endedAt = endedAt,
                measuredDate = BengaliFormatters.todayDateDdMmYyyy(),
                note = note.trim()
            )
            when (val res = repository.createLandMeasurement(request)) {
                is RepoResult.Success -> {
                    _uiState.update { state ->
                        refreshClockDates(state).copy(
                            isLoading = false,
                            landMeasurements = listOf(res.data) + state.landMeasurements.filterNot { existing -> existing.id == res.data.id },
                            pendingSyncCount = repository.getPendingSyncCount(user.id),
                            successMessage = "জমির পরিমাপ (${BengaliFormatters.formatBighaKatha(res.data.kathaEquivalent)}) সংরক্ষণ করা হয়েছে।"
                        )
                    }
                    onSuccess(res.data)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun loadDeveloperProfile() {
        viewModelScope.launch {
            val profile = repository.getDeveloperProfile()
            _uiState.update { it.copy(developerProfile = profile) }
        }
    }

    fun uploadDeveloperPhoto(uri: Uri) {
        val currentRole = _uiState.value.currentUser?.portalRole
        if (currentRole != PortalRole.ADMIN) {
            _uiState.update { it.copy(errorMessage = "শুধুমাত্র অ্যাডমিন ডেভেলপারের ছবি পরিবর্তন করতে পারবেন।") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.uploadDeveloperPhoto(getApplication(), uri)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            developerProfile = res.data,
                            successMessage = "ডেভেলপারের ছবি সফলভাবে আপডেট হয়েছে।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun updateMyLocation(latitude: Double, longitude: Double, placeLabel: String) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.updateMyTractorLocation(user, latitude, longitude, placeLabel)) {
                is RepoResult.Success -> {
                    _uiState.update { state ->
                        val others = state.tractorLocations.filterNot { it.driverId == user.id }
                        state.copy(
                            isLoading = false,
                            tractorLocations = listOf(res.data) + others,
                            pendingSyncCount = repository.getPendingSyncCount(user.id),
                            successMessage = "ট্রাক্টরের বর্তমান অবস্থান আপডেট হয়েছে।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun updateMyLocationSilent(latitude: Double, longitude: Double, placeLabel: String) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.updateMyTractorLocation(user, latitude, longitude, placeLabel)) {
                is RepoResult.Success -> {
                    _uiState.update { state ->
                        val others = state.tractorLocations.filterNot { it.driverId == user.id }
                        state.copy(
                            tractorLocations = listOf(res.data) + others,
                            pendingSyncCount = repository.getPendingSyncCount(user.id)
                        )
                    }
                }
                is RepoResult.Error -> {
                    // Silent background GPS update: keep UI undisturbed
                }
            }
        }
    }

    fun updateProfileDriverCode(newCode: String) {
        val user = _uiState.value.currentUser ?: return
        val cleaned = newCode.trim()
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = repository.updateProfilePreferences(user.id, driverCode = cleaned)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = res.data,
                            successMessage = "ড্রাইভার নম্বর আপডেট হয়েছে।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun toggleOnlineStatus(isOnline: Boolean) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.updateProfilePreferences(user.id, isOnline = isOnline)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(currentUser = res.data) }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(errorMessage = res.message) }
                }
            }
        }
    }

    // --- Admin Panel ---

    fun loadAdminAccounts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            val accountsDeferred = async { repository.getManageableAccounts() }
            val verificationDeferred = async { repository.getAllVerificationEnabled() }
            val res = accountsDeferred.await()
            val allVerify = verificationDeferred.await()
            when (res) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            subscriptionClockMillis = System.currentTimeMillis(),
                            adminAccounts = res.data,
                            allVerificationEnabled = allVerify
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            allVerificationEnabled = allVerify,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun toggleAllVerification(enabled: Boolean) {
        viewModelScope.launch {
            val previous = _uiState.value.allVerificationEnabled
            _uiState.update { it.copy(isLoading = true, allVerificationEnabled = enabled, errorMessage = null) }
            when (val res = repository.setAllVerificationEnabled(enabled)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            allVerificationEnabled = res.data,
                            successMessage = if (res.data) {
                                "অল ভেরিফিকেশন চালু হয়েছে — নতুন ড্রাইভার স্বয়ংক্রিয়ভাবে অনুমোদিত হবে।"
                            } else {
                                "অল ভেরিফিকেশন বন্ধ হয়েছে — নতুন অ্যাকাউন্ট অনুমোদনের অপেক্ষায় থাকবে।"
                            }
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            allVerificationEnabled = previous,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun updateAccountStatus(userId: String, newStatus: AccountStatus) {
        val wasPending = _uiState.value.adminAccounts
            .firstOrNull { it.id == userId }
            ?.statusEnum == AccountStatus.PENDING
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.updateAccountStatus(userId, newStatus, startFreshIfPending = wasPending)) {
                is RepoResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            adminAccounts = state.adminAccounts.map { existing ->
                                if (existing.id == userId) {
                                    res.data.copy(subscription = res.data.subscription ?: existing.subscription)
                                } else {
                                    existing
                                }
                            },
                            successMessage = "স্ট্যাটাস '${newStatus.bengaliLabel}' করা হয়েছে।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun renewUserAccount(account: UserProfile) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.renewUserSubscription(account)) {
                is RepoResult.Success -> {
                    val now = System.currentTimeMillis()
                    val snapshot = SubscriptionCalculator.evaluate(res.data, now)
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            subscriptionClockMillis = now,
                            adminAccounts = state.adminAccounts.map { existing ->
                                if (existing.id == account.id) res.data else existing
                            },
                            successMessage = "${account.fullName}-এর অ্যাকাউন্ট ১ বছরের জন্য রিনিউ হয়েছে (${snapshot.expiryDateDisplay})।"
                        )
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun updateAdminCredentials(
        newEmail: String,
        newPassword: String,
        confirmPassword: String,
        onSuccess: () -> Unit
    ) {
        val trimmedEmail = newEmail.trim()
        if (trimmedEmail.isBlank() && newPassword.isBlank()) {
            _uiState.update { it.copy(errorMessage = "নতুন অ্যাডমিন আইডি অথবা নতুন পাসওয়ার্ড লিখুন।") }
            return
        }
        if (trimmedEmail.isNotBlank() && (trimmedEmail.length < 3 || TractorRepository.normalizeAdminIdToEmail(trimmedEmail).isBlank())) {
            _uiState.update { it.copy(errorMessage = "সঠিক অ্যাডমিন আইডি (কমপক্ষে ৩ অক্ষর) অথবা ইমেইল লিখুন।") }
            return
        }
        if (newPassword.isNotBlank()) {
            if (newPassword.length < 6) {
                _uiState.update { it.copy(errorMessage = "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।") }
                return
            }
            if (newPassword != confirmPassword) {
                _uiState.update { it.copy(errorMessage = "পাসওয়ার্ড দুটি মিলছে না।") }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.updateAdminCredentials(trimmedEmail, newPassword)) {
                is RepoResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = res.data,
                            successMessage = "অ্যাডমিন আইডি ও পাসওয়ার্ড সফলভাবে আপডেট হয়েছে।"
                        )
                    }
                    onSuccess()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun openVoiceAssistant() {
        _uiState.update { it.copy(isVoicePopupVisible = true) }
    }

    fun closeVoiceAssistant() {
        _uiState.update { it.copy(isVoicePopupVisible = false) }
    }

    fun toggleReturnVoice() {
        _uiState.update { it.copy(isReturnVoiceEnabled = !it.isReturnVoiceEnabled) }
    }

    fun openCashMemoReport(report: CashMemoReport) {
        _uiState.update { it.copy(activeCashMemoReport = report) }
    }

    fun closeCashMemoReport() {
        _uiState.update { it.copy(activeCashMemoReport = null) }
    }

    fun dismissTopNotificationBanner() {
        _uiState.update { it.copy(topNotificationBanner = null) }
    }

    fun submitVoiceTextCommand(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank()) return

        _uiState.update { state ->
            state.copy(
                voiceChatMessages = state.voiceChatMessages + VoiceChatMessage(
                    sender = VoiceSender.USER,
                    text = text
                ),
                isVoiceBusy = true
            )
        }

        viewModelScope.launch {
            try {
                val snapshotState = _uiState.value
                val knownCustomers = snapshotState.accountingEntries
                    .map { it.ownerName.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()

                // Ultra-fast <2ms local parser first, then Firebase AI Logic Gemini streaming failover
                val fastAction = BengaliSpeechParser.tryParseFast(
                    rawText = text,
                    pendingDraft = snapshotState.pendingVoiceLandDraft,
                    knownCustomers = knownCustomers,
                    lastReferencedCustomer = snapshotState.lastVoiceReferencedCustomer
                )

                val resolvedAction = fastAction ?: voiceAiEngine.interpretTextWithGemini(
                    userText = text,
                    ratePerBigha = snapshotState.ratePerBigha,
                    pendingDraft = snapshotState.pendingVoiceLandDraft,
                    entries = snapshotState.accountingEntries,
                    fuelEntries = snapshotState.fuelEntries,
                    todayDate = snapshotState.todayDate,
                    lastReferencedCustomer = snapshotState.lastVoiceReferencedCustomer,
                    chatHistory = snapshotState.voiceChatMessages
                )

                executeVoiceAction(resolvedAction)
            } catch (e: TimeoutCancellationException) {
                appendVoiceError("রেসপন্স করতে সময় বেশি লেগেছে। অনুগ্রহ করে আবার বলুন বা লিখুন।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                appendVoiceError(
                    "ভয়েস প্রসেস করতে সমস্যা হয়েছে: ${e.localizedMessage ?: "নেটওয়ার্ক যাচাই করুন"}"
                )
            }
        }
    }

    fun submitVoiceAudioBytes(audioBytes: ByteArray, mimeType: String) {
        if (audioBytes.isEmpty()) return

        _uiState.update { state ->
            state.copy(
                voiceChatMessages = state.voiceChatMessages + VoiceChatMessage(
                    sender = VoiceSender.USER,
                    text = "ভয়েস বার্তা প্রসেস হচ্ছে..."
                ),
                isVoiceBusy = true
            )
        }

        viewModelScope.launch {
            try {
                val snapshotState = _uiState.value
                val (transcript, action) = voiceAiEngine.interpretAudioWithGemini(
                    audioBytes = audioBytes,
                    mimeType = mimeType,
                    ratePerBigha = snapshotState.ratePerBigha,
                    pendingDraft = snapshotState.pendingVoiceLandDraft,
                    entries = snapshotState.accountingEntries,
                    fuelEntries = snapshotState.fuelEntries,
                    todayDate = snapshotState.todayDate,
                    lastReferencedCustomer = snapshotState.lastVoiceReferencedCustomer,
                    chatHistory = snapshotState.voiceChatMessages
                )
                // Replace placeholder user transcript bubble with actual Bengali transcription
                _uiState.update { state ->
                    val msgs = state.voiceChatMessages.toMutableList()
                    val lastUserIdx = msgs.indexOfLast { it.sender == VoiceSender.USER }
                    if (lastUserIdx >= 0) {
                        msgs[lastUserIdx] = msgs[lastUserIdx].copy(text = transcript)
                    }
                    state.copy(voiceChatMessages = msgs)
                }
                executeVoiceAction(action)
            } catch (e: TimeoutCancellationException) {
                appendVoiceError("ভয়েস প্রসেস করতে সময় বেশি লেগেছে। অনুগ্রহ করে আবার চেষ্টা করুন।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                appendVoiceError("অডিও বুঝতে সমস্যা হয়েছে: ${e.localizedMessage ?: "আবার চেষ্টা করুন"}")
            }
        }
    }

    private suspend fun executeVoiceAction(action: VoiceIntentAction) {
        val state = _uiState.value
        val user = state.currentUser
        if (user == null) {
            appendVoiceError("অনুগ্রহ করে আগে লগইন করুন।")
            return
        }

        when (action) {
            is VoiceIntentAction.AskCashAndDueForLand -> {
                val total = CashMemoReportBuilder.calculateAutoTotal(
                    bighaCount = action.bighaCount,
                    kathaCount = action.kathaCount,
                    ratePerBigha = state.ratePerBigha
                )
                val totalKatha = (action.bighaCount * 20.0) + action.kathaCount
                val draft = PendingLandEntryDraft(
                    ownerName = action.ownerName.trim(),
                    bighaCount = action.bighaCount,
                    kathaCount = action.kathaCount,
                    ratePerBigha = state.ratePerBigha,
                    totalAmount = total,
                    paymentDate = state.todayDate,
                    note = action.note
                )
                val reply = buildString {
                    append("${draft.ownerName}-এর ${BengaliFormatters.formatBighaKatha(totalKatha)} জমি চাষের হিসাব প্রস্তুত। ")
                    append("বিঘা প্রতি ${BengaliFormatters.formatTaka(state.ratePerBigha)} হিসেবে মোট বিল ${BengaliFormatters.formatTaka(total)}।\n\n")
                    append("এখন বলুন— নগদ কত টাকা জমা হয়েছে এবং বাকি কত টাকা থাকবে? (যেমন: \"১৫০০ টাকা নগদ\" অথবা \"সব বাকি\")")
                }
                _uiState.update {
                    it.copy(
                        isVoiceBusy = false,
                        pendingVoiceLandDraft = draft,
                        lastVoiceReferencedCustomer = draft.ownerName,
                        voiceChatMessages = it.voiceChatMessages + VoiceChatMessage(
                            sender = VoiceSender.ASSISTANT,
                            text = reply
                        )
                    )
                }
            }

            is VoiceIntentAction.ResolvePendingLandPayment -> {
                val draft = state.pendingVoiceLandDraft
                if (draft == null) {
                    appendVoiceReply("কোনো অসম্পূর্ণ হিসাব পাওয়া যায়নি। অনুগ্রহ করে গ্রাহকের নাম ও বিঘার পরিমাণ বলুন।")
                    return
                }
                val total = draft.totalAmount
                val resolvedPaid = when {
                    action.allPaid -> total
                    action.allDue -> 0.0
                    action.paidAmount != null -> action.paidAmount.coerceIn(0.0, total)
                    action.dueAmount != null -> (total - action.dueAmount).coerceIn(0.0, total)
                    else -> 0.0
                }
                saveVoiceLandEntry(
                    user = user,
                    ownerName = draft.ownerName,
                    bighaCount = draft.bighaCount,
                    kathaCount = draft.kathaCount,
                    ratePerBigha = draft.ratePerBigha,
                    totalAmount = total,
                    paidAmount = resolvedPaid,
                    note = draft.note
                )
            }

            is VoiceIntentAction.CreateLandEntry -> {
                val rate = state.ratePerBigha
                val autoTotal = CashMemoReportBuilder.calculateAutoTotal(
                    bighaCount = action.bighaCount,
                    kathaCount = action.kathaCount,
                    ratePerBigha = rate
                )
                val explicitPaidAndDueSum = if (action.paidAmount != null && action.dueAmount != null && action.totalOverride == null) {
                    (action.paidAmount.coerceAtLeast(0.0) + action.dueAmount.coerceAtLeast(0.0)).takeIf { it > 0.0 }
                } else null
                val finalTotal = (action.totalOverride?.takeIf { it > 0.0 } ?: explicitPaidAndDueSum ?: autoTotal)
                    .coerceAtLeast(1.0)
                val resolvedPaid = when {
                    action.paidAmount != null -> action.paidAmount.coerceIn(0.0, finalTotal)
                    action.dueAmount != null -> (finalTotal - action.dueAmount).coerceIn(0.0, finalTotal)
                    else -> 0.0
                }
                saveVoiceLandEntry(
                    user = user,
                    ownerName = action.ownerName.trim(),
                    bighaCount = action.bighaCount,
                    kathaCount = action.kathaCount,
                    ratePerBigha = rate,
                    totalAmount = finalTotal,
                    paidAmount = resolvedPaid,
                    note = action.note
                )
            }

            is VoiceIntentAction.CreateTradeOrFuelEntry -> {
                if (action.amount <= 0.0 && action.liters <= 0.0) {
                    appendVoiceReply("সঠিক টাকার পরিমাণ বলুন, যেমন: \"আজকে ট্রেড এন্ট্রি হয়েছে ৫০০ টাকা\"।")
                    return
                }
                val entryDate = state.todayDate
                val entryTime = BengaliFormatters.nowTimeFormatted()
                val req = CreateFuelRequest(
                    driverId = user.id,
                    driverName = user.fullName,
                    liters = action.liters.coerceAtLeast(0.0),
                    costAmount = action.amount.coerceAtLeast(0.0),
                    entryDate = entryDate,
                    entryTime = entryTime,
                    note = action.note
                )
                when (val res = repository.createFuelEntry(req)) {
                    is RepoResult.Success -> {
                        val updatedFuel = listOf(res.data) + state.fuelEntries.filterNot { it.id == res.data.id }
                        val todayEntries = state.accountingEntries.filter {
                            BengaliFormatters.isSameDate(it.effectiveDate, entryDate)
                        }
                        val memo = CashMemoReportBuilder.buildReport(
                            title = "দৈনিক ট্রেড ও তেল রিপোর্ট",
                            entries = todayEntries,
                            fuelEntries = updatedFuel.filter { BengaliFormatters.isSameDate(it.effectiveDate, entryDate) },
                            dateRangeLabel = entryDate,
                            driverName = user.fullName,
                            driverCode = user.driverCode ?: "TR-01",
                            ratePerBigha = state.ratePerBigha
                        )
                        val reply = buildString {
                            append("সফলভাবে এন্ট্রি হয়েছে!\n")
                            append("ধরন: ${action.note}\n")
                            if (action.liters > 0.0) {
                                append("পরিমাণ: ${BengaliFormatters.formatDecimal(action.liters)} লিটার\n")
                            }
                            append("টাকা: ${BengaliFormatters.formatTaka(res.data.costAmount)} • তারিখ: $entryDate")
                        }
                        _uiState.update { current ->
                            refreshClockDates(current).copy(
                                isVoiceBusy = false,
                                fuelEntries = updatedFuel,
                                pendingSyncCount = repository.getPendingSyncCount(user.id),
                                topNotificationBanner = TopEntryNotificationBanner(
                                    title = "ট্রেড এন্ট্রি সম্পন্ন • ${BengaliFormatters.formatTaka(res.data.costAmount)}",
                                    subtitle = "${action.note} • PDF ইনভয়েস ডাউনলোড করুন",
                                    report = memo
                                ),
                                voiceChatMessages = current.voiceChatMessages + VoiceChatMessage(
                                    sender = VoiceSender.ASSISTANT,
                                    text = reply,
                                    report = memo
                                )
                            )
                        }
                    }
                    is RepoResult.Error -> appendVoiceError(res.message)
                }
            }

            is VoiceIntentAction.CollectCustomerPayment -> {
                val targetOwner = action.ownerName?.trim().takeIf { !it.isNullOrBlank() }
                    ?: state.lastVoiceReferencedCustomer
                if (targetOwner.isNullOrBlank()) {
                    appendVoiceReply("কোন কাস্টমারের নামে জমা করবেন? অনুগ্রহ করে কাস্টমারের নাম বলুন।")
                    return
                }
                if (action.amount <= 0.0) {
                    appendVoiceReply("কত টাকা জমা করবেন তার পরিমাণ বলুন।")
                    return
                }
                val matchingEntries = findCustomerEntries(state.accountingEntries, targetOwner)
                if (matchingEntries.isEmpty()) {
                    appendVoiceReply("\"$targetOwner\" নামে কোনো হিসাব পাওয়া যায়নি।")
                    return
                }
                val canonicalName = matchingEntries.first().ownerName
                val totalDueBefore = matchingEntries.sumOf { it.dueAmount }
                if (totalDueBefore <= 0.0) {
                    appendVoiceReply("$canonicalName-এর কোনো বাকি টাকা নেই (সব পরিশোধিত)।")
                    return
                }

                var remainingToApply = action.amount
                var updatedList = state.accountingEntries
                val openDueEntries = matchingEntries.filter { it.dueAmount > 0.0 }.reversed()
                for (entry in openDueEntries) {
                    if (remainingToApply <= 0.0) break
                    val payForThis = remainingToApply.coerceAtMost(entry.dueAmount)
                    when (val res = repository.settleDuePayment(entry, payForThis)) {
                        is RepoResult.Success -> {
                            updatedList = updatedList.map { if (it.id == entry.id) res.data else it }
                            remainingToApply -= payForThis
                        }
                        is RepoResult.Error -> {
                            appendVoiceError(res.message)
                            return
                        }
                    }
                }
                val appliedAmount = action.amount - remainingToApply
                val updatedCustomerEntries = findCustomerEntries(updatedList, canonicalName)
                val totalDueAfter = updatedCustomerEntries.sumOf { it.dueAmount }
                val memo = CashMemoReportBuilder.buildReport(
                    title = "$canonicalName — জমা ও বাকি ক্যাশ মেমো",
                    entries = updatedCustomerEntries,
                    customerFilter = canonicalName,
                    dateRangeLabel = "সকল তারিখ",
                    driverName = user.fullName,
                    driverCode = user.driverCode ?: "TR-01",
                    ratePerBigha = state.ratePerBigha
                )
                val reply = buildString {
                    append("$canonicalName-এর নামে ${BengaliFormatters.formatTaka(appliedAmount)} জমা করা হয়েছে।\n")
                    append("পূর্বের বাকি: ${BengaliFormatters.formatTaka(totalDueBefore)}\n")
                    append("বর্তমান বাকি: ${BengaliFormatters.formatTaka(totalDueAfter)}")
                }
                _uiState.update { current ->
                    refreshClockDates(current).copy(
                        isVoiceBusy = false,
                        accountingEntries = updatedList,
                        lastVoiceReferencedCustomer = canonicalName,
                        pendingSyncCount = repository.getPendingSyncCount(user.id),
                        topNotificationBanner = TopEntryNotificationBanner(
                            title = "$canonicalName • ${BengaliFormatters.formatTaka(appliedAmount)} জমা সম্পন্ন",
                            subtitle = "বর্তমান বাকি: ${BengaliFormatters.formatTaka(totalDueAfter)} • ডাউনলোড করুন",
                            report = memo
                        ),
                        voiceChatMessages = current.voiceChatMessages + VoiceChatMessage(
                            sender = VoiceSender.ASSISTANT,
                            text = reply,
                            report = memo
                        )
                    )
                }
            }

            is VoiceIntentAction.AddDueChargeToCustomer -> {
                val targetOwner = action.ownerName?.trim().takeIf { !it.isNullOrBlank() }
                    ?: state.lastVoiceReferencedCustomer
                if (targetOwner.isNullOrBlank() || action.amount <= 0.0) {
                    appendVoiceReply("কোন কাস্টমারের নামে কত টাকা যোগ করবেন তা স্পষ্ট করে বলুন।")
                    return
                }
                val matching = findCustomerEntries(state.accountingEntries, targetOwner)
                val latest = matching.firstOrNull()
                if (latest == null) {
                    appendVoiceReply("\"$targetOwner\" নামে কোনো পূর্বের হিসাব পাওয়া যায়নি।")
                    return
                }
                val newTotal = latest.totalAmount + action.amount
                val newDue = (newTotal - latest.paidAmount).coerceAtLeast(0.0)
                val newStatus = if (newDue <= 0.0) "পরিশোধ" else "বাকি"
                val newNote = listOfNotNull(latest.note?.takeIf { it.isNotBlank() }, "+৳${action.amount.roundToLong()} চার্জ").joinToString(" | ")
                val req = UpdateAccountingEntryRequest(
                    ownerName = latest.ownerName,
                    landAmount = latest.landAmount,
                    landUnit = latest.landUnit,
                    legacyLandColumn = latest.kathaEquivalent,
                    bighaEquivalent = latest.bighaEquivalent,
                    ratePerBigha = latest.ratePerBigha,
                    totalAmount = newTotal,
                    paidAmount = latest.paidAmount,
                    dueAmount = newDue,
                    paymentStatus = newStatus,
                    paymentDate = latest.effectiveDate,
                    note = newNote
                )
                when (val res = repository.updateAccountingEntry(latest, req)) {
                    is RepoResult.Success -> {
                        val updatedList = state.accountingEntries.map { if (it.id == latest.id) res.data else it }
                        val customerEntries = findCustomerEntries(updatedList, latest.ownerName)
                        val totalDueNow = customerEntries.sumOf { it.dueAmount }
                        val memo = CashMemoReportBuilder.buildReport(
                            title = "${latest.ownerName} — আপডেটেড ক্যাশ মেমো",
                            entries = customerEntries,
                            customerFilter = latest.ownerName,
                            dateRangeLabel = "সকল তারিখ",
                            driverName = user.fullName,
                            driverCode = user.driverCode ?: "TR-01",
                            ratePerBigha = state.ratePerBigha
                        )
                        val reply = "${latest.ownerName}-এর হিসাবে ${BengaliFormatters.formatTaka(action.amount)} যোগ করা হয়েছে। বর্তমান মোট বাকি: ${BengaliFormatters.formatTaka(totalDueNow)}।"
                        _uiState.update { current ->
                            refreshClockDates(current).copy(
                                isVoiceBusy = false,
                                accountingEntries = updatedList,
                                lastVoiceReferencedCustomer = latest.ownerName,
                                pendingSyncCount = repository.getPendingSyncCount(user.id),
                                topNotificationBanner = TopEntryNotificationBanner(
                                    title = "${latest.ownerName} • হিসাব আপডেট হয়েছে",
                                    subtitle = "বর্তমান বাকি: ${BengaliFormatters.formatTaka(totalDueNow)}",
                                    report = memo
                                ),
                                voiceChatMessages = current.voiceChatMessages + VoiceChatMessage(
                                    sender = VoiceSender.ASSISTANT,
                                    text = reply,
                                    report = memo
                                )
                            )
                        }
                    }
                    is RepoResult.Error -> appendVoiceError(res.message)
                }
            }

            is VoiceIntentAction.AddLandToCustomer -> {
                val targetOwner = action.ownerName?.trim().takeIf { !it.isNullOrBlank() }
                    ?: state.lastVoiceReferencedCustomer
                val addedKatha = (action.addedBigha.coerceAtLeast(0.0) * 20.0) + action.addedKatha.coerceAtLeast(0.0)
                if (targetOwner.isNullOrBlank() || addedKatha <= 0.0) {
                    appendVoiceReply("কোন কাস্টমারের কত বিঘা বা কাঠা জমি অ্যাড করবেন তা বলুন।")
                    return
                }
                val matching = findCustomerEntries(state.accountingEntries, targetOwner)
                val latest = matching.firstOrNull()
                if (latest == null) {
                    // Create fresh entry if customer had no previous record
                    val total = CashMemoReportBuilder.calculateAutoTotal(
                        action.addedBigha,
                        action.addedKatha,
                        state.ratePerBigha
                    )
                    saveVoiceLandEntry(
                        user = user,
                        ownerName = targetOwner,
                        bighaCount = action.addedBigha,
                        kathaCount = action.addedKatha,
                        ratePerBigha = state.ratePerBigha,
                        totalAmount = total,
                        paidAmount = action.paidAmount,
                        note = "ভয়েস এন্ট্রি"
                    )
                    return
                }
                val effectiveRate = if (latest.ratePerBigha > 0.0) latest.ratePerBigha else state.ratePerBigha
                val addedAmount = CashMemoReportBuilder.calculateAutoTotal(action.addedBigha, action.addedKatha, effectiveRate)
                val newTotalKatha = latest.kathaEquivalent + addedKatha
                val newBighaEq = ((newTotalKatha / 20.0) * 10000.0).roundToLong() / 10000.0
                val newTotalAmount = latest.totalAmount + addedAmount
                val newPaid = (latest.paidAmount + action.paidAmount).coerceIn(0.0, newTotalAmount)
                val newDue = (newTotalAmount - newPaid).coerceAtLeast(0.0)
                val newStatus = if (newDue <= 0.0) "পরিশোধ" else "বাকি"
                val newNote = listOfNotNull(
                    latest.note?.takeIf { it.isNotBlank() },
                    "+${BengaliFormatters.formatBighaKatha(addedKatha)} যোগ"
                ).joinToString(" | ")

                val req = UpdateAccountingEntryRequest(
                    ownerName = latest.ownerName,
                    landAmount = newBighaEq,
                    landUnit = LandUnit.BIGHA.label,
                    legacyLandColumn = (newTotalKatha * 100.0).roundToLong() / 100.0,
                    bighaEquivalent = newBighaEq,
                    ratePerBigha = effectiveRate,
                    totalAmount = newTotalAmount,
                    paidAmount = newPaid,
                    dueAmount = newDue,
                    paymentStatus = newStatus,
                    paymentDate = latest.effectiveDate,
                    note = newNote
                )
                when (val res = repository.updateAccountingEntry(latest, req)) {
                    is RepoResult.Success -> {
                        val updatedList = state.accountingEntries.map { if (it.id == latest.id) res.data else it }
                        val customerEntries = findCustomerEntries(updatedList, latest.ownerName)
                        val memo = CashMemoReportBuilder.buildReport(
                            title = "${latest.ownerName} — জমি আপডেট ক্যাশ মেমো",
                            entries = customerEntries,
                            customerFilter = latest.ownerName,
                            dateRangeLabel = "সকল তারিখ",
                            driverName = user.fullName,
                            driverCode = user.driverCode ?: "TR-01",
                            ratePerBigha = effectiveRate
                        )
                        val reply = buildString {
                            append("${latest.ownerName}-এর হিসাবে আরও ${BengaliFormatters.formatBighaKatha(addedKatha)} জমি অ্যাড করা হয়েছে!\n")
                            append("মোট জমি: ${BengaliFormatters.formatBighaKatha(newTotalKatha)}\n")
                            append("সর্বমোট বিল: ${BengaliFormatters.formatTaka(newTotalAmount)} • নগদ: ${BengaliFormatters.formatTaka(newPaid)} • বাকি: ${BengaliFormatters.formatTaka(newDue)}")
                        }
                        _uiState.update { current ->
                            refreshClockDates(current).copy(
                                isVoiceBusy = false,
                                accountingEntries = updatedList,
                                lastVoiceReferencedCustomer = latest.ownerName,
                                pendingSyncCount = repository.getPendingSyncCount(user.id),
                                topNotificationBanner = TopEntryNotificationBanner(
                                    title = "${latest.ownerName} • ${BengaliFormatters.formatBighaKatha(newTotalKatha)} আপডেট",
                                    subtitle = "মোট ${BengaliFormatters.formatTaka(newTotalAmount)} • বাকি ${BengaliFormatters.formatTaka(newDue)}",
                                    report = memo
                                ),
                                voiceChatMessages = current.voiceChatMessages + VoiceChatMessage(
                                    sender = VoiceSender.ASSISTANT,
                                    text = reply,
                                    report = memo
                                )
                            )
                        }
                    }
                    is RepoResult.Error -> appendVoiceError(res.message)
                }
            }

            is VoiceIntentAction.QueryCustomerDues -> {
                val filterOwner = action.ownerName?.trim()?.takeIf { it.isNotBlank() }
                val relevantEntries = if (filterOwner != null) {
                    findCustomerEntries(state.accountingEntries, filterOwner)
                } else {
                    state.accountingEntries
                }
                val summaries = CashMemoReportBuilder.buildCustomerDueSummaries(relevantEntries)
                    .filter { filterOwner != null || it.totalDue > 0.0 }

                if (summaries.isEmpty()) {
                    val reply = if (filterOwner != null) {
                        "$filterOwner-এর নামে কোনো বাকি টাকা পাওয়া যায়নি।"
                    } else {
                        "বর্তমানে কোনো কাস্টমারের বাকি টাকা নেই। সব হিসাব পরিশোধ!"
                    }
                    appendVoiceReply(reply)
                    return
                }

                val grandDue = summaries.sumOf { it.totalDue }
                val lines = summaries.take(12).mapIndexed { idx, s ->
                    "${idx + 1}. ${s.ownerName} — বাকি ${BengaliFormatters.formatTaka(s.totalDue)} (${BengaliFormatters.formatBighaKatha(s.totalKatha)})"
                }
                val reply = buildString {
                    append(
                        if (filterOwner != null) "${summaries.first().ownerName}-এর বাকি হিসাব:\n"
                        else "বাকি কাস্টমারদের তালিকা:\n"
                    )
                    append(lines.joinToString("\n"))
                    append("\n\nমোট বাকি: ${BengaliFormatters.formatTaka(grandDue)}")
                }
                val memo = CashMemoReportBuilder.buildReport(
                    title = if (filterOwner != null) "${summaries.first().ownerName} — বাকি বিবরণী" else "বাকি গ্রাহক তালিকা ও ক্যাশ মেমো",
                    entries = relevantEntries.filter { it.dueAmount > 0.0 }.ifEmpty { relevantEntries },
                    customerFilter = filterOwner,
                    dateRangeLabel = "সকল তারিখ",
                    driverName = user.fullName,
                    driverCode = user.driverCode ?: "TR-01",
                    ratePerBigha = state.ratePerBigha
                )
                _uiState.update { current ->
                    current.copy(
                        isVoiceBusy = false,
                        lastVoiceReferencedCustomer = filterOwner ?: summaries.firstOrNull()?.ownerName ?: current.lastVoiceReferencedCustomer,
                        voiceChatMessages = current.voiceChatMessages + VoiceChatMessage(
                            sender = VoiceSender.ASSISTANT,
                            text = reply,
                            report = memo
                        )
                    )
                }
            }

            is VoiceIntentAction.GenerateReportOrInvoice -> {
                val owner = action.ownerName?.trim()?.takeIf { it.isNotBlank() }
                val baseEntries = if (owner != null) {
                    findCustomerEntries(state.accountingEntries, owner)
                } else {
                    state.accountingEntries
                }
                val filteredEntries = if (action.todayOnly) {
                    baseEntries.filter { BengaliFormatters.isSameDate(it.effectiveDate, state.todayDate) }
                } else {
                    baseEntries
                }
                val filteredFuel = if (owner == null) {
                    if (action.todayOnly) {
                        state.fuelEntries.filter { BengaliFormatters.isSameDate(it.effectiveDate, state.todayDate) }
                    } else {
                        state.fuelEntries
                    }
                } else emptyList()

                val title = when {
                    owner != null -> "$owner — পূর্ণাঙ্গ ক্যাশ মেমো"
                    action.todayOnly -> "আজকের (${state.todayDate}) রিপোর্ট"
                    else -> "সকল হিসাবের পূর্ণাঙ্গ রিপোর্ট"
                }
                val memo = CashMemoReportBuilder.buildReport(
                    title = title,
                    entries = filteredEntries,
                    fuelEntries = filteredFuel,
                    customerFilter = owner,
                    dateRangeLabel = if (action.todayOnly) state.todayDate else "সকল তারিখ",
                    driverName = user.fullName,
                    driverCode = user.driverCode ?: "TR-01",
                    ratePerBigha = state.ratePerBigha
                )

                val dayLines = memo.dayGroups.take(7).joinToString("\n") { day ->
                    "• ${day.date}: ${day.entryCount}টি এন্ট্রি (${BengaliFormatters.formatBighaKatha(day.totalKatha)}) — মোট ${BengaliFormatters.formatTaka(day.totalAmount)}"
                }
                val reply = buildString {
                    append("$title প্রস্তুত!\n")
                    append("মোট এন্ট্রি: ${memo.totalEntryCount}টি • ${BengaliFormatters.formatBighaKatha(memo.totalKatha)}\n")
                    append("মোট বিল: ${BengaliFormatters.formatTaka(memo.grandTotalAmount)} | নগদ: ${BengaliFormatters.formatTaka(memo.totalPaidAmount)} | বাকি: ${BengaliFormatters.formatTaka(memo.totalDueAmount)}")
                    if (dayLines.isNotBlank()) {
                        append("\n\nতারিখ অনুযায়ী:\n$dayLines")
                    }
                    append("\n\nনিচের \"ক্যাশ মেমো\" বা \"PDF\" বাটনে চাপ দিয়ে ডাউনলোড করুন।")
                }

                _uiState.update { current ->
                    current.copy(
                        isVoiceBusy = false,
                        lastVoiceReferencedCustomer = owner ?: current.lastVoiceReferencedCustomer,
                        topNotificationBanner = TopEntryNotificationBanner(
                            title = "$title প্রস্তুত",
                            subtitle = "মোট ${BengaliFormatters.formatTaka(memo.grandTotalAmount)} • PDF ডাউনলোড করুন",
                            report = memo
                        ),
                        voiceChatMessages = current.voiceChatMessages + VoiceChatMessage(
                            sender = VoiceSender.ASSISTANT,
                            text = reply,
                            report = memo
                        )
                    )
                }
            }

            is VoiceIntentAction.UpdateBighaRate -> {
                val safeRate = action.newRate.coerceAtLeast(50.0)
                repository.saveRatePerBigha(user.id, safeRate)
                _uiState.update { current ->
                    current.copy(
                        isVoiceBusy = false,
                        ratePerBigha = safeRate,
                        voiceChatMessages = current.voiceChatMessages + VoiceChatMessage(
                            sender = VoiceSender.ASSISTANT,
                            text = "প্রতি বিঘা চাষের রেট ${BengaliFormatters.formatTaka(safeRate)} সেট করা হয়েছে। এখন থেকে সব নতুন হিসাবে এই রেট প্রযোজ্য হবে।"
                        )
                    )
                }
            }

            is VoiceIntentAction.ConversationalReply -> {
                appendVoiceReply(action.replyText)
            }
        }
    }

    private suspend fun saveVoiceLandEntry(
        user: UserProfile,
        ownerName: String,
        bighaCount: Double,
        kathaCount: Double,
        ratePerBigha: Double,
        totalAmount: Double,
        paidAmount: Double,
        note: String
    ) {
        val totalKatha = (bighaCount.coerceAtLeast(0.0) * 20.0) + kathaCount.coerceAtLeast(0.0)
        if (totalKatha <= 0.0 || totalAmount <= 0.0) {
            appendVoiceError("জমির পরিমাণ ও টাকার অঙ্ক সঠিক নয়।")
            return
        }
        val bighaEquivalent = ((totalKatha / 20.0) * 10000.0).roundToLong() / 10000.0
        val clampedPaid = paidAmount.coerceIn(0.0, totalAmount)
        val dueAmount = (totalAmount - clampedPaid).coerceAtLeast(0.0)
        val paymentStatus = if (dueAmount <= 0.0) "পরিশোধ" else "বাকি"
        val dateStr = _uiState.value.todayDate
        val timeStr = BengaliFormatters.nowTimeFormatted()

        repository.saveRatePerBigha(user.id, ratePerBigha)
        val request = CreateAccountingRequest(
            driverId = user.id,
            driverName = user.fullName,
            driverCode = user.driverCode ?: "TR-01",
            ownerName = ownerName,
            landAmount = bighaEquivalent,
            landUnit = LandUnit.BIGHA.label,
            legacyLandColumn = (totalKatha * 100.0).roundToLong() / 100.0,
            bighaEquivalent = bighaEquivalent,
            ratePerBigha = ratePerBigha,
            totalAmount = totalAmount,
            paidAmount = clampedPaid,
            dueAmount = dueAmount,
            paymentStatus = paymentStatus,
            paymentDate = dateStr,
            entryTime = timeStr,
            note = note
        )
        when (val res = repository.createAccountingEntry(request)) {
            is RepoResult.Success -> {
                val updatedEntries = listOf(res.data) + _uiState.value.accountingEntries.filterNot { it.id == res.data.id }
                val customerEntries = findCustomerEntries(updatedEntries, ownerName)
                val memo = CashMemoReportBuilder.buildReport(
                    title = "$ownerName — ক্যাশ মেমো / ইনভয়েস",
                    entries = customerEntries.ifEmpty { listOf(res.data) },
                    customerFilter = ownerName,
                    dateRangeLabel = dateStr,
                    driverName = user.fullName,
                    driverCode = user.driverCode ?: "TR-01",
                    ratePerBigha = ratePerBigha
                )
                val reply = buildString {
                    append("$ownerName-এর নামে ${BengaliFormatters.formatBighaKatha(totalKatha)} জমি চাষের এন্ট্রি সম্পন্ন হয়েছে!\n")
                    append("দর: ${BengaliFormatters.formatTaka(ratePerBigha)} প্রতি বিঘা\n")
                    append("মোট বিল: ${BengaliFormatters.formatTaka(totalAmount)} • নগদ: ${BengaliFormatters.formatTaka(clampedPaid)} • বাকি: ${BengaliFormatters.formatTaka(dueAmount)}")
                }
                _uiState.update { state ->
                    refreshClockDates(state).copy(
                        isVoiceBusy = false,
                        ratePerBigha = ratePerBigha,
                        pendingVoiceLandDraft = null,
                        lastVoiceReferencedCustomer = ownerName,
                        accountingEntries = updatedEntries,
                        customerPhones = repository.getCustomerPhones(user.id),
                        pendingSyncCount = repository.getPendingSyncCount(user.id),
                        topNotificationBanner = TopEntryNotificationBanner(
                            title = "এন্ট্রি সম্পন্ন • $ownerName",
                            subtitle = "${BengaliFormatters.formatBighaKatha(totalKatha)} • মোট ${BengaliFormatters.formatTaka(totalAmount)} • নগদ ${BengaliFormatters.formatTaka(clampedPaid)} • বাকি ${BengaliFormatters.formatTaka(dueAmount)}",
                            report = memo
                        ),
                        voiceChatMessages = state.voiceChatMessages + VoiceChatMessage(
                            sender = VoiceSender.ASSISTANT,
                            text = reply,
                            report = memo
                        )
                    )
                }
            }
            is RepoResult.Error -> appendVoiceError(res.message)
        }
    }

    private fun findCustomerEntries(entries: List<AccountingEntry>, queryName: String): List<AccountingEntry> {
        val trimmed = queryName.trim()
        val exact = entries.filter { it.ownerName.trim().equals(trimmed, ignoreCase = true) }
        if (exact.isNotEmpty()) return exact
        return entries.filter {
            it.ownerName.trim().contains(trimmed, ignoreCase = true) ||
                trimmed.contains(it.ownerName.trim(), ignoreCase = true)
        }
    }

    private fun appendVoiceReply(text: String) {
        _uiState.update { state ->
            state.copy(
                isVoiceBusy = false,
                voiceChatMessages = state.voiceChatMessages + VoiceChatMessage(
                    sender = VoiceSender.ASSISTANT,
                    text = text
                )
            )
        }
    }

    private fun appendVoiceError(text: String) {
        _uiState.update { state ->
            state.copy(
                isVoiceBusy = false,
                voiceChatMessages = state.voiceChatMessages + VoiceChatMessage(
                    sender = VoiceSender.ASSISTANT,
                    text = text,
                    isError = true
                )
            )
        }
    }

    fun logout() {
        realtimeSyncJob?.cancel()
        statusPollJob?.cancel()
        viewModelScope.launch {
            repository.signOut()
            _uiState.update { state ->
                MainUiState(
                    appPhase = AppPhase.AUTH,
                    selectedAuthPortal = PortalRole.DRIVER,
                    isSignUpMode = false,
                    isBackendConfigured = repository.isBackendConfigured(),
                    isOnlineNetwork = state.isOnlineNetwork,
                    developerProfile = repository.getCachedDeveloperProfile(),
                    allVerificationEnabled = state.allVerificationEnabled,
                    ratePerBigha = 500.0
                )
            }
        }
    }
}

private fun defaultVoiceWelcomeMessages(): List<VoiceChatMessage> = listOf(
    VoiceChatMessage(
        sender = VoiceSender.ASSISTANT,
        text = "আসসালামু আলাইকুম! আমি আপনার ট্রাক্টর বন্ধু ভয়েস অ্যাসিস্ট্যান্ট।\n\nনিচের ভয়েস বাটন চেপে ধরে বলুন:\n• \"রুবেলের ৫ বিঘা মাটি চাষ হয়েছে, এন্ট্রি করে দাও\"\n• \"কার কার কত টাকা বাকি আছে?\"\n• \"রুবেলের নামে ৩০০ টাকা জমা করে দাও\"\n• \"রুবেলের আরও ২ বিঘা জমি অ্যাড করে দাও\"\n• \"আজকে ট্রেড এন্ট্রি হয়েছে ৫০০ টাকা\"\n• \"আজকের রিপোর্ট ও ক্যাশ মেমো দেখাও\""
    )
)
