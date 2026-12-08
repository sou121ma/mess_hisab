package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.MarketExpense
import com.example.data.local.entity.MealEntryWithParticipants
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.MealSession
import com.example.data.local.entity.TeamMember
import com.example.data.repository.OperationResult
import com.example.domain.FinancialCalculator
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.DateFieldButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MesserDatePickerDialog
import com.example.ui.components.PeriodFormDialog
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AppBackground
import com.example.ui.theme.GetGreen
import com.example.ui.theme.IceBlueSurface
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PayRed
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBlueSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberBg
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import kotlinx.coroutines.launch
import java.math.BigDecimal

@Composable
fun ExpensePeriodsScreen(
    uiState: DashboardUiState,
    viewModel: MainViewModel,
    onSelectPeriod: (Long) -> Unit,
    onOpenPeriodBill: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var showCreatePeriodDialog by remember { mutableStateOf(false) }
    var suggestedDates by remember { mutableStateOf(DateUtils.firstDayOfCurrentMonthUtc() to DateUtils.lastDayOfCurrentMonthUtc()) }
    var editingPeriod by remember { mutableStateOf<MealPeriod?>(null) }
    var periodError by remember { mutableStateOf<String?>(null) }
    var periodPendingDelete by remember { mutableStateOf<MealPeriod?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        // Navy Top Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavyPrimary)
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("খরচ / বাজার", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                    Text("Market Expenses & Daily Meals", style = MaterialTheme.typography.bodySmall, color = SoftBlueSurface)
                }
                Button(
                    onClick = {
                        scope.launch {
                            suggestedDates = viewModel.suggestNextPeriodDates()
                            periodError = null
                            showCreatePeriodDialog = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("expenses_new_period_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Period")
                }
            }
        }

        if (uiState.periods.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Default.DateRange,
                    title = "আগে একটি Meal & Expenses period তৈরি করুন",
                    subtitle = "বাজার খরচ ও প্রতিদিনের দুপুর/রাতের মিল যোগ করতে প্রথমে একটি সময়কাল (Period) তৈরি করুন।",
                    actionLabel = "+ Create Period",
                    actionTestTag = "expenses_empty_create_period_btn",
                    onAction = {
                        scope.launch {
                            suggestedDates = viewModel.suggestNextPeriodDates()
                            periodError = null
                            showCreatePeriodDialog = true
                        }
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.periods, key = { it.id }) { period ->
                    val summary = uiState.periodSummaries[period.id]
                    PeriodCardItem(
                        period = period,
                        totalMeals = summary?.totalMeals ?: 0,
                        totalExpense = summary?.totalExpense ?: BigDecimal.ZERO,
                        mealRate = summary?.mealRateDisplay ?: BigDecimal.ZERO,
                        isSelected = period.id == uiState.activePeriod?.id,
                        onOpenExpenses = { onSelectPeriod(period.id) },
                        onOpenBill = { onOpenPeriodBill(period.id) },
                        onEdit = {
                            periodError = null
                            editingPeriod = period
                        },
                        onDelete = { periodPendingDelete = period }
                    )
                }
            }
        }
    }

    if (showCreatePeriodDialog) {
        PeriodFormDialog(
            initialStartUtc = suggestedDates.first,
            initialEndUtc = suggestedDates.second,
            externalError = periodError,
            onDismiss = { showCreatePeriodDialog = false },
            onSave = { name, start, end ->
                viewModel.createPeriod(name, start, end) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            showCreatePeriodDialog = false
                            onSelectPeriod(res.data)
                        }
                        is OperationResult.Error -> periodError = res.message
                    }
                }
            }
        )
    }

    editingPeriod?.let { period ->
        PeriodFormDialog(
            existingPeriod = period,
            initialStartUtc = period.startDate,
            initialEndUtc = period.endDate,
            externalError = periodError,
            onDismiss = { editingPeriod = null },
            onSave = { name, start, end ->
                viewModel.updatePeriod(period.copy(periodName = name, startDate = start, endDate = end)) { res ->
                    when (res) {
                        is OperationResult.Success -> editingPeriod = null
                        is OperationResult.Error -> periodError = res.message
                    }
                }
            }
        )
    }

    periodPendingDelete?.let { period ->
        ConfirmDestructiveDialog(
            title = "Period মুছে ফেলবেন?",
            message = "\"${period.periodName}\" এর সমস্ত বাজার ও মিল মুছে যাবে। আপনি কি নিশ্চিত?",
            onDismiss = { periodPendingDelete = null },
            onConfirm = { viewModel.deletePeriod(period) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodExpenseDetailScreen(
    periodId: Long,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenBillSummary: (Long) -> Unit
) {
    BackHandler(onBack = onBack)

    val period by remember(periodId) { viewModel.repository.observePeriod(periodId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val expenses by remember(periodId) { viewModel.repository.observeExpensesForPeriod(periodId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val meals by remember(periodId) { viewModel.repository.observeMealsForPeriod(periodId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allMembers by viewModel.allMembers.collectAsStateWithLifecycle()
    val activeMembers = remember(allMembers) { allMembers.filter { it.isActive } }
    val membersMap = remember(allMembers) { allMembers.associateBy { it.id } }

    val summary = remember(period, allMembers, expenses, meals) {
        FinancialCalculator.calculatePeriodSummary(period, allMembers, expenses, meals)
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = বাজার, 1 = মিল
    var searchQuery by remember { mutableStateOf("") }
    var filterDateUtc by remember { mutableStateOf<Long?>(null) }
    var showDateFilterPicker by remember { mutableStateOf(false) }

    var showDepositSummaryDialog by remember { mutableStateOf(false) }
    var showAddMarketDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<MarketExpense?>(null) }
    var expensePendingDelete by remember { mutableStateOf<MarketExpense?>(null) }

    var showMealDialog by remember { mutableStateOf(false) }
    var initialMealDateUtc by remember { mutableStateOf(DateUtils.todayUtcMidnight()) }
    var mealDatePendingDelete by remember { mutableStateOf<Long?>(null) }

    val filteredExpenses = remember(expenses, searchQuery, filterDateUtc, membersMap) {
        val q = searchQuery.trim().lowercase()
        expenses.filter { exp ->
            val dateMatches = filterDateUtc == null || exp.date == filterDateUtc
            val queryMatches = q.isEmpty() ||
                exp.description.lowercase().contains(q) ||
                exp.notes.lowercase().contains(q) ||
                (membersMap[exp.paidByMemberId]?.name?.lowercase()?.contains(q) == true)
            dateMatches && queryMatches
        }
    }

    val groupedExpenses = remember(filteredExpenses) {
        filteredExpenses.groupBy { it.date }.entries.sortedByDescending { it.key }
    }

    val groupedMeals = remember(meals) {
        meals.groupBy { it.entry.date }.entries.sortedByDescending { it.key }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        // Navy Top Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavyPrimary)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("expense_detail_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = period?.periodName ?: "Period Details",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    period?.let {
                        Text(
                            text = DateUtils.formatPeriodRange(it.startDate, it.endDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftBlueSurface
                        )
                    }
                }
                TextButton(onClick = { onOpenBillSummary(periodId) }) {
                    Text("মিল হিসাব", color = SoftBlueSurface, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Light Blue Period Summary Header (Ref Image 1 style)
        Surface(
            color = SoftBlueSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PeriodHeaderStat("Total বাজার খরচ", MoneyUtils.formatCompactRupee(summary.totalExpense))
                    PeriodHeaderStat("Total Meals", summary.totalMeals.toString())
                    PeriodHeaderStat("Meal Rate", MoneyUtils.formatRupee(summary.mealRateDisplay))
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDepositSummaryDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("who_deposited_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PureWhite.copy(alpha = 0.85f),
                            contentColor = NavyPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "কে কত টাকা জমা দিয়েছে",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Quick Action Bar: বাজার যোগ করুন + মিল যোগ করুন
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PureWhite)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    editingExpense = null
                    showAddMarketDialog = true
                },
                enabled = activeMembers.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_market_button"),
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("বাজার যোগ করুন", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    val defaultDate = period?.let { p ->
                        val today = DateUtils.todayUtcMidnight()
                        if (DateUtils.isWithinRange(today, p.startDate, p.endDate)) today else p.startDate
                    } ?: DateUtils.todayUtcMidnight()
                    initialMealDateUtc = defaultDate
                    showMealDialog = true
                },
                enabled = activeMembers.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_meal_button"),
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("+ মিল যোগ করুন", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (activeMembers.isEmpty()) {
            Surface(color = WarmAmberBg, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "বাজার বা মিল যোগ করার আগে Home থেকে Team Member যোগ করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmAmber,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Tabs: বাজার খরচ vs দৈনিক মিল
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = PureWhite,
            contentColor = NavyPrimary
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("tab_market_expenses"),
                text = { Text("বাজার তালিকা (${expenses.size})", fontWeight = FontWeight.SemiBold) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("tab_daily_meals"),
                text = { Text("দৈনিক মিল (${summary.totalMeals})", fontWeight = FontWeight.SemiBold) }
            )
        }

        if (selectedTab == 0) {
            // Search & Date Filter Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("বাজার বা সদস্য খুঁজুন...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_market_input")
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (filterDateUtc != null) NavyPrimary else PureWhite,
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier
                        .height(54.dp)
                        .clickable {
                            if (filterDateUtc != null) filterDateUtc = null else showDateFilterPicker = true
                        }
                        .testTag("filter_date_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (filterDateUtc != null) Icons.Default.Close else Icons.Default.FilterList,
                            contentDescription = "Filter by date",
                            tint = if (filterDateUtc != null) PureWhite else NavyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        if (filterDateUtc != null) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                DateUtils.formatShortDate(filterDateUtc!!),
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite
                            )
                        }
                    }
                }
            }

            if (groupedExpenses.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.ShoppingBag,
                        title = if (expenses.isEmpty()) "এখনও কোনো বাজার যোগ করা হয়নি" else "খোঁজা অনুযায়ী কোনো বাজার পাওয়া যায়নি",
                        subtitle = "চাল, ডাল, মাছ, সবজি ইত্যাদি দৈনিক বাজার যোগ করুন। যে বাজার করবে তার জমার খাতায় অটোমেটিক যুক্ত হয়ে যাবে।",
                        actionLabel = if (activeMembers.isNotEmpty() && expenses.isEmpty()) "বাজার যোগ করুন" else null,
                        onAction = {
                            editingExpense = null
                            showAddMarketDialog = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(groupedExpenses, key = { "exp_day_${it.key}" }) { (dateUtc, dayExpenses) ->
                        val dayTotal = dayExpenses.fold(BigDecimal.ZERO) { acc, e -> acc + e.amount }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f))
                        ) {
                            Column {
                                // Date register banner (Ref Image 2 concept)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(IceBlueSurface)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CalendarToday, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = DateUtils.formatDateWithBengaliDay(dateUtc),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NavyPrimary
                                        )
                                    }
                                    Surface(color = NavyPrimary, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = MoneyUtils.formatCompactRupee(dayTotal),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = PureWhite,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                dayExpenses.forEachIndexed { idx, expense ->
                                    if (idx > 0) HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.4f))
                                    val payerName = membersMap[expense.paidByMemberId]?.name ?: "Unknown"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = expense.description,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Surface(color = SoftBlueSurface, shape = RoundedCornerShape(6.dp)) {
                                                    Text(
                                                        text = "Paid by: $payerName",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = NavyPrimary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                if (expense.notes.isNotBlank()) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = expense.notes,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = MoneyUtils.formatCompactRupee(expense.amount),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = NavyPrimary
                                        )
                                        IconButton(
                                            onClick = {
                                                editingExpense = expense
                                                showAddMarketDialog = true
                                            },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit expense", tint = AccentBlue, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { expensePendingDelete = expense },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete expense", tint = PayRed, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Daily Meals History Tab
            if (groupedMeals.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Default.Restaurant,
                        title = "এখনও কোনো দৈনিক মিল যোগ করা হয়নি",
                        subtitle = "প্রতিদিন দুপুর ও রাতের মিলে কে কে খেয়েছে তা চেকবক্সে টিক দিয়ে সেভ করুন।",
                        actionLabel = if (activeMembers.isNotEmpty()) "+ মিল যোগ করুন" else null,
                        onAction = {
                            initialMealDateUtc = period?.startDate ?: DateUtils.todayUtcMidnight()
                            showMealDialog = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(groupedMeals, key = { "meal_day_${it.key}" }) { (dateUtc, entries) ->
                        val lunchEntry = entries.firstOrNull { it.entry.mealSession == MealSession.LUNCH }
                        val dinnerEntry = entries.firstOrNull { it.entry.mealSession == MealSession.DINNER }
                        val lunchNames = lunchEntry?.participants?.mapNotNull { membersMap[it.memberId]?.name }.orEmpty()
                        val dinnerNames = dinnerEntry?.participants?.mapNotNull { membersMap[it.memberId]?.name }.orEmpty()
                        val dayMealsCount = lunchNames.size + dinnerNames.size

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f))
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(IceBlueSurface)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = DateUtils.formatDateWithBengaliDay(dateUtc),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NavyPrimary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = NavyPrimary, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                text = "$dayMealsCount Meals",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = PureWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                initialMealDateUtc = dateUtc
                                                showMealDialog = true
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit meals", tint = AccentBlue, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { mealDatePendingDelete = dateUtc },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete meals", tint = PayRed, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MealSessionDisplayRow(
                                        label = "দুপুর (Lunch)",
                                        icon = Icons.Default.WbSunny,
                                        iconTint = WarmAmber,
                                        names = lunchNames
                                    )
                                    HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.4f))
                                    MealSessionDisplayRow(
                                        label = "রাত (Dinner)",
                                        icon = Icons.Default.NightsStay,
                                        iconTint = NavyPrimary,
                                        names = dinnerNames
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showDateFilterPicker) {
        MesserDatePickerDialog(
            initialDateUtc = filterDateUtc ?: period?.startDate ?: DateUtils.todayUtcMidnight(),
            onDismiss = { showDateFilterPicker = false },
            onDateSelected = { filterDateUtc = it }
        )
    }

    if (showDepositSummaryDialog) {
        MemberDepositSummaryDialog(
            rows = summary.rows,
            totalDeposits = summary.totalDeposits,
            onDismiss = { showDepositSummaryDialog = false }
        )
    }

    if (showAddMarketDialog) {
        MarketExpenseFormDialog(
            existingExpense = editingExpense,
            members = activeMembers.ifEmpty { allMembers },
            defaultDateUtc = editingExpense?.date ?: period?.let { p ->
                val today = DateUtils.todayUtcMidnight()
                if (DateUtils.isWithinRange(today, p.startDate, p.endDate)) today else p.startDate
            } ?: DateUtils.todayUtcMidnight(),
            onDismiss = { showAddMarketDialog = false },
            onSave = { desc, amount, paidById, dateUtc, notes, addAnother, onSavedCallback ->
                viewModel.saveMarketExpense(
                    expenseId = editingExpense?.id ?: 0L,
                    periodId = periodId,
                    description = desc,
                    amount = amount,
                    paidByMemberId = paidById,
                    dateUtc = dateUtc,
                    notes = notes
                ) { res ->
                    if (res is OperationResult.Success) {
                        onSavedCallback(null)
                        if (!addAnother) {
                            showAddMarketDialog = false
                            editingExpense = null
                        }
                    } else if (res is OperationResult.Error) {
                        onSavedCallback(res.message)
                    }
                }
            }
        )
    }

    if (showMealDialog) {
        DailyMealFormDialog(
            initialDateUtc = initialMealDateUtc,
            activeMembers = activeMembers,
            existingMeals = meals,
            onDismiss = { showMealDialog = false },
            onSave = { dateUtc, lunchIds, dinnerIds, onError ->
                viewModel.saveDailyMeals(periodId, dateUtc, lunchIds, dinnerIds) { res ->
                    when (res) {
                        is OperationResult.Success -> showMealDialog = false
                        is OperationResult.Error -> onError(res.message)
                    }
                }
            }
        )
    }

    expensePendingDelete?.let { exp ->
        ConfirmDestructiveDialog(
            title = "বাজারের এন্ট্রি মুছবেন?",
            message = "\"${exp.description}\" (${MoneyUtils.formatCompactRupee(exp.amount)}) মুছে ফেললে মোট খরচ ও সদস্যের জমা অটোমেটিক আপডেট হবে।",
            onDismiss = { expensePendingDelete = null },
            onConfirm = { viewModel.deleteMarketExpense(exp) }
        )
    }

    mealDatePendingDelete?.let { dateUtc ->
        ConfirmDestructiveDialog(
            title = "দৈনিক মিল মুছবেন?",
            message = "${DateUtils.formatSlashDate(dateUtc)} তারিখের দুপুর ও রাতের সমস্ত মিল রেকর্ড মুছে ফেলতে চান?",
            onDismiss = { mealDatePendingDelete = null },
            onConfirm = { viewModel.deleteMealsForDate(periodId, dateUtc) }
        )
    }
}

@Composable
private fun PeriodHeaderStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = NavyPrimary.copy(alpha = 0.8f))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealSessionDisplayRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    names: List<String>
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$label — ${names.size} টি",
                style = MaterialTheme.typography.labelLarge,
                color = NavyPrimary
            )
        }
        Spacer(Modifier.height(6.dp))
        if (names.isEmpty()) {
            Text("কেউ খায়নি (0)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                names.forEach { memberName ->
                    Surface(
                        color = IceBlueSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.8.dp, SoftBlueSurface)
                    ) {
                        Text(
                            text = memberName,
                            style = MaterialTheme.typography.labelMedium,
                            color = NavyPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberDepositSummaryDialog(
    rows: List<com.example.domain.MemberFinancialRow>,
    totalDeposits: BigDecimal,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("কে কত টাকা জমা দিয়েছে", color = NavyPrimary)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (rows.isEmpty()) {
                    Text("কোনো সদস্য নেই।", color = TextSecondary)
                } else {
                    rows.forEach { row ->
                        Surface(
                            color = IceBlueSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(row.member.name, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                    Text(
                                        text = MoneyUtils.formatCompactRupee(row.totalDeposit),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = GetGreen
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Initial Balance: ${MoneyUtils.formatCompactRupee(row.initialBalance)}  •  বাজার দিয়েছে: ${MoneyUtils.formatCompactRupee(row.marketPayments)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("মোট জমা (Total Deposit)", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                        Text(
                            MoneyUtils.formatCompactRupee(totalDeposits),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = NavyPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarketExpenseFormDialog(
    existingExpense: MarketExpense?,
    members: List<TeamMember>,
    defaultDateUtc: Long,
    onDismiss: () -> Unit,
    onSave: (
        description: String,
        amount: BigDecimal,
        paidById: Long,
        dateUtc: Long,
        notes: String,
        addAnother: Boolean,
        onDone: (String?) -> Unit
    ) -> Unit
) {
    var description by remember(existingExpense) { mutableStateOf(existingExpense?.description.orEmpty()) }
    var amountText by remember(existingExpense) {
        mutableStateOf(existingExpense?.amount?.stripTrailingZeros()?.toPlainString().orEmpty())
    }
    var dateUtc by remember(existingExpense) { mutableStateOf(existingExpense?.date ?: defaultDateUtc) }
    var selectedMember by remember(existingExpense, members) {
        mutableStateOf(
            members.firstOrNull { it.id == existingExpense?.paidByMemberId } ?: members.firstOrNull()
        )
    }
    var notes by remember(existingExpense) { mutableStateOf(existingExpense?.notes.orEmpty()) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun attemptSave(addAnother: Boolean) {
        val trimmedDesc = description.trim()
        val parsedAmount = MoneyUtils.parseDecimal(amountText)
        val payer = selectedMember
        when {
            trimmedDesc.isEmpty() -> errorText = "বাজারের নাম / বিবরণ লিখুন"
            parsedAmount == null || parsedAmount <= BigDecimal.ZERO -> errorText = "সঠিক টাকার পরিমাণ লিখুন"
            payer == null -> errorText = "কে টাকা দিয়েছে তা নির্বাচন করুন"
            else -> {
                onSave(trimmedDesc, parsedAmount, payer.id, dateUtc, notes, addAnother) { err ->
                    if (err != null) {
                        errorText = err
                    } else if (addAnother) {
                        description = ""
                        amountText = ""
                        notes = ""
                        errorText = null
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existingExpense == null) "বাজার যোগ করুন (Add Market)" else "বাজার সম্পাদনা (Edit)",
                        style = MaterialTheme.typography.titleMedium,
                        color = NavyPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorText = null },
                    label = { Text("বাজারের নাম / Description") },
                    placeholder = { Text("যেমন: চাল, ডাল, মাছ + সবজি") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("market_desc_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorText = null },
                    label = { Text("Amount (₹)") },
                    placeholder = { Text("500") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("market_amount_input")
                )

                DateFieldButton(
                    label = "Date (তারিখ)",
                    dateUtc = dateUtc,
                    onClick = { showDatePicker = true },
                    testTag = "market_date_btn"
                )

                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedMember?.name ?: "সদস্য নির্বাচন করুন",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Paid By (কে বাজার করেছে)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("market_paid_by_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        members.forEach { member ->
                            DropdownMenuItem(
                                text = { Text(member.name) },
                                onClick = {
                                    selectedMember = member
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Optional Notes (ঐচ্ছিক নোট)") },
                    placeholder = { Text("যেমন: 2kg চাল + ডিম") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("market_notes_input")
                )

                errorText?.let { Text(it, color = PayRed, style = MaterialTheme.typography.bodySmall) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (existingExpense == null) {
                        OutlinedButton(
                            onClick = { attemptSave(addAnother = true) },
                            modifier = Modifier.weight(1f).testTag("save_add_another_market_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save & Next")
                        }
                    }
                    Button(
                        onClick = { attemptSave(addAnother = false) },
                        modifier = Modifier.weight(1f).testTag("save_market_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        MesserDatePickerDialog(
            initialDateUtc = dateUtc,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateUtc = it }
        )
    }
}

@Composable
private fun DailyMealFormDialog(
    initialDateUtc: Long,
    activeMembers: List<TeamMember>,
    existingMeals: List<MealEntryWithParticipants>,
    onDismiss: () -> Unit,
    onSave: (dateUtc: Long, lunchIds: List<Long>, dinnerIds: List<Long>, onError: (String) -> Unit) -> Unit
) {
    var dateUtc by remember { mutableStateOf(DateUtils.normalizeToUtcMidnight(initialDateUtc)) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val lunchSelected = remember { mutableStateListOf<Long>() }
    val dinnerSelected = remember { mutableStateListOf<Long>() }
    var isEditingExistingDate by remember { mutableStateOf(false) }

    // Preload existing entries whenever date changes (prevents accidental duplicate entries!)
    LaunchedEffect(dateUtc, existingMeals) {
        val lunch = existingMeals.firstOrNull { it.entry.date == dateUtc && it.entry.mealSession == MealSession.LUNCH }
        val dinner = existingMeals.firstOrNull { it.entry.date == dateUtc && it.entry.mealSession == MealSession.DINNER }
        isEditingExistingDate = lunch != null || dinner != null
        lunchSelected.clear()
        dinnerSelected.clear()
        lunch?.participants?.forEach { lunchSelected.add(it.memberId) }
        dinner?.participants?.forEach { dinnerSelected.add(it.memberId) }
        errorText = null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEditingExistingDate) "দৈনিক মিল আপডেট (Edit Meals)" else "+ দৈনিক মিল যোগ করুন",
                        style = MaterialTheme.typography.titleMedium,
                        color = NavyPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                DateFieldButton(
                    label = "Date (তারিখ)",
                    dateUtc = dateUtc,
                    onClick = { showDatePicker = true },
                    testTag = "meal_date_btn"
                )

                if (isEditingExistingDate) {
                    Surface(color = SoftBlueSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "এই তারিখের মিল আগে থেকেই সংরক্ষিত আছে — পরিবর্তন করে Save করলে আপডেট হবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = NavyPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Lunch Section
                MealCheckboxSection(
                    title = "Lunch / দুপুর (${lunchSelected.size})",
                    icon = Icons.Default.WbSunny,
                    iconTint = WarmAmber,
                    members = activeMembers,
                    selectedIds = lunchSelected,
                    tagPrefix = "lunch",
                    onToggle = { id ->
                        if (id in lunchSelected) lunchSelected.remove(id) else lunchSelected.add(id)
                        errorText = null
                    },
                    onSelectAll = {
                        lunchSelected.clear()
                        lunchSelected.addAll(activeMembers.map { it.id })
                        errorText = null
                    },
                    onClearAll = { lunchSelected.clear() }
                )

                // Dinner Section
                MealCheckboxSection(
                    title = "Dinner / রাত (${dinnerSelected.size})",
                    icon = Icons.Default.NightsStay,
                    iconTint = NavyPrimary,
                    members = activeMembers,
                    selectedIds = dinnerSelected,
                    tagPrefix = "dinner",
                    onToggle = { id ->
                        if (id in dinnerSelected) dinnerSelected.remove(id) else dinnerSelected.add(id)
                        errorText = null
                    },
                    onSelectAll = {
                        dinnerSelected.clear()
                        dinnerSelected.addAll(activeMembers.map { it.id })
                        errorText = null
                    },
                    onClearAll = { dinnerSelected.clear() }
                )

                // Live summary strip
                Surface(color = IceBlueSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "মোট নির্বাচিত মিল: দুপুর ${lunchSelected.size} + রাত ${dinnerSelected.size} = ${lunchSelected.size + dinnerSelected.size} টি",
                        style = MaterialTheme.typography.labelLarge,
                        color = NavyPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                errorText?.let { Text(it, color = PayRed, style = MaterialTheme.typography.bodySmall) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(dateUtc, lunchSelected.toList(), dinnerSelected.toList()) { err ->
                                errorText = err
                            }
                        },
                        modifier = Modifier.testTag("save_meal_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Meals")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        MesserDatePickerDialog(
            initialDateUtc = dateUtc,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateUtc = it }
        )
    }
}

@Composable
private fun MealCheckboxSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    members: List<TeamMember>,
    selectedIds: List<Long>,
    tagPrefix: String,
    onToggle: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppBackground,
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(title, style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                }
                Row {
                    TextButton(onClick = onSelectAll, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                        Text("All", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onClearAll, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                        Text("Clear", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                }
            }
            members.forEach { member ->
                val checked = member.id in selectedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggle(member.id) }
                        .padding(vertical = 2.dp)
                        .testTag("${tagPrefix}_checkbox_${member.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggle(member.id) },
                        colors = CheckboxDefaults.colors(checkedColor = NavyPrimary)
                    )
                    Text(member.name, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                }
            }
        }
    }
}
