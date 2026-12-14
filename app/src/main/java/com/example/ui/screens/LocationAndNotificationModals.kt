package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.AppNotificationItem
import com.example.data.model.TractorLocation
import com.example.ui.components.BengaliFormatters
import com.example.ui.components.TractorBrandLogoMark
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.TextSecondaryDark
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TractorLocationModalSheet(
    isDriver: Boolean,
    locations: List<TractorLocation>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onUpdateMyLocation: (lat: Double, lng: Double, label: String) -> Unit,
    onAutoUpdateMyLocation: (lat: Double, lng: Double, label: String) -> Unit = onUpdateMyLocation
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val portalColors = LocalPortalColors.current
    var locationPermissionError by remember { mutableStateOf<String?>(null) }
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
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLocationPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    @SuppressLint("MissingPermission")
    fun fetchAndSubmitGpsLocation() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    onUpdateMyLocation(
                        loc.latitude,
                        loc.longitude,
                        "লাইভ জিপিএস (${String.format("%.4f", loc.latitude)}, ${String.format("%.4f", loc.longitude)})"
                    )
                } else {
                    client.lastLocation.addOnSuccessListener { last ->
                        if (last != null) {
                            onUpdateMyLocation(
                                last.latitude,
                                last.longitude,
                                "সর্বশেষ অবস্থান (${String.format("%.4f", last.latitude)}, ${String.format("%.4f", last.longitude)})"
                            )
                        } else {
                            locationPermissionError = "জিপিএস অবস্থান পাওয়া যায়নি। ফোনের লোকেশন চালু আছে কিনা দেখুন।"
                        }
                    }
                }
            }
            .addOnFailureListener {
                locationPermissionError = "জিপিএস অবস্থান সংগ্রহ করতে ব্যর্থ হয়েছে।"
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) {
            locationPermissionError = null
            fetchAndSubmitGpsLocation()
        } else {
            locationPermissionError = "ট্রাক্টরের অবস্থান আপডেট করতে লোকেশন অনুমতি প্রয়োজন।"
        }
    }

    // Automatically track live GPS updates while the modal is open and permission is already granted
    @SuppressLint("MissingPermission")
    DisposableEffect(isDriver, hasLocationPermission) {
        if (!isDriver || !hasLocationPermission) {
            onDispose {}
        } else {
            val client = LocationServices.getFusedLocationProviderClient(context)
            var lastSentLat: Double? = null
            var lastSentLng: Double? = null

            fun submitIfMoved(lat: Double, lng: Double, label: String) {
                val prevLat = lastSentLat
                val prevLng = lastSentLng
                if (prevLat != null && prevLng != null) {
                    val distance = FloatArray(1)
                    Location.distanceBetween(prevLat, prevLng, lat, lng, distance)
                    if (distance[0] < 10f) return
                }
                lastSentLat = lat
                lastSentLng = lng
                locationPermissionError = null
                onAutoUpdateMyLocation(lat, lng, label)
            }

            client.lastLocation.addOnSuccessListener { last ->
                if (last != null) {
                    submitIfMoved(
                        last.latitude,
                        last.longitude,
                        "স্বয়ংক্রিয় জিপিএস (${String.format("%.4f", last.latitude)}, ${String.format("%.4f", last.longitude)})"
                    )
                }
            }

            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { fresh ->
                    if (fresh != null) {
                        submitIfMoved(
                            fresh.latitude,
                            fresh.longitude,
                            "লাইভ জিপিএস (${String.format("%.4f", fresh.latitude)}, ${String.format("%.4f", fresh.longitude)})"
                        )
                    }
                }

            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 8000L)
                .setMinUpdateIntervalMillis(5000L)
                .setMinUpdateDistanceMeters(10f)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    submitIfMoved(
                        loc.latitude,
                        loc.longitude,
                        "লাইভ জিপিএস (${String.format("%.4f", loc.latitude)}, ${String.format("%.4f", loc.longitude)})"
                    )
                }

                override fun onLocationAvailability(availability: LocationAvailability) {
                    if (!availability.isLocationAvailable) {
                        locationPermissionError = "ফোনের জিপিএস/লোকেশন সেবা বন্ধ আছে। চালু করলে স্বয়ংক্রিয়ভাবে আপডেট হবে।"
                    } else if (locationPermissionError?.contains("জিপিএস") == true) {
                        locationPermissionError = null
                    }
                }
            }

            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            onDispose {
                client.removeLocationUpdates(callback)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TractorBrandLogoMark(size = 48.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "ট্রাক্টরের বর্তমান অবস্থান",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "সর্বশেষ আপডেটকৃত জিপিএস লোকেশন",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                    )
                }
            }

            if (isDriver) {
                if (hasLocationPermission) {
                    Surface(
                        color = AgriGreenLight,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "✓ স্বয়ংক্রিয় লাইভ জিপিএস চালু আছে — অবস্থান নিজ থেকেই আপডেট হচ্ছে",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = AgriGreen,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Button(
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasFine || hasCoarse) {
                            hasLocationPermission = true
                            fetchAndSubmitGpsLocation()
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = portalColors.primaryActionBg,
                        contentColor = portalColors.primaryActionText
                    ),
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("update_gps_location_button")
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("বর্তমান লোকেশন আপডেট করুন", fontWeight = FontWeight.Bold)
                }
            }

            if (!locationPermissionError.isNullOrBlank()) {
                Surface(color = DuePinkSurface, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = locationPermissionError!!,
                        style = MaterialTheme.typography.bodySmall.copy(color = DueRedText),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
            }

            if (locations.isEmpty()) {
                Surface(
                    color = AgriGreenLight,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "এখনো কোনো ট্রাক্টরের অবস্থান আপডেট করা হয়নি।",
                        style = MaterialTheme.typography.bodyMedium.copy(color = AgriGreen),
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(260.dp)
                ) {
                    items(locations, key = { it.id }) { loc ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, portalColors.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.LocationOn,
                                            contentDescription = null,
                                            tint = DriverRedAccent
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${loc.driverName} (${loc.driverCode ?: "TR-01"})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                                Text(
                                    text = "অক্ষাংশ: ${String.format("%.5f", loc.latitude)}, দ্রাঘিমাংশ: ${String.format("%.5f", loc.longitude)}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                                )
                                Text(
                                    text = "আপডেট: ${BengaliFormatters.formatIsoTimeShort(loc.updatedAt)}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val uri = Uri.parse(
                                            "geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(loc.driverName)})"
                                        )
                                        val intent = Intent(Intent.ACTION_VIEW, uri)
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            val webUri = Uri.parse(
                                                "https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
                                            )
                                            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                                        }
                                    },
                                    shape = RoundedCornerShape(50.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ম্যাপে দেখুন", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsModalSheet(
    notifications: List<AppNotificationItem>,
    onDismiss: () -> Unit
) {
    val portalColors = LocalPortalColors.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = portalColors.primaryActionBg
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "নোটিফিকেশন",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }

            if (notifications.isEmpty()) {
                Text(
                    text = "নতুন কোনো নোটিফিকেশন নেই।",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondaryDark),
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(280.dp)
                ) {
                    items(notifications, key = { it.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, portalColors.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = item.timeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.message,
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
