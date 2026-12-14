package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.GpsCoordinate
import com.example.data.model.LandMeasurement
import com.example.ui.components.BengaliFormatters
import com.example.ui.components.MinimalSubScreenTopBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.AgriGold
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.CashGreen
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.PendingAmberText
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState
import com.example.utils.LandAreaMetrics
import com.example.utils.LandGeometry
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import kotlin.math.cos

@Composable
fun LandMeasurementScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSaveMeasurement: (
        points: List<GpsCoordinate>,
        areaKatha: Double,
        areaSqMeters: Double,
        perimeterMeters: Double,
        startedAt: String,
        endedAt: String,
        note: String,
        onSuccess: (LandMeasurement) -> Unit
    ) -> Unit,
    onDeleteMeasurement: (LandMeasurement) -> Unit,
    onUseInAccounting: (kathaAmount: Double, measurementId: String?) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val portalColors = LocalPortalColors.current
    val locationManager = remember {
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    }

    fun checkPermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun checkLocationEnabled(): Boolean =
        locationManager?.let { LocationManagerCompat.isLocationEnabled(it) } ?: true

    var hasLocationPermission by remember { mutableStateOf(checkPermissionGranted()) }
    var isDeviceLocationEnabled by remember { mutableStateOf(checkLocationEnabled()) }
    var hasPromptedPermission by remember { mutableStateOf(false) }

    var currentFix by remember { mutableStateOf<GpsCoordinate?>(null) }
    var gpsStatusMessage by remember { mutableStateOf("জিপিএস চালু হচ্ছে...") }
    var isMeasuring by remember { mutableStateOf(false) }
    var hasCompletedRound by remember { mutableStateOf(false) }
    var startTimeText by remember { mutableStateOf("") }
    var endTimeText by remember { mutableStateOf("") }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var noteInput by remember { mutableStateOf("") }
    var isSavedCurrent by remember { mutableStateOf(false) }
    var savedMeasurementId by remember { mutableStateOf<String?>(null) }
    var measurementToDelete by remember { mutableStateOf<LandMeasurement?>(null) }

    val recordedPoints = remember { mutableStateListOf<GpsCoordinate>() }
    var finalizedMetrics by remember { mutableStateOf<LandAreaMetrics?>(null) }

    val liveMetrics by remember {
        derivedStateOf {
            LandGeometry.calculateMetrics(recordedPoints.toList())
        }
    }

    fun handleIncomingLocation(location: Location) {
        val fix = GpsCoordinate(
            lat = location.latitude,
            lng = location.longitude,
            accuracy = if (location.hasAccuracy()) location.accuracy else 0f,
            timestampMs = System.currentTimeMillis()
        )
        if (!fix.lat.isFinite() || !fix.lng.isFinite() || (fix.lat == 0.0 && fix.lng == 0.0)) return
        currentFix = fix
        isDeviceLocationEnabled = true
        gpsStatusMessage = if (fix.accuracy > 0f) {
            "সক্রিয় • নির্ভুলতা ±${fix.accuracy.toInt()} মি."
        } else {
            "সক্রিয় • জিপিএস সংযুক্ত"
        }
        if (isMeasuring && LandGeometry.shouldRecordPoint(fix, recordedPoints)) {
            recordedPoints.add(fix)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLocationPermission = checkPermissionGranted()
                isDeviceLocationEnabled = checkLocationEnabled()
                if (!isDeviceLocationEnabled) {
                    gpsStatusMessage = "ফোনের লোকেশন (GPS) বন্ধ আছে।"
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        isDeviceLocationEnabled = checkLocationEnabled()
        gpsStatusMessage = when {
            !granted -> "জমি মাপার জন্য লোকেশন অনুমতি প্রয়োজন।"
            !isDeviceLocationEnabled -> "ফোনের লোকেশন (GPS) বন্ধ আছে।"
            else -> "জিপিএস সিগন্যাল খোঁজা হচ্ছে..."
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLocationPermission && !hasPromptedPermission) {
            hasPromptedPermission = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Active measurement timer
    LaunchedEffect(isMeasuring) {
        if (isMeasuring) {
            elapsedSeconds = 0L
            while (isMeasuring) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    // Dual-provider high-accuracy GPS tracking (FusedLocation + native LocationManager fallback)
    @SuppressLint("MissingPermission")
    DisposableEffect(hasLocationPermission, isDeviceLocationEnabled) {
        if (!hasLocationPermission) {
            onDispose {}
        } else {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
                .setMinUpdateIntervalMillis(1000L)
                .setMinUpdateDistanceMeters(0f)
                .setGranularity(Granularity.GRANULARITY_PERMISSION_LEVEL)
                .setWaitForAccurateLocation(false)
                .build()

            client.lastLocation.addOnSuccessListener { last ->
                if (last != null && currentFix == null) {
                    handleIncomingLocation(last)
                }
            }

            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { fresh ->
                    if (fresh != null) {
                        handleIncomingLocation(fresh)
                    }
                }

            val fusedCallback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    handleIncomingLocation(loc)
                }

                override fun onLocationAvailability(availability: LocationAvailability) {
                    isDeviceLocationEnabled = checkLocationEnabled()
                    if (!availability.isLocationAvailable && !isDeviceLocationEnabled) {
                        gpsStatusMessage = "ফোনের জিপিএস/লোকেশন সেবা চালু করুন।"
                    }
                }
            }

            try {
                client.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
            } catch (_: Exception) {
            }

            // Native LocationManager fallback guarantees fixes on devices/emulators without Play Services updates
            val nativeListener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    handleIncomingLocation(location)
                }

                @Deprecated("Deprecated in Android API")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

                override fun onProviderEnabled(provider: String) {
                    isDeviceLocationEnabled = true
                }

                override fun onProviderDisabled(provider: String) {
                    isDeviceLocationEnabled = checkLocationEnabled()
                }
            }

            try {
                if (locationManager != null) {
                    if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        locationManager.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER,
                            1500L,
                            0f,
                            nativeListener,
                            Looper.getMainLooper()
                        )
                    }
                    if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                        locationManager.requestLocationUpdates(
                            LocationManager.NETWORK_PROVIDER,
                            2500L,
                            0f,
                            nativeListener,
                            Looper.getMainLooper()
                        )
                    }
                    if (currentFix == null) {
                        val lastGps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                            ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                        if (lastGps != null) {
                            handleIncomingLocation(lastGps)
                        }
                    }
                }
            } catch (_: Exception) {
            }

            onDispose {
                try {
                    client.removeLocationUpdates(fusedCallback)
                } catch (_: Exception) {
                }
                try {
                    locationManager?.removeUpdates(nativeListener)
                } catch (_: Exception) {
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun requestImmediateFix() {
        if (!hasLocationPermission) return
        isDeviceLocationEnabled = checkLocationEnabled()
        if (!isDeviceLocationEnabled) {
            gpsStatusMessage = "ফোনের লোকেশন (GPS) বন্ধ আছে।"
            return
        }
        gpsStatusMessage = "জিপিএস সিগন্যাল আপডেট হচ্ছে..."
        try {
            LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { fresh ->
                    if (fresh != null) {
                        handleIncomingLocation(fresh)
                    }
                }
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(portalColors.scaffoldBg)
    ) {
        MinimalSubScreenTopBar(
            onBack = onBack,
            backTestTag = "land_measure_back_button",
            sectionLabel = "জমি পরিমাপ"
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // GPS Status & Measurement Status Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (currentFix != null) Icons.Filled.GpsFixed else Icons.Filled.GpsNotFixed,
                                    contentDescription = null,
                                    tint = if (currentFix != null) AgriGreen else PendingAmberText,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "জিপিএস স্ট্যাটাস",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark)
                                    )
                                    Text(
                                        text = when {
                                            !hasLocationPermission -> "লোকেশন অনুমতি দেওয়া হয়নি"
                                            !isDeviceLocationEnabled -> "ফোনের জিপিএস/লোকেশন বন্ধ আছে"
                                            else -> gpsStatusMessage
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (currentFix != null && isDeviceLocationEnabled) AgriGreen else PendingAmberText
                                        )
                                    )
                                }
                            }

                            StatusPillBadge(
                                text = when {
                                    isMeasuring -> "পরিমাপ চলছে"
                                    hasCompletedRound -> "পরিমাপ সম্পন্ন"
                                    else -> "প্রস্তুত"
                                },
                                bgColor = when {
                                    isMeasuring -> DuePinkSurface
                                    hasCompletedRound -> AgriGreenLight
                                    else -> PendingAmberBg
                                },
                                textColor = when {
                                    isMeasuring -> DueRedText
                                    hasCompletedRound -> AgriGreen
                                    else -> PendingAmberText
                                },
                                dotColor = when {
                                    isMeasuring -> DriverRedAccent
                                    hasCompletedRound -> AgriGreen
                                    else -> PendingAmberText
                                }
                            )
                        }

                        if (!hasLocationPermission) {
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = portalColors.primaryActionBg),
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("লোকেশন অনুমতি দিন", fontWeight = FontWeight.Bold)
                            }
                        } else if (!isDeviceLocationEnabled) {
                            Button(
                                onClick = {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                    } catch (_: Exception) {
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DriverRedAccent),
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("সেটিংস থেকে লোকেশন চালু করুন", fontWeight = FontWeight.Bold)
                            }
                        } else if (currentFix != null) {
                            Text(
                                text = "বর্তমান অবস্থান: ${String.format("%.6f", currentFix!!.lat)}, ${String.format("%.6f", currentFix!!.lng)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark)
                            )
                        }
                    }
                }
            }

            // Live Boundary Path & Polygon Visualizer
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "জমির সীমানা ও লাইভ পথ",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            if (isMeasuring) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Timer,
                                        contentDescription = null,
                                        tint = DriverRedAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = BengaliFormatters.formatDurationSeconds(elapsedSeconds),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = DriverRedAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }

                        LiveBoundaryCanvas(
                            points = recordedPoints.toList(),
                            currentFix = currentFix,
                            isClosed = hasCompletedRound,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MiniMeasureStat("সীমানা বিন্দু", "${recordedPoints.size} টি")
                            MiniMeasureStat(
                                "পরিধি",
                                "${BengaliFormatters.formatDecimal(liveMetrics.perimeterMeters)} মি."
                            )
                            MiniMeasureStat(
                                "আয়তন",
                                BengaliFormatters.formatBighaKatha(liveMetrics.areaKatha)
                            )
                        }

                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            placeholder = { Text("জমির নোট / গ্রাহকের নাম (ঐচ্ছিক)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isMeasuring) {
                            Surface(
                                color = AgriGreenLight,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (recordedPoints.isEmpty()) {
                                        "প্রথম জিপিএস বিন্দু নেওয়া হচ্ছে — ট্রাক্টর চালিয়ে জমির চারপাশ ঘুরুন।"
                                    } else {
                                        "স্বয়ংক্রিয় জিপিএস ট্র্যাকিং চলছে (${recordedPoints.size} টি বিন্দু) — জমির চারপাশ ঘুরে শুরুতে ফিরে 'পরিমাপ শেষ করুন' চাপুন।"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = AgriGreen,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Automatic Start / Finish Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!isMeasuring) {
                                Button(
                                    onClick = {
                                        if (!hasLocationPermission) {
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                            return@Button
                                        }
                                        if (!checkLocationEnabled()) {
                                            isDeviceLocationEnabled = false
                                            gpsStatusMessage = "ফোনের জিপিএস/লোকেশন বন্ধ আছে।"
                                            return@Button
                                        }
                                        recordedPoints.clear()
                                        currentFix?.let { recordedPoints.add(it) }
                                        finalizedMetrics = null
                                        hasCompletedRound = false
                                        isSavedCurrent = false
                                        savedMeasurementId = null
                                        startTimeText = BengaliFormatters.nowTimeFormatted()
                                        endTimeText = ""
                                        isMeasuring = true
                                        requestImmediateFix()
                                    },
                                    enabled = hasLocationPermission && isDeviceLocationEnabled,
                                    colors = ButtonDefaults.buttonColors(containerColor = AgriGreen),
                                    shape = RoundedCornerShape(50.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("land_measure_start_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (hasCompletedRound) "আবার মাপুন" else "পরিমাপ শুরু করুন",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Button(
                                    onClick = {
                                        currentFix?.let { fix ->
                                            if (LandGeometry.shouldRecordPoint(fix, recordedPoints, minDistanceMeters = 0.5)) {
                                                recordedPoints.add(fix)
                                            }
                                        }
                                        isMeasuring = false
                                        hasCompletedRound = true
                                        val finishedTime = BengaliFormatters.nowTimeFormatted()
                                        endTimeText = finishedTime
                                        val metrics = LandGeometry.calculateMetrics(recordedPoints.toList())
                                        finalizedMetrics = metrics
                                        if (recordedPoints.size >= 3 && metrics.areaKatha > 0.0) {
                                            onSaveMeasurement(
                                                recordedPoints.toList(),
                                                metrics.areaKatha,
                                                metrics.areaSqMeters,
                                                metrics.perimeterMeters,
                                                startTimeText,
                                                finishedTime,
                                                noteInput
                                            ) { saved ->
                                                savedMeasurementId = saved.id
                                                isSavedCurrent = true
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DriverRedAccent),
                                    shape = RoundedCornerShape(50.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("land_measure_stop_button")
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("পরিমাপ শেষ করুন", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Completed Result Card
            if (hasCompletedRound && finalizedMetrics != null) {
                val result = finalizedMetrics!!
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = AgriGreenLight),
                        border = BorderStroke(1.dp, AgriGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("land_measure_result_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AgriGreen)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "পরিমাপের ফলাফল",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = AgriGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }

                            if (recordedPoints.size < 3 || result.areaKatha <= 0.0) {
                                Text(
                                    text = "সঠিক ক্ষেত্রফল পেতে জমির চারপাশে ঘুরে কমপক্ষে ৩টি ভিন্ন জিপিএস পয়েন্ট সংগ্রহ করুন (সংগৃহীত: ${recordedPoints.size} টি)।",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = DueRedText)
                                )
                            } else {
                                Text(
                                    text = BengaliFormatters.formatBighaKatha(result.areaKatha),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        color = TextPrimaryDark,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.testTag("land_measure_result_bigha_katha")
                                )
                                Text(
                                    text = "মোট ${BengaliFormatters.formatDecimal(result.areaKatha)} কাঠা • বর্গমিটার: ${BengaliFormatters.formatDecimal(result.areaSqMeters)} ব.মি.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "শুরু: $startTimeText",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "শেষ: $endTimeText",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val centroid = LandGeometry.computeCentroid(recordedPoints)
                                if (centroid != null) {
                                    OutlinedButton(
                                        onClick = {
                                            val uri = Uri.parse(
                                                "geo:${centroid.lat},${centroid.lng}?q=${centroid.lat},${centroid.lng}(Measured+Land)"
                                            )
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                            } catch (_: Exception) {
                                                val webUri = Uri.parse("https://maps.google.com/?q=${centroid.lat},${centroid.lng}")
                                                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                                            }
                                        },
                                        shape = RoundedCornerShape(50.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("ম্যাপে দেখুন", maxLines = 1)
                                    }
                                }

                                if (recordedPoints.size >= 3 && result.areaKatha > 0.0) {
                                    OutlinedButton(
                                        onClick = { onUseInAccounting(result.areaKatha, savedMeasurementId) },
                                        shape = RoundedCornerShape(50.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("হিসাবে নিন", maxLines = 1)
                                    }
                                }
                            }

                            if (isSavedCurrent) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "✓ স্বয়ংক্রিয়ভাবে সংরক্ষিত হয়েছে এবং হোম ড্যাশবোর্ডে যোগ হয়েছে",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = AgriGreen,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            } else if (recordedPoints.size >= 3 && result.areaKatha > 0.0) {
                                Button(
                                    onClick = {
                                        onSaveMeasurement(
                                            recordedPoints.toList(),
                                            result.areaKatha,
                                            result.areaSqMeters,
                                            result.perimeterMeters,
                                            startTimeText,
                                            endTimeText,
                                            noteInput
                                        ) { saved ->
                                            savedMeasurementId = saved.id
                                            isSavedCurrent = true
                                        }
                                    },
                                    enabled = !uiState.isLoading,
                                    colors = ButtonDefaults.buttonColors(containerColor = portalColors.primaryActionBg),
                                    shape = RoundedCornerShape(50.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("land_measure_save_button")
                                ) {
                                    if (uiState.isLoading) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Icon(Icons.Filled.Save, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("পরিমাপ সংরক্ষণ করুন", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Saved Measurements List
            if (uiState.landMeasurements.isNotEmpty()) {
                item {
                    Text(
                        text = "পূর্ববর্তী পরিমাপসমূহ",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(uiState.landMeasurements, key = { it.id }) { m ->
                    SavedLandMeasurementCard(
                        measurement = m,
                        onUseInAccounting = { onUseInAccounting(m.kathaEquivalent, m.id) },
                        onDelete = { measurementToDelete = m }
                    )
                }
            }
        }
    }

    measurementToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { measurementToDelete = null },
            title = { Text("জমির পরিমাপ মুছবেন?", fontWeight = FontWeight.Bold) },
            text = {
                Text("${BengaliFormatters.formatBighaKatha(target.kathaEquivalent)} (${target.effectiveDate}) পরিমাপটি মুছে ফেলতে চান?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMeasurement(target)
                        measurementToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DriverRedAccent)
                ) {
                    Text("মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { measurementToDelete = null }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
private fun LiveBoundaryCanvas(
    points: List<GpsCoordinate>,
    currentFix: GpsCoordinate?,
    isClosed: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFFF3F8F4),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, AgriGreen.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (points.isEmpty() && currentFix == null) {
                Text(
                    text = "জিপিএস সিগন্যাল পেলে সীমানা পথ এখানে দেখা যাবে",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp)
                ) {
                    val allCoords = buildList {
                        addAll(points)
                        if (currentFix != null) add(currentFix)
                    }
                    if (allCoords.isEmpty()) return@Canvas

                    val minLat = allCoords.minOf { it.lat }
                    val maxLat = allCoords.maxOf { it.lat }
                    val minLng = allCoords.minOf { it.lng }
                    val maxLng = allCoords.maxOf { it.lng }
                    val centerLat = (minLat + maxLat) / 2.0
                    val centerLng = (minLng + maxLng) / 2.0
                    val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.1)

                    // Project relative meters from bounding box center to preserve true shape & center properly
                    val halfSpanX = (((maxLng - minLng) / 2.0) * cosLat).coerceAtLeast(0.00006)
                    val halfSpanY = ((maxLat - minLat) / 2.0).coerceAtLeast(0.00006)
                    val pad = 16f
                    val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                    val usableH = (size.height - pad * 2).coerceAtLeast(1f)
                    val scale = minOf(usableW / (2.0 * halfSpanX), usableH / (2.0 * halfSpanY)).toFloat()

                    fun toOffset(coord: GpsCoordinate): Offset {
                        val dx = ((coord.lng - centerLng) * cosLat).toFloat() * scale
                        val dy = (coord.lat - centerLat).toFloat() * scale
                        return Offset(
                            x = size.width / 2f + dx,
                            y = size.height / 2f - dy
                        )
                    }

                    // Background survey grid
                    val gridStep = 40f
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(
                            color = AgriGreen.copy(alpha = 0.08f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f
                        )
                        x += gridStep
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(
                            color = AgriGreen.copy(alpha = 0.08f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f
                        )
                        y += gridStep
                    }

                    if (points.size >= 2) {
                        val offsets = points.map { toOffset(it) }
                        val path = Path().apply {
                            moveTo(offsets.first().x, offsets.first().y)
                            for (i in 1 until offsets.size) {
                                lineTo(offsets[i].x, offsets[i].y)
                            }
                            if (isClosed && offsets.size >= 3) {
                                close()
                            }
                        }

                        if (offsets.size >= 3) {
                            val fillPath = Path().apply {
                                addPath(path)
                                if (!isClosed) close()
                            }
                            drawPath(
                                path = fillPath,
                                color = AgriGreen.copy(alpha = 0.20f)
                            )
                            if (!isClosed) {
                                drawLine(
                                    color = AgriGreen.copy(alpha = 0.55f),
                                    start = offsets.last(),
                                    end = offsets.first(),
                                    strokeWidth = 3f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                )
                            }
                        }

                        drawPath(
                            path = path,
                            color = DriverRedAccent,
                            style = Stroke(
                                width = 6f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        offsets.forEachIndexed { idx, pt ->
                            drawCircle(
                                color = if (idx == 0) CashGreen else AgriGold,
                                radius = if (idx == 0) 9f else 5.5f,
                                center = pt
                            )
                        }
                    }

                    currentFix?.let { fix ->
                        val cur = toOffset(fix)
                        drawCircle(
                            color = Color(0xFF1565C0).copy(alpha = 0.25f),
                            radius = 18f,
                            center = cur
                        )
                        drawCircle(
                            color = Color(0xFF1565C0),
                            radius = 8f,
                            center = cur
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMeasureStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                color = TextPrimaryDark,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun SavedLandMeasurementCard(
    measurement: LandMeasurement,
    onUseInAccounting: () -> Unit,
    onDelete: () -> Unit
) {
    val portalColors = LocalPortalColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, portalColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = BengaliFormatters.formatBighaKatha(measurement.kathaEquivalent),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = AgriGreen,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "${measurement.effectiveDate} • শুরু ${measurement.startedAt} - শেষ ${measurement.endedAt}",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                )
                if (!measurement.note.isNullOrBlank()) {
                    Text(
                        text = measurement.note,
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onUseInAccounting,
                    shape = RoundedCornerShape(50.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("হিসাবে নিন", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "মুছুন",
                        tint = DueRedText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
