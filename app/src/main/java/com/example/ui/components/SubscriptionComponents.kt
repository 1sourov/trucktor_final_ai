package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SubscriptionStatus
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.OwnerBorderLight
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.PendingAmberText
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.utils.SubscriptionCalculator
import com.example.utils.SubscriptionSnapshot

fun openDialer(
    context: Context,
    phone: String = SubscriptionCalculator.RENEWAL_CONTACT_PHONE
) {
    val cleanNumber = phone.trim()
    if (cleanNumber.isBlank()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

@Composable
fun SubscriptionStatusBadge(
    status: SubscriptionStatus,
    modifier: Modifier = Modifier
) {
    when (status) {
        SubscriptionStatus.ACTIVE -> StatusPillBadge(
            text = status.bengaliLabel,
            bgColor = AgriGreenLight,
            textColor = AgriGreen,
            dotColor = AgriGreen,
            modifier = modifier
        )
        SubscriptionStatus.EXPIRING_SOON -> StatusPillBadge(
            text = status.bengaliLabel,
            bgColor = PendingAmberBg,
            textColor = PendingAmberText,
            dotColor = PendingAmberText,
            modifier = modifier
        )
        SubscriptionStatus.EXPIRED -> StatusPillBadge(
            text = status.bengaliLabel,
            bgColor = DuePinkSurface,
            textColor = DueRedText,
            dotColor = DueRedText,
            modifier = modifier
        )
    }
}

@Composable
fun SubscriptionProgressBar(
    snapshot: SubscriptionSnapshot,
    modifier: Modifier = Modifier,
    showPercentage: Boolean = true
) {
    val fillColor = when (snapshot.status) {
        SubscriptionStatus.ACTIVE -> AgriGreen
        SubscriptionStatus.EXPIRING_SOON -> PendingAmberText
        SubscriptionStatus.EXPIRED -> DueRedText
    }
    val trackColor = if (snapshot.isExpired) DuePinkSurface else Color(0xFFECEFF1)
    val trackBorder = if (snapshot.isExpired) DueRedText.copy(alpha = 0.25f) else OwnerBorderLight

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showPercentage) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = snapshot.remainingTimeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (snapshot.isExpired) DueRedText else TextPrimaryDark,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${snapshot.progressPercent}% বাকি",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = fillColor,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50.dp))
                .background(trackColor)
                .border(0.75.dp, trackBorder, RoundedCornerShape(50.dp))
        ) {
            if (snapshot.progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(snapshot.progress.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(50.dp))
                        .background(fillColor)
                )
            }
        }
    }
}

@Composable
fun RenewalContactCard(
    modifier: Modifier = Modifier,
    title: String = "অ্যাকাউন্ট রিনিউ করতে যোগাযোগ করুন",
    phone: String = SubscriptionCalculator.RENEWAL_CONTACT_PHONE,
    onCallClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AgriGreen.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                        .clip(CircleShape)
                        .background(AgriGreenLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = null,
                        tint = AgriGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = TextSecondaryDark,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = phone,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Button(
                onClick = onCallClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AgriGreen,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("renewal_call_button")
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
