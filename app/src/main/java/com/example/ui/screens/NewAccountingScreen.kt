package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.OfflineCacheStore
import com.example.data.model.AccountingEntry
import com.example.ui.components.BengaliFormatters
import com.example.ui.components.MinimalSubScreenTopBar
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.CashGreen
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.MoneyOrange
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.viewmodel.MainUiState
import kotlin.math.abs
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewAccountingScreen(
    uiState: MainUiState,
    initialLandKatha: Double? = null,
    editingEntry: AccountingEntry? = null,
    onBack: () -> Unit,
    onSave: (
        ownerName: String,
        ownerPhone: String,
        bighaCount: Double,
        kathaCount: Double,
        ratePerBigha: Double,
        totalAmount: Double,
        paidAmount: Double,
        paymentDate: String,
        note: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val portalColors = LocalPortalColors.current
    val isEditMode = editingEntry != null

    val initialLandParts = remember(editingEntry?.id, initialLandKatha) {
        when {
            editingEntry != null -> BengaliFormatters.bighaAndKathaParts(editingEntry.kathaEquivalent)
            initialLandKatha != null && initialLandKatha > 0.0 -> BengaliFormatters.bighaAndKathaParts(initialLandKatha)
            else -> "" to ""
        }
    }

    var ownerName by remember(editingEntry?.id) { mutableStateOf(editingEntry?.ownerName.orEmpty()) }
    var ownerPhone by remember(editingEntry?.id) {
        val initialPhone = editingEntry?.ownerPhone?.takeIf { it.isNotBlank() }
            ?: editingEntry?.ownerName?.let { uiState.customerPhones[OfflineCacheStore.normalizeCustomerKey(it)] }
            ?: ""
        mutableStateOf(initialPhone)
    }
    var bighaInput by remember(editingEntry?.id, initialLandKatha) { mutableStateOf(initialLandParts.first) }
    var kathaInput by remember(editingEntry?.id, initialLandKatha) { mutableStateOf(initialLandParts.second) }

    var ratePerBigha by remember(editingEntry?.id, uiState.ratePerBigha) {
        mutableStateOf(editingEntry?.ratePerBigha ?: uiState.ratePerBigha)
    }
    var showRateEditDialog by remember { mutableStateOf(false) }

    var manualTotalOverride by remember(editingEntry?.id) {
        mutableStateOf(
            editingEntry?.let { entry ->
                val bigha = entry.kathaEquivalent / 20.0
                val autoTotal = (bigha * entry.ratePerBigha).roundToLong().toDouble()
                if (abs(autoTotal - entry.totalAmount) >= 1.0) {
                    entry.totalAmount.roundToLong().toString()
                } else null
            }
        )
    }
    var paidAmountInput by remember(editingEntry?.id) {
        mutableStateOf(
            if (editingEntry != null && editingEntry.paidAmount > 0.0) {
                editingEntry.paidAmount.roundToLong().toString()
            } else ""
        )
    }
    var paymentDate by remember(editingEntry?.id, uiState.selectedDashboardDate) {
        mutableStateOf(
            editingEntry?.effectiveDate?.let { BengaliFormatters.normalizeDateDdMmYyyy(it) }
                ?: uiState.selectedDashboardDate
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var note by remember(editingEntry?.id) { mutableStateOf(editingEntry?.note.orEmpty()) }

    val bighaValue = bighaInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val kathaValue = kathaInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalKatha = (bighaValue * 20.0) + kathaValue
    val bighaEquivalent = totalKatha / 20.0
    val computedTotal = (bighaEquivalent * ratePerBigha).roundToLong().toDouble()
    val effectiveTotalText = manualTotalOverride ?: if (computedTotal > 0) {
        computedTotal.roundToLong().toString()
    } else ""

    val totalAmount = effectiveTotalText.toDoubleOrNull() ?: 0.0
    val paidAmount = paidAmountInput.toDoubleOrNull() ?: 0.0
    val dueAmount = (totalAmount - paidAmount).coerceAtLeast(0.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(portalColors.scaffoldBg)
    ) {
        MinimalSubScreenTopBar(
            onBack = onBack,
            backTestTag = "new_accounting_back_button",
            sectionLabel = if (isEditMode) "হিসাব সম্পাদনা" else "নতুন হিসাব"
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.widthIn(max = 560.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, portalColors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Owner Name
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = Color(0xFF283593),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "মালিকের নাম *",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        placeholder = { Text("নাম লিখুন") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accounting_owner_name_input")
                    )

                    // Optional Owner Phone Number
                    val existingCustomerPhone = remember(ownerName, uiState.customerPhones) {
                        val key = OfflineCacheStore.normalizeCustomerKey(ownerName)
                        if (key.isBlank()) "" else uiState.customerPhones[key].orEmpty()
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Phone,
                                contentDescription = null,
                                tint = CashGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ফোন নম্বর (ঐচ্ছিক)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        if (existingCustomerPhone.isNotBlank() && ownerPhone.isBlank()) {
                            Surface(
                                color = AgriGreenLight,
                                shape = RoundedCornerShape(50.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50.dp))
                                    .clickable { ownerPhone = existingCustomerPhone }
                                    .testTag("accounting_use_saved_phone_chip")
                            ) {
                                Text(
                                    text = "আগের নম্বর: $existingCustomerPhone",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = AgriGreen,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = ownerPhone,
                        onValueChange = { ownerPhone = it },
                        placeholder = { Text("01XXXXXXXXX (না দিলেও চলবে)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accounting_owner_phone_input")
                    )

                    // Land Amount: Bigha + Katha
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Grass,
                            contentDescription = null,
                            tint = AgriGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "জমির পরিমাণ (বিঘা ও কাঠা) *",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = bighaInput,
                            onValueChange = {
                                bighaInput = it
                                manualTotalOverride = null
                            },
                            label = { Text("বিঘা") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("accounting_bigha_input")
                        )

                        OutlinedTextField(
                            value = kathaInput,
                            onValueChange = {
                                kathaInput = it
                                manualTotalOverride = null
                            },
                            label = { Text("কাঠা") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("accounting_katha_input")
                        )
                    }

                    // Green Bigha-Katha Conversion Info Banner
                    Surface(
                        color = AgriGreenLight,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRateEditDialog = true }
                            .testTag("accounting_rate_banner")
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
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = AgriGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "1 বিঘা = 20 কাঠা (প্রতি বিঘা: ${BengaliFormatters.formatTaka(ratePerBigha)})",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = TextPrimaryDark,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    if (totalKatha > 0.0) {
                                        Text(
                                            text = "মোট জমি: ${BengaliFormatters.formatBighaKatha(totalKatha)} (${BengaliFormatters.formatDecimal(totalKatha)} কাঠা)",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = AgriGreen,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "দর পরিবর্তন",
                                tint = AgriGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Total Money
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Savings,
                            contentDescription = null,
                            tint = MoneyOrange,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "মোট টাকা *",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    OutlinedTextField(
                        value = effectiveTotalText,
                        onValueChange = { manualTotalOverride = it },
                        prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accounting_total_input")
                    )

                    // Cash Money
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Payments,
                            contentDescription = null,
                            tint = CashGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "নগদ টাকা *",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    OutlinedTextField(
                        value = paidAmountInput,
                        onValueChange = { paidAmountInput = it },
                        prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accounting_paid_input")
                    )

                    // Due Money Highlighted Box
                    Surface(
                        color = DuePinkSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, DueRedText.copy(alpha = 0.15f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Calculate,
                                    contentDescription = null,
                                    tint = DueRedText,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "বাকি টাকা",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = TextPrimaryDark,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                            Text(
                                text = BengaliFormatters.formatTaka(dueAmount),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = DueRedText,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.testTag("accounting_due_text")
                            )
                        }
                    }

                    // Payment Date
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = Color(0xFF455A64),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "পেমেন্টের তারিখ *",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clickable { showDatePicker = true }
                            .testTag("accounting_date_picker")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = paymentDate,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                            )
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = "তারিখ নির্বাচন করুন",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Note (Optional)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.NoteAlt,
                            contentDescription = null,
                            tint = Color(0xFF455A64),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "নোট (ঐচ্ছিক)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text("নোট লিখুন...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accounting_note_input")
                    )

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = DueRedText,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            onSave(
                                ownerName,
                                ownerPhone,
                                bighaValue,
                                kathaValue,
                                ratePerBigha,
                                totalAmount,
                                paidAmount,
                                paymentDate,
                                note
                            )
                        },
                        enabled = !uiState.isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = portalColors.primaryActionBg,
                            contentColor = portalColors.primaryActionText
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("accounting_save_button")
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Icon(Icons.Filled.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isEditMode) "আপডেট করুন" else "সংরক্ষণ করুন",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = BengaliFormatters.parseDateMillis(paymentDate)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            paymentDate = BengaliFormatters.formatDateMillis(it)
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

    if (showRateEditDialog) {
        var rateInput by remember { mutableStateOf(ratePerBigha.roundToLong().toString()) }
        AlertDialog(
            onDismissRequest = { showRateEditDialog = false },
            title = { Text("প্রতি বিঘার দর পরিবর্তন", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = rateInput,
                    onValueChange = { rateInput = it },
                    label = { Text("প্রতি বিঘা টাকা (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = rateInput.toDoubleOrNull()
                        if (parsed != null && parsed > 0) {
                            ratePerBigha = parsed
                            manualTotalOverride = null
                        }
                        showRateEditDialog = false
                    }
                ) {
                    Text("আপডেট")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRateEditDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}
