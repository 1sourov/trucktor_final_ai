package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DriverRedBright
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.PendingAmberBg
import com.example.ui.theme.PendingAmberText
import com.example.ui.theme.TextPrimaryDark

enum class BottomNavTab(
    val route: String,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
) {
    HOME("home", "হোম", Icons.Filled.Home, Icons.Outlined.Home),
    ACCOUNTING("accounting", "হিসাব", Icons.Filled.Calculate, Icons.Outlined.Calculate),
    HISTORY("history", "ইতিহাস", Icons.Filled.History, Icons.Outlined.History),
    PROFILE("profile", "প্রোফাইল", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun RedSystemStatusBar(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(DriverRedBright)
    )
}

@Composable
fun TractorBrandLogoMark(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val innerPadding = when {
        size >= 64.dp -> 6.dp
        size >= 40.dp -> 4.dp
        else -> 2.dp
    }
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E4E8)),
        modifier = modifier.size(size)
    ) {
        Image(
            painter = painterResource(id = R.drawable.tractor_bondhu_icon),
            contentDescription = "ট্রাক্টর বন্ধু",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }
}

@Composable
fun MinimalTractorTopBar(
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("minimal_brand_bar"),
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
                text = "ট্রাক্টর বন্ধু",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }
    }
}

@Composable
fun MinimalSubScreenTopBar(
    onBack: () -> Unit,
    backTestTag: String,
    sectionLabel: String? = null,
    trailingAction: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(backTestTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "ফিরে যান",
                    tint = TextPrimaryDark
                )
            }
            TractorBrandLogoMark(size = 26.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (sectionLabel.isNullOrBlank()) "ট্রাক্টর বন্ধু" else "ট্রাক্টর বন্ধু • $sectionLabel",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryDark
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingAction != null) {
            trailingAction()
        }
    }
}

@Composable
fun TractorBottomNavigationBar(
    selectedTab: BottomNavTab,
    onTabSelected: (BottomNavTab) -> Unit,
    onAddClick: () -> Unit
) {
    val portalColors = LocalPortalColors.current

    Surface(
        color = portalColors.bottomBarContainer,
        shadowElevation = 10.dp,
        border = if (!portalColors.isDriverTheme) {
            BorderStroke(1.dp, portalColors.cardBorder)
        } else null,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItemView(
                tab = BottomNavTab.HOME,
                selected = selectedTab == BottomNavTab.HOME,
                onClick = { onTabSelected(BottomNavTab.HOME) },
                modifier = Modifier.weight(1f)
            )
            BottomNavItemView(
                tab = BottomNavTab.ACCOUNTING,
                selected = selectedTab == BottomNavTab.ACCOUNTING,
                onClick = { onTabSelected(BottomNavTab.ACCOUNTING) },
                modifier = Modifier.weight(1f)
            )

            // Center + Button
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .offset(y = (-4).dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(portalColors.centerFabBg)
                        .border(
                            width = 2.dp,
                            color = if (portalColors.isDriverTheme) DriverRedAccent.copy(alpha = 0.25f) else Color.White,
                            shape = CircleShape
                        )
                        .clickable(onClick = onAddClick)
                        .testTag("bottom_nav_add_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "নতুন হিসাব",
                        tint = portalColors.centerFabIcon,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            BottomNavItemView(
                tab = BottomNavTab.HISTORY,
                selected = selectedTab == BottomNavTab.HISTORY,
                onClick = { onTabSelected(BottomNavTab.HISTORY) },
                modifier = Modifier.weight(1f)
            )
            BottomNavItemView(
                tab = BottomNavTab.PROFILE,
                selected = selectedTab == BottomNavTab.PROFILE,
                onClick = { onTabSelected(BottomNavTab.PROFILE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomNavItemView(
    tab: BottomNavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val portalColors = LocalPortalColors.current
    val tint = if (selected) portalColors.bottomBarContent else portalColors.bottomBarInactive

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(vertical = 4.dp)
            .testTag("bottom_nav_${tab.route}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = tint
            ),
            maxLines = 1
        )
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    dotColor: Color? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = textColor,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun PaymentStatusBadge(status: String) {
    val isPaid = status == "পরিশোধ"
    StatusPillBadge(
        text = if (isPaid) "নগদ পরিশোধ" else status,
        bgColor = if (isPaid) AgriGreenLight else DuePinkSurface,
        textColor = if (isPaid) com.example.ui.theme.CashGreen else DueRedText,
        dotColor = if (isPaid) com.example.ui.theme.CashGreen else DueRedText
    )
}

@Composable
fun AccountStatusBadge(statusDb: String) {
    when (statusDb.lowercase()) {
        "approved" -> StatusPillBadge(
            text = "অনুমোদিত",
            bgColor = AgriGreenLight,
            textColor = AgriGreen,
            dotColor = AgriGreen
        )
        "blocked" -> StatusPillBadge(
            text = "ব্লক করা হয়েছে",
            bgColor = DuePinkSurface,
            textColor = DueRedText,
            dotColor = DueRedText
        )
        else -> StatusPillBadge(
            text = "অনুমোদনের অপেক্ষায়",
            bgColor = PendingAmberBg,
            textColor = PendingAmberText,
            dotColor = PendingAmberText
        )
    }
}
