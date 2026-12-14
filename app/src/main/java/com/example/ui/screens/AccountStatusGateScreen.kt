package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserProfile
import com.example.ui.components.AccountStatusBadge
import com.example.ui.components.MinimalTractorTopBar
import com.example.ui.components.SubscriptionStatusBadge
import com.example.ui.components.openDialer
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.DriverRedBright
import com.example.ui.theme.DriverRedPrimary
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.OwnerBorderLight
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.PendingAmberText
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.utils.SubscriptionCalculator

@Composable
fun AccountStatusGateScreen(
    profile: UserProfile?,
    isExpired: Boolean = false,
    clockMillis: Long = System.currentTimeMillis(),
    isLoading: Boolean,
    errorMessage: String?,
    onRefreshStatus: () -> Unit,
    onLogout: () -> Unit
) {
    val portalColors = LocalPortalColors.current
    val context = LocalContext.current
    val isBlocked = profile?.statusEnum == AccountStatus.BLOCKED
    val isPending = !isBlocked && !isExpired
    val snapshot = remember(profile, clockMillis) {
        profile?.let { SubscriptionCalculator.evaluate(it, clockMillis) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(portalColors.scaffoldBg)
    ) {
        MinimalTractorTopBar()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(if (isPending) 14.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isPending) {
                PendingAccountCard(
                    profile = profile,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    onRefreshStatus = onRefreshStatus,
                    onLogout = onLogout
                )
            } else {
                Card(
                    modifier = Modifier.widthIn(max = 460.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(
                        1.dp,
                        if (isBlocked || isExpired) DueRedText.copy(alpha = 0.25f) else portalColors.cardBorder
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = if (isBlocked || isExpired) DuePinkSurface else PendingAmberBg,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isBlocked -> Icons.Filled.Block
                                    isExpired -> Icons.Filled.EventBusy
                                    else -> Icons.Filled.HourglassTop
                                },
                                contentDescription = null,
                                tint = if (isBlocked || isExpired) DueRedText else PendingAmberText,
                                modifier = Modifier.padding(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = profile?.fullName ?: "ব্যবহারকারী",
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = TextPrimaryDark,
                                fontWeight = FontWeight.Bold
                            ),
                            textAlign = TextAlign.Center
                        )
                        if (!profile?.phone.isNullOrBlank()) {
                            Text(
                                text = profile?.phone.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = TextSecondaryDark
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        if (isExpired && !isBlocked) {
                            SubscriptionStatusBadge(status = SubscriptionStatus.EXPIRED)
                        } else {
                            AccountStatusBadge(statusDb = profile?.accountStatus ?: "pending")
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = when {
                                isBlocked ->
                                    "আপনার অ্যাকাউন্টটি অ্যাডমিন কর্তৃক ব্লক করা হয়েছে। পুনরায় চালু করতে অ্যাডমিনের সাথে যোগাযোগ করুন।"
                                isExpired ->
                                    "আপনার অ্যাকাউন্টের ১ বছরের মেয়াদ সম্পন্ন হয়েছে। পুনরায় চালু করতে নিচের নির্দেশনা অনুসরণ করুন।"
                                else ->
                                    "আপনার অ্যাকাউন্টটি অ্যাডমিনের অনুমোদনের অপেক্ষায় রয়েছে। অনুমোদন সম্পন্ন হলে নিচের বাটনে চাপ দিন।"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = TextSecondaryDark
                        )

                        if (!isBlocked) {
                            Spacer(modifier = Modifier.height(14.dp))

                            // Renewal Instructions + 01634391325 Call section underneath the status message
                            Surface(
                                color = DuePinkSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, DueRedText.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gate_recharge_section")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = SubscriptionCalculator.EXPIRY_USER_MESSAGE,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = DueRedText,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.testTag("expired_account_message")
                                    )

                                    if (isExpired && snapshot != null) {
                                        HorizontalDivider(color = DueRedText.copy(alpha = 0.16f))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    text = "শুরুর তারিখ",
                                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark)
                                                )
                                                Text(
                                                    text = snapshot.startDateDisplay,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = TextPrimaryDark,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "মেয়াদ শেষের তারিখ",
                                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark)
                                                )
                                                Text(
                                                    text = snapshot.expiryDateDisplay,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = DueRedText,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, OwnerBorderLight),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .background(AgriGreenLight, CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Phone,
                                                        contentDescription = null,
                                                        tint = AgriGreen,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text(
                                                        text = "রিচার্জ ও সহায়তা নম্বর",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            color = TextSecondaryDark
                                                        )
                                                    )
                                                    Text(
                                                        text = SubscriptionCalculator.RENEWAL_CONTACT_PHONE,
                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                            color = TextPrimaryDark,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        modifier = Modifier.testTag("gate_contact_phone")
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Button(
                                                onClick = { openDialer(context) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = AgriGreen,
                                                    contentColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("gate_call_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Call,
                                                    contentDescription = "কল করুন",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("কল করুন", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall.copy(color = DueRedText),
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = onRefreshStatus,
                            enabled = !isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = portalColors.primaryActionBg,
                                contentColor = portalColors.primaryActionText
                            ),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("refresh_status_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("স্ট্যাটাস যাচাই করুন", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("gate_logout_button")
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("অন্য অ্যাকাউন্টে লগইন", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingAccountCard(
    profile: UserProfile?,
    isLoading: Boolean,
    errorMessage: String?,
    onRefreshStatus: () -> Unit,
    onLogout: () -> Unit
) {
    val portalColors = LocalPortalColors.current
    val context = LocalContext.current

    // Smooth, subtle red pulse to draw attention to the Pending status & highlight block
    val infiniteTransition = rememberInfiniteTransition(label = "pending_red_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pending_pulse_progress"
    )

    val cardBorderColor = lerp(
        DueRedText.copy(alpha = 0.16f),
        DriverRedBright.copy(alpha = 0.52f),
        pulseProgress
    )
    val highlightBorderColor = lerp(
        DueRedText.copy(alpha = 0.24f),
        DriverRedBright.copy(alpha = 0.82f),
        pulseProgress
    )
    val highlightSurfaceColor = lerp(
        Color(0xFFFFF8F8),
        DuePinkSurface,
        pulseProgress
    )
    val pulsingRedTextColor = lerp(
        DriverRedPrimary,
        DriverRedBright,
        pulseProgress
    )
    val pulsingDotAlpha = 0.35f + (0.65f * pulseProgress)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 500.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, cardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Custom tractor icon inside a clean circular badge with smooth pulsing red border
            Surface(
                color = Color(0xFFFAFAFA),
                shape = CircleShape,
                border = BorderStroke(2.5.dp, highlightBorderColor),
                shadowElevation = 2.dp,
                modifier = Modifier.size(88.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_pending_tractor),
                        contentDescription = "পেন্ডিং ট্রাক্টর আইকন",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(62.dp)
                            .testTag("pending_tractor_icon")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Compact user identity + unmistakable Pending status banner
            Text(
                text = profile?.fullName ?: "ব্যবহারকারী",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 21.sp
                ),
                textAlign = TextAlign.Center
            )
            if (!profile?.phone.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = profile?.phone.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = TextSecondaryDark,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                color = highlightSurfaceColor,
                shape = CircleShape,
                border = BorderStroke(1.5.dp, highlightBorderColor),
                modifier = Modifier.testTag("pending_status_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(DriverRedBright.copy(alpha = pulsingDotAlpha), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "পেন্ডিং অ্যাকাউন্ট • অনুমোদনের অপেক্ষায়",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = pulsingRedTextColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Compact grouped high-contrast highlight box for Main + Subtitle texts
            Surface(
                color = highlightSurfaceColor,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.6.dp, highlightBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gate_recharge_section")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = SubscriptionCalculator.PENDING_RECHARGE_MESSAGE,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            lineHeight = 23.sp
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("pending_recharge_message")
                    )

                    HorizontalDivider(color = DueRedText.copy(alpha = 0.16f))

                    Text(
                        text = "আপনার অ্যাকাউন্টটি অ্যাডমিনের অনুমোদনের অপেক্ষায় রয়েছে। অনুমোদন সম্পন্ন হলে নিচের বাটনে চাপ দিন।",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color(0xFF2B2F36),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Elevated, cleanly aligned Support Phone & Call bar in the center-lower focal zone
            Surface(
                color = Color(0xFFFDFEFE),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, AgriGreen.copy(alpha = 0.35f)),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(AgriGreenLight, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = AgriGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "রিচার্জ ও সহায়তা নম্বর",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondaryDark,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Text(
                                text = SubscriptionCalculator.RENEWAL_CONTACT_PHONE,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = TextPrimaryDark,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                ),
                                modifier = Modifier.testTag("gate_contact_phone")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = { openDialer(context) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AgriGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("gate_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "কল করুন",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("কল করুন", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = DueRedText,
                        fontWeight = FontWeight.SemiBold
                    ),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onRefreshStatus,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = portalColors.primaryActionBg,
                    contentColor = portalColors.primaryActionText
                ),
                shape = RoundedCornerShape(50.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("refresh_status_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("স্ট্যাটাস যাচাই করুন", fontWeight = FontWeight.ExtraBold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onLogout,
                shape = RoundedCornerShape(50.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("gate_logout_button")
            ) {
                Icon(Icons.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("অন্য অ্যাকাউন্টে লগইন", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun BlockedAccountScreen() {
    val portalColors = LocalPortalColors.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(portalColors.scaffoldBg)
    ) {
        MinimalTractorTopBar()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    color = DuePinkSurface,
                    shape = CircleShape,
                    border = BorderStroke(2.dp, DueRedText.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .size(96.dp)
                        .testTag("blocked_account_icon")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "ব্লক আইকন",
                            tint = DueRedText,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = SubscriptionCalculator.BLOCKED_MAIN_MESSAGE,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = DueRedText
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("blocked_account_message")
                )

                Spacer(modifier = Modifier.height(18.dp))

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, OwnerBorderLight),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blocked_contact_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = SubscriptionCalculator.BLOCKED_CONTACT_MESSAGE,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextPrimaryDark,
                                fontWeight = FontWeight.SemiBold
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("blocked_contact_message")
                        )

                        Surface(
                            color = portalColors.scaffoldBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, OwnerBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .background(AgriGreenLight, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Phone,
                                            contentDescription = null,
                                            tint = AgriGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = SubscriptionCalculator.RENEWAL_CONTACT_PHONE,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = TextPrimaryDark,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.testTag("blocked_contact_phone")
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Button(
                                    onClick = { openDialer(context) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AgriGreen,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("blocked_call_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "কল করুন",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Call", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
