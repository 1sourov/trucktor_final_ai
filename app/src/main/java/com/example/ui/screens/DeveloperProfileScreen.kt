package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.PortalRole
import com.example.ui.components.MinimalSubScreenTopBar
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState

@Composable
fun DeveloperProfileScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onRefreshDeveloper: () -> Unit,
    onUploadPhoto: (Uri) -> Unit
) {
    BackHandler(onBack = onBack)

    val portalColors = LocalPortalColors.current
    val dev = uiState.developerProfile
    val displayName = if (dev.fullName.isBlank() || dev.fullName.contains("Saurav", ignoreCase = true)) {
        "Sourov Khan"
    } else {
        dev.fullName
    }
    val isAdmin = uiState.currentUser?.portalRole == PortalRole.ADMIN

    LaunchedEffect(Unit) {
        onRefreshDeveloper()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadPhoto(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(portalColors.scaffoldBg)
    ) {
        MinimalSubScreenTopBar(
            onBack = onBack,
            backTestTag = "developer_back_button",
            sectionLabel = "ডেভেলপার পরিচিতি"
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, portalColors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.widthIn(max = 640.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    val isWideTablet = maxWidth >= 500.dp

                    if (isWideTablet) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DeveloperPhotoFrame(
                                    photoUrl = dev.photoUrl,
                                    accentColor = portalColors.primaryActionBg
                                )
                                if (isAdmin) {
                                    AdminUploadPhotoButton(
                                        isLoading = uiState.isLoading,
                                        containerColor = portalColors.primaryActionBg,
                                        contentColor = portalColors.primaryActionText,
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    )
                                }
                            }

                            DeveloperDetailsColumn(
                                fullName = displayName,
                                age = dev.age,
                                location = dev.location,
                                cardBorder = portalColors.cardBorder,
                                isAdmin = isAdmin,
                                errorMessage = uiState.errorMessage,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            DeveloperPhotoFrame(
                                photoUrl = dev.photoUrl,
                                accentColor = portalColors.primaryActionBg
                            )

                            if (isAdmin) {
                                AdminUploadPhotoButton(
                                    isLoading = uiState.isLoading,
                                    containerColor = portalColors.primaryActionBg,
                                    contentColor = portalColors.primaryActionText,
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                )
                            }

                            DeveloperDetailsColumn(
                                fullName = displayName,
                                age = dev.age,
                                location = dev.location,
                                cardBorder = portalColors.cardBorder,
                                isAdmin = isAdmin,
                                errorMessage = uiState.errorMessage,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeveloperPhotoFrame(
    photoUrl: String?,
    accentColor: Color
) {
    // Original aspect ratio of developer_sourov_khan.png is 1117 x 1408
    Surface(
        color = Color(0xFFF8FAFC),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 3.dp,
        modifier = Modifier
            .width(184.dp)
            .heightIn(min = 180.dp, max = 260.dp)
            .border(2.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Sourov Khan",
                placeholder = painterResource(id = R.drawable.developer_sourov_khan),
                error = painterResource(id = R.drawable.developer_sourov_khan),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1117f / 1408f)
                    .clip(RoundedCornerShape(18.dp))
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.developer_sourov_khan),
                contentDescription = "Sourov Khan",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1117f / 1408f)
                    .clip(RoundedCornerShape(18.dp))
            )
        }
    }
}

@Composable
private fun AdminUploadPhotoButton(
    isLoading: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(50.dp),
        modifier = Modifier
            .height(48.dp)
            .testTag("admin_upload_developer_photo_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = contentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("ছবি পরিবর্তন করুন", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DeveloperDetailsColumn(
    fullName: String,
    age: Int,
    location: String,
    cardBorder: Color,
    isAdmin: Boolean,
    errorMessage: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = AgriGreenLight,
                shape = RoundedCornerShape(50.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Code,
                        contentDescription = null,
                        tint = AgriGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Developer • অ্যাপ ডেভেলপার",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = AgriGreen,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = fullName,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimaryDark,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.testTag("developer_name_text")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = null,
                    tint = AgriGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        HorizontalDivider(color = cardBorder)

        DeveloperDetailRow(
            icon = Icons.Filled.Person,
            label = "Developer",
            value = fullName
        )

        DeveloperDetailRow(
            icon = Icons.Filled.Cake,
            label = "বয়স (Age)",
            value = "$age"
        )

        DeveloperDetailRow(
            icon = Icons.Filled.LocationOn,
            label = "ঠিকানা (Location)",
            value = location
        )

        if (!errorMessage.isNullOrBlank()) {
            Surface(color = DuePinkSurface, shape = RoundedCornerShape(10.dp)) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall.copy(color = DueRedText),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                )
            }
        }

        if (isAdmin) {
            Surface(color = AgriGreenLight, shape = RoundedCornerShape(10.dp)) {
                Text(
                    text = "অ্যাডমিন অনুমোদিত: এখান থেকে আপলোড করা ছবি ড্রাইভার ও অ্যাডমিন সব অ্যাপে স্বয়ংক্রিয়ভাবে আপডেট হবে।",
                    style = MaterialTheme.typography.bodySmall.copy(color = AgriGreen),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun DeveloperDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            color = Color(0xFFF5F6F8),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextSecondaryDark,
                modifier = Modifier.padding(8.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}
