package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountingEntry
import com.example.ui.components.BengaliFormatters
import com.example.ui.components.MinimalTractorTopBar
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TractorBrandLogoMark
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.CashGreen
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DriverRedLightSurface
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.MoneyOrange
import com.example.ui.theme.OwnerBlackPrimary
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState
import com.example.ui.voice.VoiceAssistantIconButton
import com.example.utils.CustomerDirectoryBuilder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    uiState: MainUiState,
    onSelectDashboardDate: (String) -> Unit,
    onResetDashboardDateToToday: () -> Unit,
    onOpenCultivationHistory: () -> Unit,
    onOpenMoneyDetails: () -> Unit,
    onOpenTotalCustomers: () -> Unit = onOpenMoneyDetails,
    onOpenDueCustomers: () -> Unit = onOpenTotalCustomers,
    onOpenFuelPage: () -> Unit,
    onOpenLandMeasurement: () -> Unit,
    onOpenLocationModal: () -> Unit,
    onOpenHistoryTab: () -> Unit,
    onOpenNewAccounting: () -> Unit,
    onOpenVoiceAssistant: () -> Unit = {}
) {
    val portalColors = LocalPortalColors.current
    val isDriver = portalColors.isDriverTheme
    val latestLocation = uiState.tractorLocations.firstOrNull()
    val latestMeasurement = uiState.landMeasurements.firstOrNull()
    val customerDirectory = remember(uiState.accountingEntries, uiState.customerPhones) {
        CustomerDirectoryBuilder.buildCustomers(uiState.accountingEntries, uiState.customerPhones)
    }
    val dueCustomerCount = remember(customerDirectory) { customerDirectory.count { it.hasDue } }
    val paidCustomerCount = remember(customerDirectory) { customerDirectory.count { it.isCashPaid } }
    var showDatePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(portalColors.scaffoldBg)
    ) {
        MinimalTractorTopBar(
            trailingContent = {
                VoiceAssistantIconButton(onClick = onOpenVoiceAssistant)
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Selected Date Control Bar (drives the 4 large KPI cards + Today's Fuel)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_date_selector_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                onSelectDashboardDate(
                                    BengaliFormatters.shiftDateDdMmYyyy(uiState.selectedDashboardDate, -1)
                                )
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("home_date_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ChevronLeft,
                                contentDescription = "আগের দিন",
                                tint = TextPrimaryDark
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showDatePicker = true }
                                .padding(vertical = 6.dp, horizontal = 8.dp)
                                .testTag("home_date_picker_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = "তারিখ নির্বাচন করুন",
                                tint = if (isDriver) DriverRedAccent else AgriGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.isViewingToday) {
                                    "আজ • ${uiState.selectedDashboardDate}"
                                } else {
                                    "তারিখ • ${uiState.selectedDashboardDate}"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = TextPrimaryDark,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!uiState.isViewingToday) {
                            Surface(
                                color = AgriGreenLight,
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50.dp))
                                    .clickable(onClick = onResetDashboardDateToToday)
                                    .testTag("home_date_today_chip")
                            ) {
                                Text(
                                    text = "আজ",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = AgriGreen,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(2.dp))
                        }

                        IconButton(
                            onClick = {
                                onSelectDashboardDate(
                                    BengaliFormatters.shiftDateDdMmYyyy(uiState.selectedDashboardDate, +1)
                                )
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("home_date_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = "পরের দিন",
                                tint = TextPrimaryDark
                            )
                        }
                    }
                }
            }

            // 2x2 KPI Grid (Real-Time Selected-Date + Overall Totals)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "আজকের মোট জমি চাষ",
                            value = BengaliFormatters.formatBighaKatha(uiState.todayTotalKatha),
                            subtitle = "মোট জমি: ${BengaliFormatters.formatBighaKatha(uiState.totalAllKatha)}",
                            icon = if (isDriver) Icons.Filled.Agriculture else Icons.Filled.Grass,
                            iconTint = if (isDriver) DriverRedAccent else AgriGreen,
                            containerColor = portalColors.statCard1Bg,
                            borderColor = portalColors.cardBorder,
                            onClick = onOpenCultivationHistory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_today_cultivation")
                        )
                        KpiMetricCard(
                            title = "আজকের মোট টাকা",
                            value = BengaliFormatters.formatTaka(uiState.todayTotalAmount),
                            subtitle = "মোট হিসাব: ${BengaliFormatters.formatTaka(uiState.totalAllAmount)}",
                            icon = Icons.Filled.Savings,
                            iconTint = if (isDriver) MoneyOrange else Color(0xFF1565C0),
                            containerColor = portalColors.statCard2Bg,
                            borderColor = portalColors.cardBorder,
                            onClick = onOpenMoneyDetails,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_today_total")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "আজকের নগদ টাকা",
                            value = BengaliFormatters.formatTaka(uiState.todayCashAmount),
                            subtitle = "মোট নগদ: ${BengaliFormatters.formatTaka(uiState.totalAllCash)}",
                            icon = Icons.Filled.Payments,
                            iconTint = CashGreen,
                            containerColor = portalColors.statCard3Bg,
                            borderColor = portalColors.cardBorder,
                            onClick = onOpenMoneyDetails,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_today_cash")
                        )
                        KpiMetricCard(
                            title = "আজকের বাকি টাকা",
                            value = BengaliFormatters.formatTaka(uiState.todayDueAmount),
                            subtitle = "মোট বাকি: ${BengaliFormatters.formatTaka(uiState.totalAllDue)}",
                            icon = Icons.Filled.Percent,
                            iconTint = MoneyOrange,
                            containerColor = portalColors.statCard4Bg,
                            borderColor = portalColors.cardBorder,
                            onClick = onOpenDueCustomers,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_today_due")
                        )
                    }
                }
            }

            // Total Customers Field ("টোটাল কাস্টমার") -> opens full Customer Directory with Red/Green marking & Call icons
            item {
                Card(
                    onClick = onOpenTotalCustomers,
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_total_customers_card")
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
                            Surface(
                                color = AgriGreenLight,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Group,
                                    contentDescription = "টোটাল কাস্টমার",
                                    tint = AgriGreen,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "টোটাল কাস্টমার",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = TextSecondaryDark,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                Text(
                                    text = "${customerDirectory.size} জন",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = TextPrimaryDark,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (dueCustomerCount > 0) {
                                StatusPillBadge(
                                    text = "বাকি $dueCustomerCount",
                                    bgColor = DuePinkSurface,
                                    textColor = DueRedText,
                                    dotColor = DueRedText
                                )
                            }
                            if (paidCustomerCount > 0) {
                                StatusPillBadge(
                                    text = "নগদ $paidCustomerCount",
                                    bgColor = AgriGreenLight,
                                    textColor = CashGreen,
                                    dotColor = CashGreen
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = "টোটাল কাস্টমার দেখুন",
                                tint = TextSecondaryDark
                            )
                        }
                    }
                }
            }

            // Fuel Summary Strip ("আজকের তেল") -> opens dedicated Fuel Calculation page
            item {
                Card(
                    onClick = onOpenFuelPage,
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_fuel_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = DriverRedLightSurface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalGasStation,
                                    contentDescription = "আজকের তেল",
                                    tint = DriverRedAccent,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "আজকের তেল",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = TextSecondaryDark,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                Text(
                                    text = "${BengaliFormatters.formatDecimal(uiState.todayFuelLiters)} লিটার",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = TextPrimaryDark,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = "তেলের হিসাব দেখুন",
                            tint = TextSecondaryDark
                        )
                    }
                }
            }

            // GPS Land Area Measurement Card (Measure Land Area -> জমি মাপুন)
            if (isDriver) {
                item {
                    Card(
                        onClick = onOpenLandMeasurement,
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, portalColors.cardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_measure_land_card")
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
                                Surface(
                                    color = AgriGreenLight,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Grass,
                                        contentDescription = "জমি পরিমাপ",
                                        tint = AgriGreen,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "জমি পরিমাপ (জিপিএস)",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = TextPrimaryDark,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = if (latestMeasurement != null) {
                                            "সর্বশেষ মাপ: ${BengaliFormatters.formatBighaKatha(latestMeasurement.kathaEquivalent)}"
                                        } else {
                                            "জমির চারপাশ ঘুরে বিঘা ও কাঠা মাপুন"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextSecondaryDark
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Button(
                                onClick = onOpenLandMeasurement,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AgriGreen,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(50.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("measure_land_area_button")
                            ) {
                                Text(
                                    text = "জমি মাপুন",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Compact Tractor Current Location Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_location_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TractorBrandLogoMark(size = 56.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isDriver) {
                                    "ট্রাক্টরের বর্তমান অবস্থান"
                                } else {
                                    "ড্রাইভার নং: ${latestLocation?.driverCode ?: "TR-01"}"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = TextPrimaryDark,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (latestLocation != null) {
                                    "চালক: ${latestLocation.driverName}"
                                } else if (isDriver) {
                                    "লাইভ জিপিএস অবস্থান শেয়ার করুন"
                                } else {
                                    "চালক: এখনো লোকেশন আপডেট হয়নি"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextSecondaryDark
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (isDriver) {
                                Button(
                                    onClick = onOpenLocationModal,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = portalColors.primaryActionBg,
                                        contentColor = portalColors.primaryActionText
                                    ),
                                    shape = RoundedCornerShape(50.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("view_location_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "লোকেশন দেখুন",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onOpenLocationModal,
                                    shape = RoundedCornerShape(50.dp),
                                    border = BorderStroke(1.dp, portalColors.cardBorder),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("view_location_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = DriverRedAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "লোকেশন দেখুন",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = OwnerBlackPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Activity Section ("সাম্প্রতিক কার্যক্রম")
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(portalColors.sectionHeaderBg)
                                .clickable(onClick = onOpenHistoryTab)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = portalColors.sectionHeaderText,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "সাম্প্রতিক কার্যক্রম",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = portalColors.sectionHeaderText,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!isDriver) {
                                    Text(
                                        text = "সকল দেখুন",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = AgriGreen,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "সকল কার্যক্রম দেখুন",
                                    tint = if (isDriver) Color.White else AgriGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (!isDriver) {
                            HorizontalDivider(color = portalColors.cardBorder)
                        }

                        val recentItems = uiState.accountingEntries.take(4)
                        if (recentItems.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = TextSecondaryDark.copy(alpha = 0.5f),
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "এখনো কোনো হিসাব সংরক্ষিত নেই",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = TextSecondaryDark
                                    )
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onOpenNewAccounting,
                                    shape = RoundedCornerShape(50.dp)
                                ) {
                                    Text("প্রথম হিসাব যোগ করুন")
                                }
                            }
                        } else {
                            recentItems.forEachIndexed { index, entry ->
                                RecentAccountingRow(entry = entry)
                                if (index < recentItems.lastIndex) {
                                    HorizontalDivider(
                                        color = portalColors.cardBorder,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = BengaliFormatters.parseDateMillis(uiState.selectedDashboardDate)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onSelectDashboardDate(BengaliFormatters.formatDateMillis(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("নির্বাচন করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("বাতিল")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    containerColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = iconTint.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.padding(8.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondaryDark,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondaryDark,
                        fontWeight = FontWeight.SemiBold
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentAccountingRow(entry: AccountingEntry) {
    val timeLabel = BengaliFormatters.extractTimeLabel(entry.entryTime, entry.createdAt)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${entry.ownerName} • ${BengaliFormatters.formatBighaKatha(entry.kathaEquivalent)} • ${BengaliFormatters.formatTaka(entry.totalAmount)}",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TextPrimaryDark,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (timeLabel.isNotBlank()) "${entry.effectiveDate} • $timeLabel" else entry.effectiveDate,
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        PaymentStatusBadge(status = entry.paymentStatus)
    }
}
