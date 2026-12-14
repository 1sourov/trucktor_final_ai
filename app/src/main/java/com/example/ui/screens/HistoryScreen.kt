package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountingEntry
import com.example.data.model.FuelEntry
import com.example.ui.components.BengaliFormatters
import com.example.ui.components.MinimalTractorTopBar
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.CashGreen
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DriverRedLightSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState
import com.example.ui.voice.VoiceAssistantIconButton

private enum class HistoryFilter(val label: String) {
    ALL("সব"),
    CULTIVATION("চাষ ও টাকা"),
    PAID("পরিশোধ"),
    DUE("বাকি"),
    FUEL("তেল")
}

private sealed class TimelineItem(val sortKey: String, val itemId: String) {
    class Accounting(val entry: AccountingEntry) :
        TimelineItem(entry.createdAt ?: entry.paymentDate, "acc_${entry.id}")
    class Fuel(val entry: FuelEntry) :
        TimelineItem(entry.createdAt ?: entry.entryDate, "fuel_${entry.id}")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onOpenVoiceAssistant: () -> Unit = {}
) {
    val portalColors = LocalPortalColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    // null = All Dates; otherwise specific dd-MM-yyyy date
    var selectedDateFilter by remember { mutableStateOf<String?>(uiState.todayDate) }
    var showDatePicker by remember { mutableStateOf(false) }

    val yesterdayDate = remember { BengaliFormatters.yesterdayDateDdMmYyyy() }

    val dateMatchedAccounting = remember(uiState.accountingEntries, selectedDateFilter) {
        val target = selectedDateFilter
        if (target == null) uiState.accountingEntries
        else uiState.accountingEntries.filter { BengaliFormatters.isSameDate(it.effectiveDate, target) }
    }

    val dateMatchedFuel = remember(uiState.fuelEntries, selectedDateFilter) {
        val target = selectedDateFilter
        if (target == null) uiState.fuelEntries
        else uiState.fuelEntries.filter { BengaliFormatters.isSameDate(it.effectiveDate, target) }
    }

    val dailyKatha = remember(dateMatchedAccounting) { dateMatchedAccounting.sumOf { it.kathaEquivalent } }
    val dailyCash = remember(dateMatchedAccounting) { dateMatchedAccounting.sumOf { it.paidAmount } }
    val dailyDue = remember(dateMatchedAccounting) { dateMatchedAccounting.sumOf { it.dueAmount } }
    val dailyFuelLiters = remember(dateMatchedFuel) { dateMatchedFuel.sumOf { it.liters } }

    val timelineItems = remember(
        dateMatchedAccounting,
        dateMatchedFuel,
        searchQuery,
        selectedFilter
    ) {
        val list = mutableListOf<TimelineItem>()
        if (selectedFilter != HistoryFilter.FUEL) {
            dateMatchedAccounting.forEach { acc ->
                val matchesFilter = when (selectedFilter) {
                    HistoryFilter.ALL, HistoryFilter.CULTIVATION -> true
                    HistoryFilter.PAID -> acc.paymentStatus == "পরিশোধ"
                    HistoryFilter.DUE -> acc.paymentStatus == "বাকি"
                    HistoryFilter.FUEL -> false
                }
                val matchesSearch = searchQuery.isBlank() ||
                    acc.ownerName.contains(searchQuery, ignoreCase = true) ||
                    acc.driverName.contains(searchQuery, ignoreCase = true) ||
                    (acc.note ?: "").contains(searchQuery, ignoreCase = true)
                if (matchesFilter && matchesSearch) {
                    list.add(TimelineItem.Accounting(acc))
                }
            }
        }
        if (selectedFilter == HistoryFilter.ALL || selectedFilter == HistoryFilter.FUEL) {
            dateMatchedFuel.forEach { fuel ->
                val matchesSearch = searchQuery.isBlank() ||
                    fuel.driverName.contains(searchQuery, ignoreCase = true) ||
                    (fuel.note ?: "").contains(searchQuery, ignoreCase = true)
                if (matchesSearch) {
                    list.add(TimelineItem.Fuel(fuel))
                }
            }
        }
        list.sortedByDescending { it.sortKey }
    }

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
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("মালিক বা গ্রাহকের নাম দিয়ে খুঁজুন...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "মুছুন")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )
            }

            // Date Selection Bar (Today / Yesterday / Pick Date / All Dates)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedDateFilter == uiState.todayDate,
                        onClick = { selectedDateFilter = uiState.todayDate },
                        label = { Text("আজ (${uiState.todayDate})") },
                        modifier = Modifier.testTag("history_date_today")
                    )
                    FilterChip(
                        selected = selectedDateFilter == yesterdayDate,
                        onClick = { selectedDateFilter = yesterdayDate },
                        label = { Text("গতকাল") },
                        modifier = Modifier.testTag("history_date_yesterday")
                    )
                    FilterChip(
                        selected = selectedDateFilter != null &&
                            selectedDateFilter != uiState.todayDate &&
                            selectedDateFilter != yesterdayDate,
                        onClick = { showDatePicker = true },
                        leadingIcon = {
                            Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                if (selectedDateFilter != null &&
                                    selectedDateFilter != uiState.todayDate &&
                                    selectedDateFilter != yesterdayDate
                                ) selectedDateFilter!! else "তারিখ বাছুন"
                            )
                        },
                        modifier = Modifier.testTag("history_date_pick")
                    )
                    FilterChip(
                        selected = selectedDateFilter == null,
                        onClick = { selectedDateFilter = null },
                        label = { Text("সব দিন") },
                        modifier = Modifier.testTag("history_date_all")
                    )
                }
            }

            // Daily Summary Card for Selected Date (or All Dates)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (selectedDateFilter != null) {
                                "তারিখের সারসংক্ষেপ • $selectedDateFilter"
                            } else {
                                "সকল দিনের মোট সারসংক্ষেপ"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = TextSecondaryDark,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DailyMiniStat("চাষ", BengaliFormatters.formatBighaKatha(dailyKatha), AgriGreen)
                            DailyMiniStat("নগদ", BengaliFormatters.formatTaka(dailyCash), CashGreen)
                            DailyMiniStat("বাকি", BengaliFormatters.formatTaka(dailyDue), DueRedText)
                            DailyMiniStat("তেল", "${BengaliFormatters.formatDecimal(dailyFuelLiters)} লি.", DriverRedAccent)
                        }
                    }
                }
            }

            // Category Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            if (timelineItems.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = TextSecondaryDark.copy(alpha = 0.5f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "এই তারিখে কোনো ইতিহাস পাওয়া যায়নি",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextSecondaryDark
                            )
                        }
                    }
                }
            } else {
                items(timelineItems, key = { it.itemId }) { item ->
                    when (item) {
                        is TimelineItem.Accounting -> HistoryAccountingCard(item.entry, portalColors.cardBorder)
                        is TimelineItem.Fuel -> HistoryFuelCard(item.entry, portalColors.cardBorder)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            selectedDateFilter = BengaliFormatters.formatDateMillis(it)
                        }
                        showDatePicker = false
                    }
                ) { Text("নির্বাচন করুন") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("বাতিল") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun DailyMiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                color = color,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun HistoryAccountingCard(entry: AccountingEntry, borderColor: Color) {
    val timeLabel = BengaliFormatters.extractTimeLabel(entry.entryTime, entry.createdAt)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = AgriGreenLight,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Agriculture,
                    contentDescription = null,
                    tint = AgriGreen,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${entry.ownerName} • ${BengaliFormatters.formatBighaKatha(entry.kathaEquivalent)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = buildString {
                        append(entry.effectiveDate)
                        if (timeLabel.isNotBlank()) append(" • $timeLabel")
                        append(" • চালক: ${entry.driverName}")
                    },
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                )
                Text(
                    text = "নগদ: ${BengaliFormatters.formatTaka(entry.paidAmount)} • বাকি: ${BengaliFormatters.formatTaka(entry.dueAmount)}",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextPrimaryDark)
                )
                if (!entry.note.isNullOrBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = BengaliFormatters.formatTaka(entry.totalAmount),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                PaymentStatusBadge(status = entry.paymentStatus)
            }
        }
    }
}

@Composable
private fun HistoryFuelCard(fuel: FuelEntry, borderColor: Color) {
    val timeLabel = BengaliFormatters.extractTimeLabel(fuel.entryTime, fuel.createdAt)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = DriverRedLightSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalGasStation,
                        contentDescription = null,
                        tint = DriverRedAccent,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (fuel.liters > 0.0) {
                            "তেল • ${BengaliFormatters.formatDecimal(fuel.liters)} লিটার"
                        } else {
                            fuel.note?.takeIf { it.isNotBlank() } ?: "ট্রেড / খরচ এন্ট্রি"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = buildString {
                            append(fuel.entryDate)
                            if (timeLabel.isNotBlank()) append(" • $timeLabel")
                            append(" • ${fuel.driverName}")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                    )
                }
            }
            Text(
                text = BengaliFormatters.formatTaka(fuel.costAmount),
                style = MaterialTheme.typography.titleSmall.copy(
                    color = DriverRedAccent,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}
