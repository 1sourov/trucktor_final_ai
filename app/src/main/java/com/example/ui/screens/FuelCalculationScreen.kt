package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FuelEntry
import com.example.ui.components.BengaliFormatters
import com.example.ui.components.MinimalSubScreenTopBar
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DriverRedLightSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.PendingAmberText
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuelCalculationScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSaveFuel: (
        liters: Double,
        costAmount: Double,
        entryDate: String,
        entryTime: String,
        note: String,
        onSuccess: () -> Unit
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val portalColors = LocalPortalColors.current

    var litersInput by remember { mutableStateOf("") }
    var costInput by remember { mutableStateOf("") }
    var entryDate by remember { mutableStateOf(BengaliFormatters.todayDateDdMmYyyy()) }
    var entryTime by remember { mutableStateOf(BengaliFormatters.nowTimeFormatted()) }
    var noteInput by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(portalColors.scaffoldBg)
    ) {
        MinimalSubScreenTopBar(
            onBack = onBack,
            backTestTag = "fuel_page_back_button",
            sectionLabel = "তেলের হিসাব"
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
                .imePadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Today's Fuel Summary + Total Summary
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, portalColors.cardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "আজকের মোট তেল",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${BengaliFormatters.formatDecimal(uiState.todayFuelLiters)} লিটার",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = DriverRedAccent,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.testTag("fuel_page_today_total")
                            )
                        }
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, portalColors.cardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "সর্বমোট তেল",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${BengaliFormatters.formatDecimal(uiState.totalAllFuelLiters)} লিটার",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextPrimaryDark,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            // Fuel Entry Form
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
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "নতুন তেলের হিসাব যোগ করুন",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )

                        OutlinedTextField(
                            value = litersInput,
                            onValueChange = { litersInput = it },
                            label = { Text("তেলের পরিমাণ (লিটার) *") },
                            placeholder = { Text("যেমন: 10") },
                            leadingIcon = {
                                Icon(Icons.Filled.LocalGasStation, contentDescription = null, tint = DriverRedAccent)
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fuel_liters_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                color = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clickable { showDatePicker = true }
                                    .testTag("fuel_date_picker")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("তারিখ *", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark))
                                        Text(entryDate, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                    }
                                    Icon(Icons.Filled.CalendarToday, contentDescription = "তারিখ", modifier = Modifier.size(18.dp))
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                color = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clickable {
                                        val cal = Calendar.getInstance()
                                        TimePickerDialog(
                                            context,
                                            { _, hour, minute ->
                                                entryTime = BengaliFormatters.formatHourMinute(hour, minute)
                                            },
                                            cal.get(Calendar.HOUR_OF_DAY),
                                            cal.get(Calendar.MINUTE),
                                            false
                                        ).show()
                                    }
                                    .testTag("fuel_time_picker")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("সময় *", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondaryDark))
                                        Text(entryTime, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                    }
                                    Icon(Icons.Filled.AccessTime, contentDescription = "সময়", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = costInput,
                                onValueChange = { costInput = it },
                                label = { Text("খরচ (৳ ঐচ্ছিক)") },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fuel_cost_input")
                            )
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it },
                                label = { Text("নোট (ঐচ্ছিক)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("fuel_note_input")
                            )
                        }

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall.copy(color = DueRedText)
                            )
                        }

                        Button(
                            onClick = {
                                val liters = litersInput.toDoubleOrNull() ?: 0.0
                                val cost = costInput.toDoubleOrNull() ?: 0.0
                                onSaveFuel(liters, cost, entryDate, entryTime, noteInput) {
                                    litersInput = ""
                                    costInput = ""
                                    noteInput = ""
                                    entryTime = BengaliFormatters.nowTimeFormatted()
                                }
                            },
                            enabled = !uiState.isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = portalColors.primaryActionBg,
                                contentColor = portalColors.primaryActionText
                            ),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("fuel_save_button")
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(Icons.Filled.Save, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("সংরক্ষণ করুন", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Fuel History Header
            item {
                Text(
                    text = "তেলের ইতিহাস (${uiState.fuelEntries.size})",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TextPrimaryDark,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (uiState.fuelEntries.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, portalColors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "এখনো কোনো তেলের হিসাব সংরক্ষিত নেই",
                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondaryDark)
                            )
                        }
                    }
                }
            } else {
                items(uiState.fuelEntries, key = { it.id }) { fuel ->
                    DedicatedFuelHistoryCard(fuel = fuel)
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
                            entryDate = BengaliFormatters.formatDateMillis(it)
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
private fun DedicatedFuelHistoryCard(fuel: FuelEntry) {
    val portalColors = LocalPortalColors.current
    val timeLabel = BengaliFormatters.extractTimeLabel(fuel.entryTime, fuel.createdAt)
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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = DriverRedLightSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalGasStation,
                        contentDescription = null,
                        tint = DriverRedAccent,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (fuel.liters > 0.0) {
                            "${BengaliFormatters.formatDecimal(fuel.liters)} লিটার"
                        } else {
                            fuel.note?.takeIf { it.isNotBlank() } ?: "ট্রেড / খরচ এন্ট্রি"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = buildString {
                            append(fuel.entryDate)
                            if (timeLabel.isNotBlank()) append(" • $timeLabel")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                    )
                    Text(
                        text = "চালক: ${fuel.driverName}",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                    )
                    if (!fuel.note.isNullOrBlank()) {
                        Text(
                            text = fuel.note,
                            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimaryDark)
                        )
                    }
                }
            }
            if (fuel.costAmount > 0) {
                Text(
                    text = BengaliFormatters.formatTaka(fuel.costAmount),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = DriverRedAccent,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}
