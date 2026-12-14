package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.location.Location
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AccountStatus
import com.example.data.model.AccountingEntry
import com.example.data.model.PortalRole
import com.example.ui.components.BottomNavTab
import com.example.ui.components.RedSystemStatusBar
import com.example.ui.components.TractorBottomNavigationBar
import com.example.ui.screens.AccountStatusGateScreen
import com.example.ui.screens.AccountingAndFuelScreen
import com.example.ui.screens.AccountingSubSection
import com.example.ui.screens.CustomerFilter
import com.example.ui.screens.AdminLoginScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlockedAccountScreen
import com.example.ui.screens.DeveloperProfileScreen
import com.example.ui.screens.FuelCalculationScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LandMeasurementScreen
import com.example.ui.screens.NewAccountingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TractorLocationModalSheet
import com.example.ui.theme.TractorBondhuTheme
import com.example.ui.viewmodel.AppPhase
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.voice.BengaliVoiceSpeaker
import com.example.ui.voice.CashMemoInvoiceDialog
import com.example.ui.voice.TopEntryDownloadBanner
import com.example.ui.voice.VoiceControlPopupOverlay
import com.example.ui.voice.VoiceSender
import com.example.utils.configureAppCheck
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            TractorBondhuApp()
        }
    }
}

@Composable
fun TractorBondhuApp(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val activePortalRole = when (uiState.appPhase) {
        AppPhase.ADMIN_PANEL, AppPhase.ADMIN_AUTH -> PortalRole.ADMIN
        else -> PortalRole.DRIVER
    }

    LaunchedEffect(uiState.errorMessage, uiState.successMessage, uiState.appPhase) {
        val msg = uiState.successMessage ?: if (uiState.appPhase != AppPhase.AUTH && uiState.appPhase != AppPhase.ADMIN_AUTH) uiState.errorMessage else null
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    TractorBondhuTheme(portalRole = activePortalRole) {
        var selectedTab by remember { mutableStateOf(BottomNavTab.HOME) }
        var accountingSubSection by remember { mutableStateOf(AccountingSubSection.ACCOUNTING) }
        var accountingCustomerFilter by remember { mutableStateOf(CustomerFilter.ALL) }
        var accountingLaunchTriggerKey by remember { mutableStateOf(0) }
        var showNewAccounting by remember { mutableStateOf(false) }
        var showLandMeasurement by remember { mutableStateOf(false) }
        var showFuelPage by remember { mutableStateOf(false) }
        var showDeveloperProfile by remember { mutableStateOf(false) }
        var prefilledLandKatha by remember { mutableStateOf<Double?>(null) }
        var prefilledMeasurementId by remember { mutableStateOf<String?>(null) }
        var editingAccountingEntry by remember { mutableStateOf<AccountingEntry?>(null) }
        var showLocationModal by remember { mutableStateOf(false) }

        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val voiceSpeaker = remember(context) { BengaliVoiceSpeaker(context.applicationContext) }
        val isVoiceSpeaking by voiceSpeaker.isSpeaking.collectAsStateWithLifecycle()
        val initialAssistantMsgId = remember { uiState.voiceChatMessages.firstOrNull()?.id }
        var lastAutoSpokenMsgId by remember { mutableStateOf(initialAssistantMsgId) }

        DisposableEffect(voiceSpeaker) {
            onDispose { voiceSpeaker.release() }
        }

        LaunchedEffect(uiState.voiceChatMessages.lastOrNull()?.id, uiState.isReturnVoiceEnabled) {
            if (!uiState.isReturnVoiceEnabled) {
                voiceSpeaker.stop()
                return@LaunchedEffect
            }
            val latest = uiState.voiceChatMessages.lastOrNull() ?: return@LaunchedEffect
            if (latest.sender == VoiceSender.ASSISTANT && latest.id != lastAutoSpokenMsgId) {
                lastAutoSpokenMsgId = latest.id
                voiceSpeaker.speak(latest.text)
            }
        }

        LaunchedEffect(uiState.topNotificationBanner?.id) {
            val bannerId = uiState.topNotificationBanner?.id ?: return@LaunchedEffect
            delay(10_000L)
            if (uiState.topNotificationBanner?.id == bannerId) {
                viewModel.dismissTopNotificationBanner()
            }
        }

        var isAppInForeground by remember { mutableStateOf(true) }
        var hasLocationPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
            )
        }

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> isAppInForeground = true
                    Lifecycle.Event.ON_RESUME -> {
                        isAppInForeground = true
                        hasLocationPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED ||
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                        viewModel.onAppResumed()
                    }
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isAppInForeground = false
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        // Battery-respecting automatic foreground GPS updates for online drivers when permission is granted
        val shouldAutoTrackDriverGps =
            uiState.appPhase == AppPhase.MAIN_APP &&
                activePortalRole == PortalRole.DRIVER &&
                uiState.currentUser?.isOnline != false &&
                !showLandMeasurement &&
                !showLocationModal &&
                hasLocationPermission &&
                isAppInForeground

        @SuppressLint("MissingPermission")
        DisposableEffect(shouldAutoTrackDriverGps) {
            if (!shouldAutoTrackDriverGps) {
                onDispose {}
            } else {
                val client = LocationServices.getFusedLocationProviderClient(context)
                var lastAutoSentLat: Double? = null
                var lastAutoSentLng: Double? = null

                fun sendIfChanged(lat: Double, lng: Double, labelPrefix: String) {
                    val prevLat = lastAutoSentLat
                    val prevLng = lastAutoSentLng
                    if (prevLat != null && prevLng != null) {
                        val distance = FloatArray(1)
                        Location.distanceBetween(prevLat, prevLng, lat, lng, distance)
                        if (distance[0] < 25f) return
                    }
                    lastAutoSentLat = lat
                    lastAutoSentLng = lng
                    viewModel.updateMyLocationSilent(
                        latitude = lat,
                        longitude = lng,
                        placeLabel = "$labelPrefix (${String.format("%.4f", lat)}, ${String.format("%.4f", lng)})"
                    )
                }

                client.lastLocation.addOnSuccessListener { last ->
                    if (last != null) {
                        sendIfChanged(last.latitude, last.longitude, "স্বয়ংক্রিয় জিপিএস")
                    }
                }

                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener { fresh ->
                        if (fresh != null) {
                            sendIfChanged(fresh.latitude, fresh.longitude, "লাইভ জিপিএস")
                        }
                    }

                val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 30_000L)
                    .setMinUpdateIntervalMillis(15_000L)
                    .setMinUpdateDistanceMeters(25f)
                    .build()

                val callback = object : LocationCallback() {
                    override fun onLocationResult(result: LocationResult) {
                        val loc = result.lastLocation ?: return
                        sendIfChanged(loc.latitude, loc.longitude, "লাইভ জিপিএস")
                    }
                }

                client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                onDispose {
                    client.removeLocationUpdates(callback)
                }
            }
        }

        LaunchedEffect(uiState.appPhase) {
            if (uiState.appPhase != AppPhase.MAIN_APP) {
                selectedTab = BottomNavTab.HOME
                showNewAccounting = false
                showLandMeasurement = false
                showFuelPage = false
                if (uiState.appPhase != AppPhase.ADMIN_PANEL) {
                    showDeveloperProfile = false
                }
                prefilledLandKatha = null
                prefilledMeasurementId = null
                editingAccountingEntry = null
                showLocationModal = false
            }
        }

        when (uiState.appPhase) {
            AppPhase.SPLASH -> SplashScreen()

            AppPhase.AUTH -> {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        RedSystemStatusBar()
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AuthScreen(
                                uiState = uiState,
                                onToggleSignUp = viewModel::toggleAuthMode,
                                onSignUp = viewModel::signUp,
                                onSignInDriverOrOwner = viewModel::signInDriverOrOwner,
                                onOpenAdminLogin = viewModel::openAdminLogin
                            )
                        }
                    }
                }
            }

            AppPhase.ADMIN_AUTH -> {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        RedSystemStatusBar()
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AdminLoginScreen(
                                uiState = uiState,
                                onSignInAdmin = viewModel::signInAdmin,
                                onSetupInitialAdmin = viewModel::setupInitialAdmin,
                                onBack = viewModel::backToUserLogin
                            )
                        }
                    }
                }
            }

            AppPhase.ACCOUNT_GATE, AppPhase.EXPIRED -> {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        RedSystemStatusBar()
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AccountStatusGateScreen(
                                profile = uiState.currentUser,
                                isExpired = uiState.appPhase == AppPhase.EXPIRED,
                                clockMillis = uiState.subscriptionClockMillis,
                                isLoading = uiState.isLoading,
                                errorMessage = uiState.errorMessage,
                                onRefreshStatus = viewModel::refreshAccountStatus,
                                onLogout = viewModel::logout
                            )
                        }
                    }
                }
            }

            AppPhase.BLOCKED -> {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        RedSystemStatusBar()
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            BlockedAccountScreen()
                        }
                    }
                }
            }

            AppPhase.ADMIN_PANEL -> {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        RedSystemStatusBar()
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            if (showDeveloperProfile) {
                                DeveloperProfileScreen(
                                    uiState = uiState,
                                    onBack = { showDeveloperProfile = false },
                                    onRefreshDeveloper = viewModel::loadDeveloperProfile,
                                    onUploadPhoto = viewModel::uploadDeveloperPhoto
                                )
                            } else {
                                AdminPanelScreen(
                                    uiState = uiState,
                                    onRefresh = viewModel::loadAdminAccounts,
                                    onToggleAllVerification = viewModel::toggleAllVerification,
                                    onApprove = { userId ->
                                        viewModel.updateAccountStatus(userId, AccountStatus.APPROVED)
                                    },
                                    onBlock = { userId ->
                                        viewModel.updateAccountStatus(userId, AccountStatus.BLOCKED)
                                    },
                                    onUnblock = { userId ->
                                        viewModel.updateAccountStatus(userId, AccountStatus.APPROVED)
                                    },
                                    onRenewAccount = viewModel::renewUserAccount,
                                    onUpdateAdminCredentials = viewModel::updateAdminCredentials,
                                    onOpenDeveloperProfile = { showDeveloperProfile = true },
                                    onLogout = viewModel::logout
                                )
                            }
                        }
                    }
                }
            }

            AppPhase.MAIN_APP -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                    showDeveloperProfile -> {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) }
                        ) { innerPadding ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                RedSystemStatusBar()
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    DeveloperProfileScreen(
                                        uiState = uiState,
                                        onBack = { showDeveloperProfile = false },
                                        onRefreshDeveloper = viewModel::loadDeveloperProfile,
                                        onUploadPhoto = viewModel::uploadDeveloperPhoto
                                    )
                                }
                            }
                        }
                    }

                    showLandMeasurement -> {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) }
                        ) { innerPadding ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                RedSystemStatusBar()
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    LandMeasurementScreen(
                                        uiState = uiState,
                                        onBack = { showLandMeasurement = false },
                                        onSaveMeasurement = { points, areaKatha, areaSqMeters, perimeterMeters, startedAt, endedAt, note, onSuccess ->
                                            viewModel.saveLandMeasurement(
                                                points = points,
                                                areaKatha = areaKatha,
                                                areaSqMeters = areaSqMeters,
                                                perimeterMeters = perimeterMeters,
                                                startedAt = startedAt,
                                                endedAt = endedAt,
                                                note = note,
                                                onSuccess = onSuccess
                                            )
                                        },
                                        onDeleteMeasurement = viewModel::deleteLandMeasurement,
                                        onUseInAccounting = { kathaAmount, measurementId ->
                                            editingAccountingEntry = null
                                            prefilledLandKatha = kathaAmount
                                            prefilledMeasurementId = measurementId
                                            showLandMeasurement = false
                                            showNewAccounting = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    showFuelPage -> {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) }
                        ) { innerPadding ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                RedSystemStatusBar()
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    FuelCalculationScreen(
                                        uiState = uiState,
                                        onBack = { showFuelPage = false },
                                        onSaveFuel = viewModel::createFuelEntry
                                    )
                                }
                            }
                        }
                    }

                    showNewAccounting -> {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) }
                        ) { innerPadding ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                RedSystemStatusBar()
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                val currentEdit = editingAccountingEntry
                                NewAccountingScreen(
                                    uiState = uiState,
                                    initialLandKatha = prefilledLandKatha,
                                    editingEntry = currentEdit,
                                    onBack = {
                                        prefilledLandKatha = null
                                        prefilledMeasurementId = null
                                        editingAccountingEntry = null
                                        showNewAccounting = false
                                    },
                                    onSave = { owner, ownerPhone, bighaCount, kathaCount, rate, total, paid, date, note ->
                                        if (currentEdit != null) {
                                            viewModel.updateAccountingEntry(
                                                entry = currentEdit,
                                                ownerName = owner,
                                                ownerPhone = ownerPhone,
                                                bighaCount = bighaCount,
                                                kathaCount = kathaCount,
                                                ratePerBigha = rate,
                                                totalAmount = total,
                                                paidAmount = paid,
                                                paymentDate = date,
                                                note = note,
                                                onSuccess = {
                                                    editingAccountingEntry = null
                                                    showNewAccounting = false
                                                }
                                            )
                                        } else {
                                            viewModel.createAccountingEntry(
                                                ownerName = owner,
                                                ownerPhone = ownerPhone,
                                                bighaCount = bighaCount,
                                                kathaCount = kathaCount,
                                                ratePerBigha = rate,
                                                totalAmount = total,
                                                paidAmount = paid,
                                                paymentDate = date,
                                                note = note,
                                                linkedMeasurementId = prefilledMeasurementId,
                                                onSuccess = {
                                                    prefilledLandKatha = null
                                                    prefilledMeasurementId = null
                                                    showNewAccounting = false
                                                }
                                            )
                                        }
                                    }
                                )
                                }
                            }
                        }
                    }

                    else -> {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                TractorBottomNavigationBar(
                                    selectedTab = selectedTab,
                                    onTabSelected = { tab ->
                                        selectedTab = tab
                                    },
                                    onAddClick = {
                                        editingAccountingEntry = null
                                        prefilledLandKatha = null
                                        prefilledMeasurementId = null
                                        showNewAccounting = true
                                    }
                                )
                            }
                        ) { innerPadding ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                            ) {
                                RedSystemStatusBar()
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    when (selectedTab) {
                                        BottomNavTab.HOME -> {
                                            HomeDashboardScreen(
                                                uiState = uiState,
                                                onSelectDashboardDate = viewModel::selectDashboardDate,
                                                onResetDashboardDateToToday = viewModel::resetDashboardDateToToday,
                                                onOpenCultivationHistory = { selectedTab = BottomNavTab.HISTORY },
                                                onOpenMoneyDetails = {
                                                    accountingSubSection = AccountingSubSection.ACCOUNTING
                                                    accountingCustomerFilter = CustomerFilter.ALL
                                                    accountingLaunchTriggerKey++
                                                    selectedTab = BottomNavTab.ACCOUNTING
                                                },
                                                onOpenTotalCustomers = {
                                                    accountingSubSection = AccountingSubSection.CUSTOMER_LIST
                                                    accountingCustomerFilter = CustomerFilter.ALL
                                                    accountingLaunchTriggerKey++
                                                    selectedTab = BottomNavTab.ACCOUNTING
                                                },
                                                onOpenDueCustomers = {
                                                    accountingSubSection = AccountingSubSection.CUSTOMER_LIST
                                                    accountingCustomerFilter = CustomerFilter.DUE
                                                    accountingLaunchTriggerKey++
                                                    selectedTab = BottomNavTab.ACCOUNTING
                                                },
                                                onOpenFuelPage = { showFuelPage = true },
                                                onOpenLandMeasurement = { showLandMeasurement = true },
                                                onOpenLocationModal = { showLocationModal = true },
                                                onOpenHistoryTab = { selectedTab = BottomNavTab.HISTORY },
                                                onOpenNewAccounting = {
                                                    editingAccountingEntry = null
                                                    prefilledLandKatha = null
                                                    prefilledMeasurementId = null
                                                    showNewAccounting = true
                                                },
                                                onOpenVoiceAssistant = viewModel::openVoiceAssistant
                                            )
                                        }

                                        BottomNavTab.ACCOUNTING -> {
                                            AccountingAndFuelScreen(
                                                uiState = uiState,
                                                initialSubSection = accountingSubSection,
                                                initialCustomerFilter = accountingCustomerFilter,
                                                launchTriggerKey = accountingLaunchTriggerKey,
                                                onOpenNewAccounting = {
                                                    editingAccountingEntry = null
                                                    prefilledLandKatha = null
                                                    prefilledMeasurementId = null
                                                    showNewAccounting = true
                                                },
                                                onSettleDue = viewModel::settleDuePayment,
                                                onSettleCustomerDue = viewModel::settleCustomerDue,
                                                onSaveCustomerPhone = viewModel::saveCustomerPhone,
                                                onEditEntry = { entry ->
                                                    editingAccountingEntry = entry
                                                    prefilledLandKatha = null
                                                    prefilledMeasurementId = null
                                                    showNewAccounting = true
                                                },
                                                onDeleteEntry = viewModel::deleteAccountingEntry,
                                                onOpenVoiceAssistant = viewModel::openVoiceAssistant
                                            )
                                        }

                                        BottomNavTab.HISTORY -> {
                                            HistoryScreen(
                                                uiState = uiState,
                                                onOpenVoiceAssistant = viewModel::openVoiceAssistant
                                            )
                                        }

                                        BottomNavTab.PROFILE -> {
                                            ProfileScreen(
                                                uiState = uiState,
                                                onToggleOnline = viewModel::toggleOnlineStatus,
                                                onUpdateDriverCode = viewModel::updateProfileDriverCode,
                                                onOpenDeveloperProfile = { showDeveloperProfile = true },
                                                onLogout = {
                                                    selectedTab = BottomNavTab.HOME
                                                    viewModel.logout()
                                                },
                                                onOpenVoiceAssistant = viewModel::openVoiceAssistant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }

                if (!uiState.isVoicePopupVisible) {
                    TopEntryDownloadBanner(
                        banner = uiState.topNotificationBanner,
                        onOpenInvoice = viewModel::openCashMemoReport,
                        onDismiss = viewModel::dismissTopNotificationBanner,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 6.dp)
                    )
                }

                if (showLocationModal) {
                    TractorLocationModalSheet(
                        isDriver = activePortalRole == PortalRole.DRIVER,
                        locations = uiState.tractorLocations,
                        isBusy = uiState.isLoading,
                        onDismiss = { showLocationModal = false },
                        onUpdateMyLocation = { lat, lng, label ->
                            viewModel.updateMyLocation(lat, lng, label)
                        },
                        onAutoUpdateMyLocation = { lat, lng, label ->
                            viewModel.updateMyLocationSilent(lat, lng, label)
                        }
                    )
                }

                VoiceControlPopupOverlay(
                    visible = uiState.isVoicePopupVisible,
                    messages = uiState.voiceChatMessages,
                    isBusy = uiState.isVoiceBusy,
                    isReturnVoiceEnabled = uiState.isReturnVoiceEnabled,
                    isVoiceSpeaking = isVoiceSpeaking,
                    ratePerBigha = uiState.ratePerBigha,
                    topBanner = uiState.topNotificationBanner,
                    onDismiss = viewModel::closeVoiceAssistant,
                    onToggleReturnVoice = viewModel::toggleReturnVoice,
                    onSpeakMessage = { msgText -> voiceSpeaker.speak(msgText) },
                    onStopSpeaking = { voiceSpeaker.stop() },
                    onSubmitTextCommand = viewModel::submitVoiceTextCommand,
                    onSubmitAudioBytes = viewModel::submitVoiceAudioBytes,
                    onOpenInvoice = viewModel::openCashMemoReport,
                    onDismissBanner = viewModel::dismissTopNotificationBanner
                )

                CashMemoInvoiceDialog(
                    report = uiState.activeCashMemoReport,
                    onDismiss = viewModel::closeCashMemoReport
                )
                }
            }
        }
    }
}
