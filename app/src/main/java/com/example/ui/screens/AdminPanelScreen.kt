package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.SubscriptionStatus
import com.example.data.model.UserProfile
import com.example.ui.components.AccountStatusBadge
import com.example.ui.components.RenewalContactCard
import com.example.ui.components.SubscriptionProgressBar
import com.example.ui.components.SubscriptionStatusBadge
import com.example.ui.components.TractorBrandLogoMark
import com.example.ui.components.openDialer
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DriverRedDeep
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.OwnerBorderLight
import com.example.ui.theme.OwnerScaffoldBg
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.PendingAmberText
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState
import com.example.utils.SubscriptionCalculator
import com.example.utils.SubscriptionSnapshot

private enum class AdminStatusFilter(val label: String) {
    ALL("সব"),
    SUB_ACTIVE("সক্রিয়"),
    SUB_EXPIRING_SOON("মেয়াদ শেষের পথে"),
    SUB_EXPIRED("মেয়াদ শেষ"),
    PENDING("অনুমোদনের অপেক্ষায়"),
    BLOCKED("ব্লক করা হয়েছে")
}

private data class AccountWithSnapshot(
    val profile: UserProfile,
    val snapshot: SubscriptionSnapshot
)

@Composable
fun AdminPanelScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onToggleAllVerification: (Boolean) -> Unit,
    onApprove: (String) -> Unit,
    onBlock: (String) -> Unit,
    onUnblock: (String) -> Unit,
    onRenewAccount: (UserProfile) -> Unit,
    onUpdateAdminCredentials: (newEmail: String, newPassword: String, confirmPassword: String, onSuccess: () -> Unit) -> Unit,
    onOpenDeveloperProfile: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(AdminStatusFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showCredentialsDialog by remember { mutableStateOf(false) }
    var inspectedUserId by remember { mutableStateOf<String?>(null) }
    var pendingRenewUser by remember { mutableStateOf<UserProfile?>(null) }

    val enrichedAccounts = remember(uiState.adminAccounts, uiState.subscriptionClockMillis) {
        uiState.adminAccounts.map { account ->
            AccountWithSnapshot(
                profile = account,
                snapshot = SubscriptionCalculator.evaluate(account, uiState.subscriptionClockMillis)
            )
        }
    }

    val counts = remember(enrichedAccounts) {
        mapOf(
            AdminStatusFilter.ALL to enrichedAccounts.size,
            AdminStatusFilter.SUB_ACTIVE to enrichedAccounts.count { it.snapshot.status == SubscriptionStatus.ACTIVE },
            AdminStatusFilter.SUB_EXPIRING_SOON to enrichedAccounts.count { it.snapshot.status == SubscriptionStatus.EXPIRING_SOON },
            AdminStatusFilter.SUB_EXPIRED to enrichedAccounts.count { it.snapshot.status == SubscriptionStatus.EXPIRED },
            AdminStatusFilter.PENDING to enrichedAccounts.count { it.profile.statusEnum == AccountStatus.PENDING },
            AdminStatusFilter.BLOCKED to enrichedAccounts.count { it.profile.statusEnum == AccountStatus.BLOCKED }
        )
    }

    val filteredAccounts = remember(enrichedAccounts, selectedFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        enrichedAccounts.filter { item ->
            val matchesFilter = when (selectedFilter) {
                AdminStatusFilter.ALL -> true
                AdminStatusFilter.SUB_ACTIVE -> item.snapshot.status == SubscriptionStatus.ACTIVE
                AdminStatusFilter.SUB_EXPIRING_SOON -> item.snapshot.status == SubscriptionStatus.EXPIRING_SOON
                AdminStatusFilter.SUB_EXPIRED -> item.snapshot.status == SubscriptionStatus.EXPIRED
                AdminStatusFilter.PENDING -> item.profile.statusEnum == AccountStatus.PENDING
                AdminStatusFilter.BLOCKED -> item.profile.statusEnum == AccountStatus.BLOCKED
            }
            val matchesQuery = q.isBlank() ||
                item.profile.fullName.lowercase().contains(q) ||
                item.profile.id.lowercase().contains(q) ||
                item.profile.phone.orEmpty().lowercase().contains(q) ||
                item.profile.driverCode.orEmpty().lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val inspectedItem = remember(enrichedAccounts, inspectedUserId) {
        inspectedUserId?.let { targetId -> enrichedAccounts.firstOrNull { it.profile.id == targetId } }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerScaffoldBg)
            .navigationBarsPadding()
    ) {
        // Minimal Admin Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                TractorBrandLogoMark(size = 28.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ট্রাক্টর বন্ধু • অ্যাডমিন",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = TextPrimaryDark,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showCredentialsDialog = true },
                    modifier = Modifier.testTag("admin_credentials_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = "অ্যাডমিন ইমেইল ও পাসওয়ার্ড সেট",
                        tint = TextPrimaryDark
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("admin_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "রিফ্রেশ",
                        tint = TextPrimaryDark
                    )
                }
                IconButton(
                    onClick = onLogout,
                    modifier = Modifier.testTag("admin_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Logout,
                        contentDescription = "লগআউট",
                        tint = DueRedText
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. All Verification ON/OFF Toggle Card
                item(key = "all_verification") {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.allVerificationEnabled) AgriGreen.copy(alpha = 0.5f) else OwnerBorderLight
                        ),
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
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (uiState.allVerificationEnabled) AgriGreen.copy(alpha = 0.14f)
                                            else DriverRedDeep.copy(alpha = 0.10f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = if (uiState.allVerificationEnabled) AgriGreen else DriverRedDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "অল ভেরিফিকেশন (${if (uiState.allVerificationEnabled) "চালু (ON)" else "বন্ধ (OFF)"})",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = TextPrimaryDark,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = if (uiState.allVerificationEnabled) {
                                            "নতুন ড্রাইভার স্বয়ংক্রিয়ভাবে অনুমোদিত হবে"
                                        } else {
                                            "নতুন অ্যাকাউন্ট অ্যাডমিন অনুমোদনের অপেক্ষায় থাকবে"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = uiState.allVerificationEnabled,
                                onCheckedChange = onToggleAllVerification,
                                enabled = !uiState.isLoading,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = AgriGreen
                                ),
                                modifier = Modifier.testTag("admin_all_verification_switch")
                            )
                        }
                    }
                }

                // 2. Developer Profile Card
                item(key = "developer_card") {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, OwnerBorderLight),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenDeveloperProfile)
                            .testTag("admin_developer_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(DriverRedDeep.copy(alpha = 0.1f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Code,
                                        contentDescription = null,
                                        tint = DriverRedDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "ডেভেলপার (Developer)",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = TextPrimaryDark,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = "${uiState.developerProfile.fullName} • ছবি ও প্রোফাইল",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "ডেভেলপার প্রোফাইল খুলুন",
                                tint = TextSecondaryDark
                            )
                        }
                    }
                }

                // 3. Renewal Contact Card
                item(key = "renewal_contact") {
                    RenewalContactCard(
                        onCallClick = { openDialer(context) }
                    )
                }

                // 4. Real Subscription Overview Counts
                item(key = "summary_counts") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminMetricChip(
                            label = "মোট ইউজার",
                            count = counts[AdminStatusFilter.ALL] ?: 0,
                            accent = TextPrimaryDark,
                            bg = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        AdminMetricChip(
                            label = "সক্রিয়",
                            count = counts[AdminStatusFilter.SUB_ACTIVE] ?: 0,
                            accent = AgriGreen,
                            bg = AgriGreenLight,
                            modifier = Modifier.weight(1f)
                        )
                        AdminMetricChip(
                            label = "শেষের পথে",
                            count = counts[AdminStatusFilter.SUB_EXPIRING_SOON] ?: 0,
                            accent = PendingAmberText,
                            bg = PendingAmberBg,
                            modifier = Modifier.weight(1f)
                        )
                        AdminMetricChip(
                            label = "মেয়াদ শেষ",
                            count = counts[AdminStatusFilter.SUB_EXPIRED] ?: 0,
                            accent = DueRedText,
                            bg = DuePinkSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 5. Search Bar (Name, User ID, Phone)
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("নাম, ইউজার আইডি বা ফোন নম্বর দিয়ে খুঁজুন") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "মুছুন")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White, RoundedCornerShape(14.dp))
                            .testTag("admin_user_search_input")
                    )
                }

                // 6. Status Filter Chips
                item(key = "filter_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminStatusFilter.entries.forEach { filter ->
                            val count = counts[filter] ?: 0
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text("${filter.label} ($count)") },
                                modifier = Modifier.testTag("admin_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    item(key = "error_banner") {
                        Surface(
                            color = DuePinkSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall.copy(color = DueRedText),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // 7. User Account List / Loading / Empty State
                if (uiState.isRefreshing && uiState.adminAccounts.isEmpty()) {
                    item(key = "loading_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = DriverRedAccent)
                        }
                    }
                } else if (filteredAccounts.isEmpty()) {
                    item(key = "empty_state") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, OwnerBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = TextSecondaryDark,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "কোনো অ্যাকাউন্ট পাওয়া যায়নি",
                                    style = MaterialTheme.typography.titleMedium.copy(color = TextSecondaryDark)
                                )
                            }
                        }
                    }
                } else {
                    items(filteredAccounts, key = { it.profile.id }) { item ->
                        AdminAccountCard(
                            account = item.profile,
                            snapshot = item.snapshot,
                            isBusy = uiState.isLoading,
                            onViewDetails = { inspectedUserId = item.profile.id },
                            onRenew = { pendingRenewUser = item.profile },
                            onApprove = { onApprove(item.profile.id) },
                            onBlock = { onBlock(item.profile.id) },
                            onUnblock = { onUnblock(item.profile.id) }
                        )
                    }
                }
            }
        }
    }

    if (inspectedItem != null) {
        AdminUserDetailsDialog(
            account = inspectedItem.profile,
            snapshot = inspectedItem.snapshot,
            isBusy = uiState.isLoading,
            onDismiss = { inspectedUserId = null },
            onRenew = { pendingRenewUser = inspectedItem.profile },
            onApprove = { onApprove(inspectedItem.profile.id) },
            onBlock = { onBlock(inspectedItem.profile.id) },
            onUnblock = { onUnblock(inspectedItem.profile.id) },
            onCallUser = {
                inspectedItem.profile.phone?.let { phone -> openDialer(context, phone) }
            }
        )
    }

    if (pendingRenewUser != null) {
        val target = pendingRenewUser!!
        val currentSnap = remember(target, uiState.subscriptionClockMillis) {
            SubscriptionCalculator.evaluate(target, uiState.subscriptionClockMillis)
        }
        val previewReq = remember(target, uiState.subscriptionClockMillis) {
            SubscriptionCalculator.computeRenewalWindow(
                existing = target.subscription,
                profileCreatedAtIso = target.createdAt,
                userId = target.id,
                nowMillis = uiState.subscriptionClockMillis
            )
        }
        val previewExpiryMillis = remember(previewReq) {
            SubscriptionCalculator.parseIsoMillis(previewReq.expiryDate)
        }
        AlertDialog(
            onDismissRequest = { if (!uiState.isLoading) pendingRenewUser = null },
            title = {
                Text(
                    text = "অ্যাকাউন্ট রিনিউ নিশ্চিত করুন",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.fullName} (${target.phone ?: target.id.take(8)})",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = if (currentSnap.isExpired) {
                            "মেয়াদ শেষ হওয়ায় আজ থেকে নতুন ১ বছরের মেয়াদ শুরু হবে।"
                        } else {
                            "অবশিষ্ট ${currentSnap.remainingDays} দিনের সাথে আরও ১ বছর যুক্ত হবে।"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                    )
                    Surface(
                        color = AgriGreenLight,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "বর্তমান মেয়াদ: ${currentSnap.expiryDateDisplay}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimaryDark)
                            )
                            Text(
                                text = "নতুন মেয়াদ: ${SubscriptionCalculator.formatReadableDate(previewExpiryMillis)}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = AgriGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenewAccount(target)
                        pendingRenewUser = null
                    },
                    enabled = !uiState.isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = AgriGreen),
                    modifier = Modifier.testTag("admin_confirm_renew_button")
                ) {
                    Text("নিশ্চিত রিনিউ", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRenewUser = null }) {
                    Text("বাতিল")
                }
            }
        )
    }

    if (showCredentialsDialog) {
        AdminCredentialsDialog(
            currentEmail = uiState.currentUser?.email.orEmpty(),
            isBusy = uiState.isLoading,
            onDismiss = { showCredentialsDialog = false },
            onSave = { newEmail, newPass, confirmPass ->
                onUpdateAdminCredentials(newEmail, newPass, confirmPass) {
                    showCredentialsDialog = false
                }
            }
        )
    }
}

@Composable
private fun AdminMetricChip(
    label: String,
    count: Int,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OwnerBorderLight),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminAccountCard(
    account: UserProfile,
    snapshot: SubscriptionSnapshot,
    isBusy: Boolean,
    onViewDetails: () -> Unit,
    onRenew: () -> Unit,
    onApprove: () -> Unit,
    onBlock: () -> Unit,
    onUnblock: () -> Unit
) {
    val renewButtonColor = when (snapshot.status) {
        SubscriptionStatus.ACTIVE -> AgriGreen
        SubscriptionStatus.EXPIRING_SOON -> PendingAmberText
        SubscriptionStatus.EXPIRED -> DueRedText
    }
    val cardBorderColor = when (snapshot.status) {
        SubscriptionStatus.EXPIRED -> DueRedText.copy(alpha = 0.45f)
        SubscriptionStatus.EXPIRING_SOON -> PendingAmberText.copy(alpha = 0.45f)
        SubscriptionStatus.ACTIVE -> OwnerBorderLight
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, cardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onViewDetails)
            .testTag("admin_account_card_${account.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row: Name, phone, short ID + Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = null,
                            tint = TextSecondaryDark,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = account.phone ?: "নম্বর নেই",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "ID: ${account.id.take(8)}... • কোড: ${account.driverCode ?: "TR-01"}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SubscriptionStatusBadge(status = snapshot.status)
                    AccountStatusBadge(statusDb = account.accountStatus)
                }
            }

            // Package + Start & Expiry Dates
            Surface(
                color = OwnerScaffoldBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = snapshot.packageName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = TextPrimaryDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "শুরু",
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
                                text = "মেয়াদ শেষ",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark)
                            )
                            Text(
                                text = snapshot.expiryDateDisplay,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (snapshot.isExpired) DueRedText else TextPrimaryDark,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    SubscriptionProgressBar(snapshot = snapshot)
                }
            }

            // Primary Subscription Actions: Renew + Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRenew,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = renewButtonColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_renew_${account.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Autorenew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("RENEW ACCOUNT", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onViewDetails,
                    border = BorderStroke(1.dp, OwnerBorderLight),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_details_${account.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("বিস্তারিত", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            // Existing Account Status Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (account.statusEnum) {
                    AccountStatus.PENDING -> {
                        Button(
                            onClick = onApprove,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = AgriGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_approve_${account.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("অ্যাকাউন্ট অনুমোদন", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onBlock,
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DueRedText),
                            border = BorderStroke(1.dp, DueRedText.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_block_${account.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("অ্যাকাউন্ট ব্লক", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    AccountStatus.APPROVED -> {
                        OutlinedButton(
                            onClick = onBlock,
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DueRedText),
                            border = BorderStroke(1.dp, DueRedText.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_block_${account.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("অ্যাকাউন্ট ব্লক", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    AccountStatus.BLOCKED -> {
                        Button(
                            onClick = onUnblock,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = AgriGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_unblock_${account.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("অ্যাকাউন্ট আনব্লক", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUserDetailsDialog(
    account: UserProfile,
    snapshot: SubscriptionSnapshot,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onRenew: () -> Unit,
    onApprove: () -> Unit,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onCallUser: () -> Unit
) {
    val renewButtonColor = when (snapshot.status) {
        SubscriptionStatus.ACTIVE -> AgriGreen
        SubscriptionStatus.EXPIRING_SOON -> PendingAmberText
        SubscriptionStatus.EXPIRED -> DueRedText
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = account.fullName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextPrimaryDark,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SubscriptionStatusBadge(status = snapshot.status)
                    AccountStatusBadge(statusDb = account.accountStatus)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRowItem("ইউজারের নাম", account.fullName)
                DetailRowItem("ইউজার আইডি (User ID)", account.id)
                DetailRowItem("ফোন নম্বর", account.phone ?: "নেই")
                DetailRowItem("ড্রাইভার কোড", account.driverCode ?: "TR-01")
                DetailRowItem("অ্যাকাউন্ট তৈরির তারিখ", snapshot.createdDateDisplay)
                HorizontalDivider(color = OwnerBorderLight)
                DetailRowItem("বর্তমান প্যাকেজ", snapshot.packageName)
                DetailRowItem("অ্যাকাউন্ট শুরুর তারিখ", snapshot.startDateDisplay)
                DetailRowItem("মেয়াদ শেষের তারিখ", snapshot.expiryDateDisplay)
                DetailRowItem("অ্যাকাউন্ট স্ট্যাটাস", account.statusEnum.bengaliLabel)
                DetailRowItem("সাবস্ক্রিপশন স্ট্যাটাস", snapshot.status.bengaliLabel)
                DetailRowItem("অবশিষ্ট সময়", snapshot.remainingTimeLabel)
                DetailRowItem(
                    "রিনিউ স্ট্যাটাস",
                    if (snapshot.hasBeenRenewed) "রিনিউ করা হয়েছে" else "প্রাথমিক প্যাকেজ"
                )
                DetailRowItem("সর্বশেষ রিনিউ তারিখ", snapshot.renewalDateDisplay)

                Spacer(modifier = Modifier.height(4.dp))
                SubscriptionProgressBar(snapshot = snapshot)

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onRenew,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = renewButtonColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_dialog_renew_button")
                ) {
                    Icon(Icons.Filled.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("RENEW ACCOUNT (১ বছর)", fontWeight = FontWeight.Bold)
                }

                if (!account.phone.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onCallUser,
                        border = BorderStroke(1.dp, AgriGreen),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AgriGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ইউজারকে কল করুন (${account.phone})", fontWeight = FontWeight.SemiBold)
                    }
                }

                when (account.statusEnum) {
                    AccountStatus.PENDING -> {
                        Button(
                            onClick = onApprove,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = AgriGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("অ্যাকাউন্ট অনুমোদন করুন", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    AccountStatus.APPROVED -> {
                        OutlinedButton(
                            onClick = onBlock,
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DueRedText),
                            border = BorderStroke(1.dp, DueRedText.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("অ্যাকাউন্ট ব্লক করুন", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    AccountStatus.BLOCKED -> {
                        Button(
                            onClick = onUnblock,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = AgriGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("অ্যাকাউন্ট আনব্লক করুন", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("বন্ধ করুন", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun DetailRowItem(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = TextPrimaryDark,
                fontWeight = FontWeight.SemiBold
            )
        )
    }
}

@Composable
private fun AdminCredentialsDialog(
    currentEmail: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (newEmail: String, newPassword: String, confirmPassword: String) -> Unit
) {
    var newEmail by remember(currentEmail) { mutableStateOf(currentEmail) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "অ্যাডমিন আইডি ও পাসওয়ার্ড সেট",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "নিরাপদভাবে অ্যাডমিন লগইন আইডি (বা ইমেইল) এবং পাসওয়ার্ড পরিবর্তন করুন।",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = newEmail,
                    onValueChange = { newEmail = it },
                    label = { Text("অ্যাডমিন আইডি / ইমেইল") },
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_set_email_input")
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("নতুন পাসওয়ার্ড (ঐচ্ছিক)") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_set_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("পাসওয়ার্ড নিশ্চিত করুন") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_confirm_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(newEmail, newPassword, confirmPassword) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = DriverRedDeep),
                modifier = Modifier.testTag("admin_save_credentials_button")
            ) {
                Text("সংরক্ষণ করুন", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
