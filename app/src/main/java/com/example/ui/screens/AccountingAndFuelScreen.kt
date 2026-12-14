package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.OfflineCacheStore
import com.example.data.model.AccountingEntry
import com.example.data.repository.TractorRepository
import com.example.ui.components.BengaliFormatters
import com.example.ui.components.MinimalTractorTopBar
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.AgriGreen
import com.example.ui.theme.AgriGreenLight
import com.example.ui.theme.CashGreen
import com.example.ui.theme.DriverRedAccent
import com.example.ui.theme.DuePinkSurface
import com.example.ui.theme.DueRedText
import com.example.ui.theme.LocalPortalColors
import com.example.ui.theme.TextPrimaryDark
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.viewmodel.MainUiState
import com.example.ui.voice.VoiceAssistantIconButton
import com.example.utils.CustomerDirectoryBuilder
import com.example.utils.CustomerDirectoryItem
import kotlin.math.roundToLong

enum class AccountingSubSection(val label: String) {
    CUSTOMER_LIST("টোটাল কাস্টমার"),
    ACCOUNTING("জমির হিসাব")
}

private enum class AccountingStatusFilter(val label: String) {
    ALL("সব"),
    TODAY("আজকের"),
    PAID("নগদ/পরিশোধ"),
    DUE("বাকি")
}

enum class CustomerFilter(val label: String) {
    ALL("সব কাস্টমার"),
    DUE("বাকি"),
    PAID("নগদ পরিশোধ")
}

@Composable
fun AccountingAndFuelScreen(
    uiState: MainUiState,
    initialSubSection: AccountingSubSection = AccountingSubSection.ACCOUNTING,
    initialCustomerFilter: CustomerFilter = CustomerFilter.ALL,
    launchTriggerKey: Int = 0,
    onOpenNewAccounting: () -> Unit,
    onSettleDue: (AccountingEntry, Double) -> Unit,
    onSettleCustomerDue: (String, Double) -> Unit = { _, _ -> },
    onSaveCustomerPhone: (String, String) -> Unit = { _, _ -> },
    onEditEntry: (AccountingEntry) -> Unit,
    onDeleteEntry: (AccountingEntry) -> Unit,
    onOpenVoiceAssistant: () -> Unit = {}
) {
    val context = LocalContext.current
    val portalColors = LocalPortalColors.current
    var activeSubSection by remember { mutableStateOf(initialSubSection) }
    var statusFilter by remember { mutableStateOf(AccountingStatusFilter.ALL) }
    var customerFilter by remember { mutableStateOf(initialCustomerFilter) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var entryToSettle by remember { mutableStateOf<AccountingEntry?>(null) }
    var customerToSettle by remember { mutableStateOf<CustomerDirectoryItem?>(null) }
    var customerToEditPhone by remember { mutableStateOf<CustomerDirectoryItem?>(null) }
    var entryToDelete by remember { mutableStateOf<AccountingEntry?>(null) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(launchTriggerKey, initialSubSection, initialCustomerFilter) {
        activeSubSection = initialSubSection
        if (initialSubSection == AccountingSubSection.CUSTOMER_LIST) {
            customerFilter = initialCustomerFilter
        }
    }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            try {
                searchFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    val allCustomers = remember(uiState.accountingEntries, uiState.customerPhones) {
        CustomerDirectoryBuilder.buildCustomers(
            entries = uiState.accountingEntries,
            customerPhones = uiState.customerPhones
        )
    }

    val filteredCustomers = remember(allCustomers, customerFilter, searchQuery) {
        allCustomers.filter { customer ->
            val matchesFilter = when (customerFilter) {
                CustomerFilter.ALL -> true
                CustomerFilter.DUE -> customer.hasDue
                CustomerFilter.PAID -> customer.isCashPaid
            }
            val matchesSearch = searchQuery.isBlank() ||
                customer.ownerName.contains(searchQuery, ignoreCase = true) ||
                (customer.phone ?: "").contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    val filteredEntries = remember(
        uiState.accountingEntries,
        statusFilter,
        searchQuery,
        uiState.todayDate
    ) {
        uiState.accountingEntries.filter { entry ->
            val matchesFilter = when (statusFilter) {
                AccountingStatusFilter.ALL -> true
                AccountingStatusFilter.TODAY -> BengaliFormatters.isSameDate(entry.effectiveDate, uiState.todayDate)
                AccountingStatusFilter.PAID -> entry.dueAmount <= 0.0
                AccountingStatusFilter.DUE -> entry.dueAmount > 0.0
            }
            val matchesSearch = searchQuery.isBlank() ||
                entry.ownerName.contains(searchQuery, ignoreCase = true) ||
                (entry.ownerPhone ?: "").contains(searchQuery, ignoreCase = true) ||
                entry.driverName.contains(searchQuery, ignoreCase = true) ||
                (entry.note ?: "").contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    val dueCustomerCount = remember(allCustomers) { allCustomers.count { it.hasDue } }
    val paidCustomerCount = remember(allCustomers) { allCustomers.count { it.isCashPaid } }
    val totalCustomerDue = remember(allCustomers) { allCustomers.sumOf { it.totalDue } }

    val filteredKatha = remember(filteredEntries) { filteredEntries.sumOf { it.kathaEquivalent } }
    val filteredTotal = remember(filteredEntries) { filteredEntries.sumOf { it.totalAmount } }
    val filteredCash = remember(filteredEntries) { filteredEntries.sumOf { it.paidAmount } }
    val filteredDue = remember(filteredEntries) { filteredEntries.sumOf { it.dueAmount } }
    val actualTodayCash = remember(uiState.accountingEntries, uiState.todayDate) {
        uiState.accountingEntries
            .filter { BengaliFormatters.isSameDate(it.effectiveDate, uiState.todayDate) }
            .sumOf { it.paidAmount }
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
            // Top bar: Customer List | Land Entries | Search button
            item {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, portalColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubSectionTabPill(
                            label = AccountingSubSection.CUSTOMER_LIST.label,
                            selected = activeSubSection == AccountingSubSection.CUSTOMER_LIST,
                            activeBg = portalColors.primaryActionBg,
                            activeText = portalColors.primaryActionText,
                            onClick = { activeSubSection = AccountingSubSection.CUSTOMER_LIST },
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("subtab_customer_list")
                        )

                        SubSectionTabPill(
                            label = AccountingSubSection.ACCOUNTING.label,
                            selected = activeSubSection == AccountingSubSection.ACCOUNTING,
                            activeBg = portalColors.primaryActionBg,
                            activeText = portalColors.primaryActionText,
                            onClick = { activeSubSection = AccountingSubSection.ACCOUNTING },
                            modifier = Modifier
                                .weight(1.0f)
                                .testTag("subtab_accounting")
                        )

                        Surface(
                            onClick = {
                                if (isSearchExpanded && searchQuery.isBlank()) {
                                    isSearchExpanded = false
                                } else {
                                    isSearchExpanded = true
                                }
                            },
                            color = if (isSearchExpanded || searchQuery.isNotBlank()) {
                                AgriGreenLight
                            } else {
                                Color(0xFFF4F6F4)
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSearchExpanded || searchQuery.isNotBlank()) AgriGreen else portalColors.cardBorder
                            ),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("accounting_search_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "খুঁজুন",
                                    tint = if (isSearchExpanded || searchQuery.isNotBlank()) AgriGreen else TextPrimaryDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Search Bar
            item {
                AnimatedVisibility(visible = isSearchExpanded || searchQuery.isNotBlank()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("গ্রাহকের নাম, ফোন বা নোট দিয়ে খুঁজুন...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (searchQuery.isNotEmpty()) {
                                        searchQuery = ""
                                    } else {
                                        isSearchExpanded = false
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন")
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .testTag("accounting_search_input")
                    )
                }
            }

            // Summary Card tailored to the active sub-section
            item {
                if (activeSubSection == AccountingSubSection.CUSTOMER_LIST) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, portalColors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_summary_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "টোটাল কাস্টমার",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = TextPrimaryDark,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50.dp))
                                            .clickable {
                                                customerFilter = if (customerFilter == CustomerFilter.DUE) {
                                                    CustomerFilter.ALL
                                                } else {
                                                    CustomerFilter.DUE
                                                }
                                            }
                                            .testTag("customer_summary_due_pill")
                                    ) {
                                        StatusPillBadge(
                                            text = "বাকি $dueCustomerCount",
                                            bgColor = DuePinkSurface,
                                            textColor = DueRedText,
                                            dotColor = DueRedText
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50.dp))
                                            .clickable {
                                                customerFilter = if (customerFilter == CustomerFilter.PAID) {
                                                    CustomerFilter.ALL
                                                } else {
                                                    CustomerFilter.PAID
                                                }
                                            }
                                            .testTag("customer_summary_paid_pill")
                                    ) {
                                        StatusPillBadge(
                                            text = "নগদ $paidCustomerCount",
                                            bgColor = AgriGreenLight,
                                            textColor = CashGreen,
                                            dotColor = CashGreen
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                SummaryMiniCol(
                                    label = "টোটাল কাস্টমার",
                                    value = "${allCustomers.size} জন",
                                    valueColor = TextPrimaryDark,
                                    onClick = { customerFilter = CustomerFilter.ALL }
                                )
                                SummaryMiniCol(
                                    label = "বাকি কাস্টমার",
                                    value = "$dueCustomerCount জন",
                                    valueColor = DueRedText,
                                    onClick = { customerFilter = CustomerFilter.DUE }
                                )
                                SummaryMiniCol(
                                    label = "নগদ পরিশোধ",
                                    value = "$paidCustomerCount জন",
                                    valueColor = CashGreen,
                                    onClick = { customerFilter = CustomerFilter.PAID }
                                )
                                SummaryMiniCol(
                                    label = "মোট বাকি",
                                    value = BengaliFormatters.formatTaka(totalCustomerDue),
                                    valueColor = DueRedText,
                                    onClick = { customerFilter = CustomerFilter.DUE }
                                )
                            }
                        }
                    }
                } else {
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (statusFilter == AccountingStatusFilter.TODAY) {
                                        "আজকের হিসাব (${uiState.todayDate})"
                                    } else {
                                        "সর্বমোট সারসংক্ষেপ"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = TextSecondaryDark,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Surface(color = AgriGreenLight, shape = RoundedCornerShape(50.dp)) {
                                    Text(
                                        text = "আজকের নগদ: ${BengaliFormatters.formatTaka(actualTodayCash)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = AgriGreen,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                SummaryMiniCol("মোট চাষ", BengaliFormatters.formatBighaKatha(filteredKatha), AgriGreen)
                                SummaryMiniCol("মোট টাকা", BengaliFormatters.formatTaka(filteredTotal), TextPrimaryDark)
                                SummaryMiniCol("নগদ", BengaliFormatters.formatTaka(filteredCash), CashGreen)
                                SummaryMiniCol("বাকি", BengaliFormatters.formatTaka(filteredDue), DueRedText)
                            }
                        }
                    }
                }
            }

            // Filter Chips + Quick Add
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (activeSubSection == AccountingSubSection.CUSTOMER_LIST) {
                            CustomerFilter.entries.forEach { f ->
                                val selectedColor = when (f) {
                                    CustomerFilter.DUE -> DuePinkSurface
                                    CustomerFilter.PAID -> AgriGreenLight
                                    CustomerFilter.ALL -> portalColors.primaryActionBg.copy(alpha = 0.12f)
                                }
                                FilterChip(
                                    selected = customerFilter == f,
                                    onClick = { customerFilter = f },
                                    label = { Text(f.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = selectedColor
                                    ),
                                    modifier = Modifier.testTag("customer_filter_${f.name.lowercase()}")
                                )
                            }
                        } else {
                            AccountingStatusFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = statusFilter == f,
                                    onClick = { statusFilter = f },
                                    label = { Text(f.label) },
                                    modifier = Modifier.testTag("accounting_filter_${f.name.lowercase()}")
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(
                        onClick = onOpenNewAccounting,
                        modifier = Modifier.testTag("accounting_quick_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("নতুন হিসাব", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Content List (Customer List vs Individual Entries)
            if (activeSubSection == AccountingSubSection.CUSTOMER_LIST) {
                if (filteredCustomers.isEmpty()) {
                    item {
                        EmptyListCard(
                            icon = Icons.Filled.Group,
                            message = "কোনো কাস্টমার পাওয়া যায়নি",
                            actionText = "নতুন হিসাব যোগ করুন",
                            onAction = onOpenNewAccounting
                        )
                    }
                } else {
                    items(filteredCustomers, key = { it.customerKey }) { customer ->
                        CustomerDirectoryCard(
                            customer = customer,
                            onCallClick = { phone -> openDialer(context, phone) },
                            onEditPhoneClick = { customerToEditPhone = customer },
                            onSettleClick = { customerToSettle = customer },
                            onViewEntriesClick = {
                                searchQuery = customer.ownerName
                                statusFilter = AccountingStatusFilter.ALL
                                activeSubSection = AccountingSubSection.ACCOUNTING
                            }
                        )
                    }
                }
            } else {
                if (filteredEntries.isEmpty()) {
                    item {
                        EmptyListCard(
                            icon = Icons.Filled.Calculate,
                            message = "কোনো হিসাব পাওয়া যায়নি",
                            actionText = "নতুন হিসাব যোগ করুন",
                            onAction = onOpenNewAccounting
                        )
                    }
                } else {
                    items(filteredEntries, key = { it.id }) { entry ->
                        val resolvedPhone = remember(entry.ownerPhone, entry.ownerName, uiState.customerPhones) {
                            TractorRepository.sanitizeDialablePhone(entry.ownerPhone).ifBlank {
                                uiState.customerPhones[OfflineCacheStore.normalizeCustomerKey(entry.ownerName)].orEmpty()
                            }.takeIf { it.isNotBlank() }
                        }
                        AccountingItemCard(
                            entry = entry,
                            customerPhone = resolvedPhone,
                            onCallClick = { phone -> openDialer(context, phone) },
                            onSettleClick = { entryToSettle = entry },
                            onEditClick = { onEditEntry(entry) },
                            onDeleteClick = { entryToDelete = entry }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    entryToSettle?.let { target ->
        SettleDueDialog(
            titleName = target.ownerName,
            currentDue = target.dueAmount,
            onDismiss = { entryToSettle = null },
            onConfirm = { amount ->
                onSettleDue(target, amount)
                entryToSettle = null
            }
        )
    }

    customerToSettle?.let { target ->
        SettleDueDialog(
            titleName = target.ownerName,
            currentDue = target.totalDue,
            onDismiss = { customerToSettle = null },
            onConfirm = { amount ->
                onSettleCustomerDue(target.ownerName, amount)
                customerToSettle = null
            }
        )
    }

    customerToEditPhone?.let { target ->
        EditCustomerPhoneDialog(
            customerName = target.ownerName,
            initialPhone = target.phone.orEmpty(),
            onDismiss = { customerToEditPhone = null },
            onSave = { rawPhone ->
                onSaveCustomerPhone(target.ownerName, rawPhone)
                customerToEditPhone = null
            },
            onSaveAndDial = { rawPhone ->
                val clean = TractorRepository.sanitizeDialablePhone(rawPhone)
                onSaveCustomerPhone(target.ownerName, clean)
                customerToEditPhone = null
                if (clean.isNotBlank()) {
                    openDialer(context, clean)
                }
            }
        )
    }

    entryToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            title = { Text("হিসাব মুছবেন?", fontWeight = FontWeight.Bold) },
            text = {
                Text("${target.ownerName} (${BengaliFormatters.formatBighaKatha(target.kathaEquivalent)} • ${BengaliFormatters.formatTaka(target.totalAmount)}) হিসাবটি মুছে ফেলতে চান?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(target)
                        entryToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DriverRedAccent)
                ) {
                    Text("মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { entryToDelete = null }) { Text("বাতিল") }
            }
        )
    }
}

private fun openDialer(context: Context, rawPhone: String) {
    val telUri = CustomerDirectoryBuilder.buildDialTelUriString(rawPhone) ?: return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse(telUri)).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "ডায়াল প্যাড খোলা যায়নি", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SubSectionTabPill(
    label: String,
    selected: Boolean,
    activeBg: Color,
    activeText: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) activeBg else Color(0xFFF4F6F4))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (selected) activeText else TextPrimaryDark,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SummaryMiniCol(
    label: String,
    value: String,
    valueColor: Color,
    onClick: (() -> Unit)? = null
) {
    val colModifier = if (onClick != null) {
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    } else {
        Modifier
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = colModifier
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun CustomerDirectoryCard(
    customer: CustomerDirectoryItem,
    onCallClick: (String) -> Unit,
    onEditPhoneClick: () -> Unit,
    onSettleClick: () -> Unit,
    onViewEntriesClick: () -> Unit
) {
    val hasDue = customer.hasDue
    val cardBg = if (hasDue) Color(0xFFFFF5F5) else Color(0xFFF2FBF4)
    val cardBorderColor = if (hasDue) DueRedText.copy(alpha = 0.55f) else CashGreen.copy(alpha = 0.55f)
    val accentColor = if (hasDue) DueRedText else CashGreen
    val phone = customer.phone?.takeIf { it.isNotBlank() }

    Card(
        onClick = onViewEntriesClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.5.dp, cardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_card_${customer.customerKey}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = customer.ownerName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TextPrimaryDark,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${BengaliFormatters.formatBighaKatha(customer.totalKatha)} • ${customer.entryCount}টি হিসাব",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPillBadge(
                        text = if (hasDue) "বাকি" else "নগদ পরিশোধ",
                        bgColor = if (hasDue) DuePinkSurface else AgriGreenLight,
                        textColor = accentColor,
                        dotColor = accentColor
                    )

                    IconButton(
                        onClick = {
                            if (phone != null) {
                                onCallClick(phone)
                            } else {
                                onEditPhoneClick()
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("customer_call_button_${customer.customerKey}")
                    ) {
                        Surface(
                            color = if (phone != null) CashGreen else AgriGreenLight,
                            contentColor = if (phone != null) Color.White else CashGreen,
                            shape = CircleShape,
                            border = if (phone == null) BorderStroke(1.dp, CashGreen.copy(alpha = 0.55f)) else null,
                            shadowElevation = if (phone != null) 2.dp else 0.dp,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = if (phone != null) {
                                        "${customer.ownerName}-কে কল করুন"
                                    } else {
                                        "${customer.ownerName}-এর ফোন নম্বর যোগ করুন"
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Dedicated Phone Number & Direct Dial Row inside each Customer card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (phone != null) {
                    Surface(
                        onClick = { onCallClick(phone) },
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CashGreen.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customer_phone_pill_${customer.customerKey}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = CashGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = phone,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = TextPrimaryDark,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "ডায়াল করুন",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = CashGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onEditPhoneClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("customer_edit_phone_${customer.customerKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "ফোন নম্বর পরিবর্তন করুন",
                            tint = AgriGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Surface(
                        onClick = onEditPhoneClick,
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TextSecondaryDark.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_add_phone_${customer.customerKey}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = TextSecondaryDark,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ফোন নম্বর যোগ করুন",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextSecondaryDark,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "নম্বর যোগ করুন",
                                tint = CashGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "মোট: ${BengaliFormatters.formatTaka(customer.totalAmount)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "নগদ: ${BengaliFormatters.formatTaka(customer.totalPaid)}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = CashGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = "বাকি: ${BengaliFormatters.formatTaka(customer.totalDue)}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (hasDue) DueRedText else CashGreen,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            if (hasDue) {
                OutlinedButton(
                    onClick = onSettleClick,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DueRedText.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_settle_due_${customer.customerKey}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Payments,
                        contentDescription = null,
                        tint = DueRedText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "বাকি টাকা জমা দিন",
                        color = DueRedText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountingItemCard(
    entry: AccountingEntry,
    customerPhone: String?,
    onCallClick: (String) -> Unit,
    onSettleClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val timeLabel = BengaliFormatters.extractTimeLabel(entry.entryTime, entry.createdAt)
    val hasDue = entry.dueAmount > 0.0
    val cardBg = if (hasDue) Color(0xFFFFF8F8) else Color(0xFFF6FCF7)
    val cardBorder = if (hasDue) DueRedText.copy(alpha = 0.45f) else CashGreen.copy(alpha = 0.45f)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.ownerName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(BengaliFormatters.formatBighaKatha(entry.kathaEquivalent))
                            append(" • ${entry.effectiveDate}")
                            if (timeLabel.isNotBlank()) append(" • $timeLabel")
                            if (!customerPhone.isNullOrBlank()) append(" • $customerPhone")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentStatusBadge(status = entry.paymentStatus)
                    if (!customerPhone.isNullOrBlank()) {
                        IconButton(
                            onClick = { onCallClick(customerPhone) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("entry_call_button_${entry.id}")
                        ) {
                            Surface(
                                color = CashGreen,
                                contentColor = Color.White,
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "${entry.ownerName}-কে কল করুন",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "মোট: ${BengaliFormatters.formatTaka(entry.totalAmount)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "নগদ: ${BengaliFormatters.formatTaka(entry.paidAmount)}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = CashGreen, fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "বাকি: ${BengaliFormatters.formatTaka(entry.dueAmount)}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (hasDue) DueRedText else CashGreen,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            if (!entry.note.isNullOrBlank()) {
                Text(
                    text = "নোট: ${entry.note}",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondaryDark)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasDue) {
                    OutlinedButton(
                        onClick = onSettleClick,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DueRedText.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.Payments,
                            contentDescription = null,
                            tint = DueRedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("বাকি টাকা জমা দিন", color = DueRedText, fontWeight = FontWeight.SemiBold)
                    }
                }
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "হিসাব সম্পাদনা",
                        tint = AgriGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "হিসাব মুছুন",
                        tint = DueRedText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyListCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
    actionText: String,
    onAction: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, LocalPortalColors.current.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextSecondaryDark.copy(alpha = 0.5f),
                modifier = Modifier.size(46.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = message, style = MaterialTheme.typography.titleMedium, color = TextSecondaryDark)
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onAction, shape = RoundedCornerShape(50.dp)) {
                Text(actionText)
            }
        }
    }
}

@Composable
private fun SettleDueDialog(
    titleName: String,
    currentDue: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var payAmount by remember(currentDue) { mutableStateOf(currentDue.roundToLong().toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("বাকি পরিশোধ ($titleName)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("বর্তমান বাকি: ${BengaliFormatters.formatTaka(currentDue)}")
                OutlinedTextField(
                    value = payAmount,
                    onValueChange = { payAmount = it },
                    label = { Text("জমা টাকা (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = payAmount.toDoubleOrNull() ?: 0.0
                    if (value > 0) onConfirm(value)
                }
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
private fun EditCustomerPhoneDialog(
    customerName: String,
    initialPhone: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onSaveAndDial: (String) -> Unit
) {
    var phoneInput by remember(customerName, initialPhone) { mutableStateOf(initialPhone) }
    val cleanPreview = remember(phoneInput) { TractorRepository.sanitizeDialablePhone(phoneInput) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ফোন নম্বর ($customerName)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("ফোন নম্বর") },
                    placeholder = { Text("01XXXXXXXXX") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = null,
                            tint = CashGreen
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_customer_phone_input")
                )
                if (cleanPreview.isNotBlank()) {
                    Button(
                        onClick = { onSaveAndDial(cleanPreview) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CashGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_and_dial_customer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সংরক্ষণ করে ডায়াল প্যাডে যান", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(phoneInput) },
                modifier = Modifier.testTag("save_customer_phone_button")
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
