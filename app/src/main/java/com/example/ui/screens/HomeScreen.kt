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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.service.WebSyncRepository
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.TeamMember
import com.example.data.repository.MemberHistoryCheck
import com.example.data.repository.OperationResult
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.CreateTeamDialog
import com.example.ui.components.EditMemberDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PeriodFormDialog
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AppBackground
import com.example.ui.theme.GetGreen
import com.example.ui.theme.GetGreenBg
import com.example.ui.theme.IceBlueSurface
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavyPrimaryDark
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PayRed
import com.example.ui.theme.PayRedBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SettledSlate
import com.example.ui.theme.SettledSlateBg
import com.example.ui.theme.SoftBlueSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberBg
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.WebUploadStatus
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: DashboardUiState,
    viewModel: MainViewModel,
    onOpenPeriodExpenses: (Long) -> Unit,
    onOpenPeriodBill: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val googleUser by viewModel.googleUser.collectAsStateWithLifecycle()
    val webUploadStatus by viewModel.webUploadStatus.collectAsStateWithLifecycle()
    val isSigningInGoogle by viewModel.isSigningInGoogle.collectAsStateWithLifecycle()

    var showGoogleSignInDialog by remember { mutableStateOf(false) }
    var showCreateTeamDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<TeamMember?>(null) }
    var memberPendingDelete by remember { mutableStateOf<Pair<TeamMember, MemberHistoryCheck>?>(null) }

    var showCreatePeriodDialog by remember { mutableStateOf(false) }
    var suggestedDates by remember { mutableStateOf(DateUtils.firstDayOfCurrentMonthUtc() to DateUtils.lastDayOfCurrentMonthUtc()) }
    var editingPeriod by remember { mutableStateOf<MealPeriod?>(null) }
    var periodDialogError by remember { mutableStateOf<String?>(null) }
    var periodPendingDelete by remember { mutableStateOf<MealPeriod?>(null) }

    var memberSearchQuery by remember { mutableStateOf("") }

    val filteredMembers = remember(uiState.allMembers, memberSearchQuery) {
        val q = memberSearchQuery.trim().lowercase()
        if (q.isEmpty()) uiState.allMembers
        else uiState.allMembers.filter { it.name.lowercase().contains(q) }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = { viewModel.triggerRefresh() },
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // 1. Main App Header
            item {
                HomeAppHeader(userName = uiState.profile?.name.orEmpty())
            }

            // 2. Active Period Selector (if periods exist)
            if (uiState.periods.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(top = 14.dp, start = 16.dp, end = 16.dp)) {
                        Text(
                            text = "সক্রিয় হিসাব সময়কাল (Active Period)",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.periods.forEach { period ->
                                val selected = period.id == uiState.activePeriod?.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.selectPeriod(period.id) },
                                    label = { Text(period.periodName, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NavyPrimary,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 3. Dashboard 7 Summary Cards
            item {
                DashboardSummaryGrid(
                    activeMemberCount = uiState.activeMembers.size,
                    summary = uiState.summary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            // 3b. Update to Web Section (positioned immediately above Team Members)
            item {
                UpdateToWebCard(
                    uploadStatus = webUploadStatus,
                    connectedEmail = googleUser?.email,
                    onUpdateClick = {
                        if (googleUser != null) {
                            viewModel.uploadBackupToWeb()
                        } else {
                            showGoogleSignInDialog = true
                        }
                    },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                )
            }

            // 4. Team Members Section Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Team Members (সদস্য তালিকা)",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                        Text(
                            text = "মোট ${uiState.activeMembers.size} জন সক্রিয় সদস্য",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    if (uiState.allMembers.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showCreateTeamDialog = true },
                            modifier = Modifier.testTag("add_more_members_button"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("+ Add Member", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Team Members Empty State OR Search + List
            if (uiState.allMembers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Groups,
                        title = "এখনও কোনো Team তৈরি করা হয়নি",
                        subtitle = "মেসের সদস্যদের নাম ও Initial Balance যোগ করে হিসাব শুরু করুন।",
                        actionLabel = "Create Team",
                        actionTestTag = "create_team_button",
                        onAction = { showCreateTeamDialog = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            } else {
                if (uiState.allMembers.size >= 4) {
                    item {
                        OutlinedTextField(
                            value = memberSearchQuery,
                            onValueChange = { memberSearchQuery = it },
                            placeholder = { Text("সদস্য খুঁজুন (Search members)...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("search_members_input")
                        )
                    }
                }

                items(filteredMembers, key = { "member_${it.id}" }) { member ->
                    TeamMemberRowCard(
                        member = member,
                        onEdit = { editingMember = member },
                        onDeleteClick = {
                            scope.launch {
                                val history = viewModel.getMemberHistory(member.id)
                                memberPendingDelete = member to history
                            }
                        },
                        onReactivate = { viewModel.reactivateMember(member) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            // 5. Monthly Meal & Expenses Period Section
            item {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Monthly Meal & Expenses",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                        Text(
                            text = "মাসিক বা সময়কাল ভিত্তিক বাজার ও মিল হিসাব",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                suggestedDates = viewModel.suggestNextPeriodDates()
                                periodDialogError = null
                                showCreatePeriodDialog = true
                            }
                        },
                        modifier = Modifier.testTag("add_expenses_period_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Expenses", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (uiState.periods.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.DateRange,
                        title = "কোনো Meal & Expenses period তৈরি করা হয়নি",
                        subtitle = "মাসিক বাজার ও দৈনিক মিলের হিসাব রাখতে একটি নতুন Period যোগ করুন।",
                        actionLabel = "+ Add Expenses",
                        actionTestTag = "empty_add_period_button",
                        onAction = {
                            scope.launch {
                                suggestedDates = viewModel.suggestNextPeriodDates()
                                periodDialogError = null
                                showCreatePeriodDialog = true
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            } else {
                items(uiState.periods, key = { "period_${it.id}" }) { period ->
                    val periodSummary = uiState.periodSummaries[period.id]
                    PeriodCardItem(
                        period = period,
                        totalMeals = periodSummary?.totalMeals ?: 0,
                        totalExpense = periodSummary?.totalExpense ?: BigDecimal.ZERO,
                        mealRate = periodSummary?.mealRateDisplay ?: BigDecimal.ZERO,
                        isSelected = period.id == uiState.activePeriod?.id,
                        onOpenExpenses = {
                            viewModel.selectPeriod(period.id)
                            onOpenPeriodExpenses(period.id)
                        },
                        onOpenBill = {
                            viewModel.selectPeriod(period.id)
                            onOpenPeriodBill(period.id)
                        },
                        onEdit = {
                            periodDialogError = null
                            editingPeriod = period
                        },
                        onDelete = { periodPendingDelete = period },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }

    // Dialogs
    if (showCreateTeamDialog) {
        CreateTeamDialog(
            title = if (uiState.allMembers.isEmpty()) "Create Team (টিম তৈরি করুন)" else "নতুন সদস্য যোগ করুন",
            onDismiss = { showCreateTeamDialog = false },
            onSave = { list ->
                viewModel.saveNewMembers(list) {
                    showCreateTeamDialog = false
                }
            }
        )
    }

    editingMember?.let { member ->
        EditMemberDialog(
            member = member,
            onDismiss = { editingMember = null },
            onSave = { updated ->
                viewModel.updateMember(updated) { editingMember = null }
            }
        )
    }

    memberPendingDelete?.let { (member, history) ->
        AlertDialog(
            onDismissRequest = { memberPendingDelete = null },
            title = {
                Text(
                    text = if (history.hasHistory) "পুরোনো হিসাব সুরক্ষা (Warning)" else "সদস্য মুছে ফেলবেন?",
                    color = NavyPrimary
                )
            },
            text = {
                Text(
                    text = if (history.hasHistory) {
                        "${member.name}-এর নামে ${history.expenseCount}টি বাজার এন্ট্রি এবং ${history.mealCount}টি মিল রেকর্ড রয়েছে।\n\nপুরোনো হিসাব সুরক্ষিত রাখতে সদস্যকে সম্পূর্ণ মুছে না ফেলে নিষ্ক্রিয় (Deactivate) করা হবে, যাতে আগের হিসাব ঠিক থাকে।"
                    } else {
                        "আপনি কি নিশ্চিত যে ${member.name}-কে টিম থেকে মুছে ফেলতে চান?"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteOrDeactivateMember(member)
                        memberPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (history.hasHistory) WarmAmber else PayRed
                    )
                ) {
                    Text(if (history.hasHistory) "Deactivate Member" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { memberPendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showCreatePeriodDialog) {
        PeriodFormDialog(
            initialStartUtc = suggestedDates.first,
            initialEndUtc = suggestedDates.second,
            externalError = periodDialogError,
            onDismiss = { showCreatePeriodDialog = false },
            onSave = { name, start, end ->
                viewModel.createPeriod(name, start, end) { res ->
                    when (res) {
                        is OperationResult.Success -> showCreatePeriodDialog = false
                        is OperationResult.Error -> periodDialogError = res.message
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
            externalError = periodDialogError,
            onDismiss = { editingPeriod = null },
            onSave = { name, start, end ->
                viewModel.updatePeriod(period.copy(periodName = name, startDate = start, endDate = end)) { res ->
                    when (res) {
                        is OperationResult.Success -> editingPeriod = null
                        is OperationResult.Error -> periodDialogError = res.message
                    }
                }
            }
        )
    }

    periodPendingDelete?.let { period ->
        ConfirmDestructiveDialog(
            title = "Period মুছে ফেলবেন?",
            message = "\"${period.periodName}\" মুছে ফেললে এর সমস্ত বাজার খরচ, মিল রেকর্ড এবং PDF হিস্ট্রি মুছে যাবে। আপনি কি নিশ্চিত?",
            confirmLabel = "Delete Period",
            onDismiss = { periodPendingDelete = null },
            onConfirm = { viewModel.deletePeriod(period) }
        )
    }

    if (showGoogleSignInDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSigningInGoogle) showGoogleSignInDialog = false },
            title = {
                Text(
                    text = "Update to Web • Firebase Sync",
                    color = NavyPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "আপনার সর্বশেষ হিসাব ও ডেটা নিরাপদে ওয়েবসাইটে আপডেট করতে Google অ্যাকাউন্ট দিয়ে Sign In করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Backup File: ${WebSyncRepository.FIXED_BACKUP_FILE_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.signInWithGoogle(
                            activityContext = context,
                            uploadAfterSignIn = true
                        ) { signedIn ->
                            if (signedIn) {
                                showGoogleSignInDialog = false
                            }
                        }
                    },
                    enabled = !isSigningInGoogle,
                    modifier = Modifier.testTag("google_sign_in_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSigningInGoogle) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = PureWhite,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.btn_sign_in_google))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showGoogleSignInDialog = false },
                    enabled = !isSigningInGoogle
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun UpdateToWebCard(
    uploadStatus: WebUploadStatus,
    connectedEmail: String?,
    onUpdateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUploading = uploadStatus is WebUploadStatus.Uploading

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onUpdateClick,
                enabled = !isUploading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("update_to_web_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NavyPrimary,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = PureWhite,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.status_uploading),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = stringResource(R.string.btn_update_to_web),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_update_to_web),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            when (uploadStatus) {
                is WebUploadStatus.Idle -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = WebSyncRepository.FIXED_BACKUP_FILE_NAME,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!connectedEmail.isNullOrBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Firebase Connected",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = GetGreen
                            )
                        }
                    }
                }

                is WebUploadStatus.Uploading -> {
                    Surface(
                        color = IceBlueSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_upload_status_uploading")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = AccentBlue,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.status_uploading),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = NavyPrimary
                            )
                        }
                    }
                }

                is WebUploadStatus.Success -> {
                    Surface(
                        color = GetGreenBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_upload_status_success")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = GetGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.status_upload_success),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = GetGreen
                                )
                                Text(
                                    text = "${WebSyncRepository.FIXED_BACKUP_FILE_NAME} • ${DateUtils.formatTimestamp(uploadStatus.uploadedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                is WebUploadStatus.Failed -> {
                    Surface(
                        color = PayRedBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_upload_status_failed")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = PayRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.status_upload_failed),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = PayRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeAppHeader(userName: String) {
    val currentMonth = remember { DateUtils.currentMonthYear() }
    val currentDate = remember { DateUtils.currentDateDash() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(listOf(NavyPrimary, Color(0xFF163A7A)))
            )
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "মেসের হিসাব",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (userName.isNotBlank()) "স্বাগতম, $userName" else "Messer Hisab",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftBlueSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = PureWhite.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.22f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Current date",
                        tint = SoftBlueSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = currentMonth,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                        Text(
                            text = currentDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftBlueSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardSummaryGrid(
    activeMemberCount: Int,
    summary: com.example.domain.PeriodFinancialSummary,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Highlight Meal Rate Banner Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SoftBlueSurface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(NavyPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = null, tint = PureWhite)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Meal Rate • প্রতি মিলের খরচ",
                            style = MaterialTheme.typography.labelLarge,
                            color = NavyPrimary
                        )
                        Text(
                            text = if (summary.totalMeals == 0) "এখনও কোনো মিল যোগ হয়নি" else "${summary.totalMeals} টি মিলের গড় হিসাব",
                            style = MaterialTheme.typography.bodySmall,
                            color = NavyPrimary.copy(alpha = 0.78f)
                        )
                    }
                }
                Text(
                    text = MoneyUtils.formatRupee(summary.mealRateDisplay),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = NavyPrimary,
                    modifier = Modifier.testTag("dashboard_meal_rate")
                )
            }
        }

        // Row 1: Total Team + Total Meals
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryMetricCard(
                title = "Total Team",
                subtitle = "মোট সদস্য সংখ্যা",
                value = activeMemberCount.toString(),
                icon = Icons.Default.Groups,
                iconBg = IceBlueSurface,
                iconTint = NavyPrimary,
                valueColor = NavyPrimary,
                modifier = Modifier.weight(1f).testTag("card_total_team")
            )
            SummaryMetricCard(
                title = "Total Meals",
                subtitle = "মোট মিল সংখ্যা",
                value = summary.totalMeals.toString(),
                icon = Icons.Default.Restaurant,
                iconBg = IceBlueSurface,
                iconTint = AccentBlue,
                valueColor = NavyPrimary,
                modifier = Modifier.weight(1f).testTag("card_total_meals")
            )
        }

        // Row 2: Total Expense + Total Deposit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryMetricCard(
                title = "Total Expense",
                subtitle = "মোট বাজার খরচ",
                value = MoneyUtils.formatCompactRupee(summary.totalExpense),
                icon = Icons.Default.ShoppingCart,
                iconBg = WarmAmberBg,
                iconTint = WarmAmber,
                valueColor = NavyPrimary,
                modifier = Modifier.weight(1f).testTag("card_total_expense")
            )
            SummaryMetricCard(
                title = "Total Deposit",
                subtitle = "মোট জমা",
                value = MoneyUtils.formatCompactRupee(summary.totalDeposits),
                icon = Icons.Default.AccountBalanceWallet,
                iconBg = IceBlueSurface,
                iconTint = AccentBlue,
                valueColor = NavyPrimary,
                modifier = Modifier.weight(1f).testTag("card_total_deposit")
            )
        }

        // Row 3: Total Due (Red) + Total Get (Green)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryMetricCard(
                title = "Total Due (Pay)",
                subtitle = "মোট বাকি টাকা",
                value = MoneyUtils.formatRupee(summary.totalDueToPay),
                icon = Icons.Default.TrendingDown,
                iconBg = PayRedBg,
                iconTint = PayRed,
                valueColor = PayRed,
                modifier = Modifier.weight(1f).testTag("card_total_due")
            )
            SummaryMetricCard(
                title = "Total Get",
                subtitle = "মোট ফেরতযোগ্য টাকা",
                value = MoneyUtils.formatRupee(summary.totalGetBack),
                icon = Icons.Default.TrendingUp,
                iconBg = GetGreenBg,
                iconTint = GetGreen,
                valueColor = GetGreen,
                modifier = Modifier.weight(1f).testTag("card_total_get")
            )
        }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    subtitle: String,
    value: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TeamMemberRowCard(
    member: TeamMember,
    onEdit: () -> Unit,
    onDeleteClick: () -> Unit,
    onReactivate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initialText = when {
        member.initialBalance > BigDecimal.ZERO -> "Initial: +${MoneyUtils.formatCompactRupee(member.initialBalance)} (জমা)"
        member.initialBalance < BigDecimal.ZERO -> "Initial: ${MoneyUtils.formatCompactRupee(member.initialBalance)} (বাকি)"
        else -> "Initial: ₹0"
    }
    val initialColor = when {
        member.initialBalance > BigDecimal.ZERO -> GetGreen
        member.initialBalance < BigDecimal.ZERO -> PayRed
        else -> TextSecondary
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (member.isActive) PureWhite else SettledSlateBg
        ),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (member.isActive) SoftBlueSurface else OutlineSubtle),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = member.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = NavyPrimary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (member.isActive) TextPrimary else SettledSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!member.isActive) {
                        Spacer(Modifier.width(6.dp))
                        Surface(color = WarmAmberBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Inactive",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = initialText,
                    style = MaterialTheme.typography.bodySmall,
                    color = initialColor
                )
            }
            if (member.isActive) {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit ${member.name}", tint = AccentBlue)
                }
                IconButton(onClick = onDeleteClick, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${member.name}", tint = PayRed)
                }
            } else {
                IconButton(onClick = onReactivate, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Restore, contentDescription = "Reactivate ${member.name}", tint = GetGreen)
                }
            }
        }
    }
}

@Composable
fun PeriodCardItem(
    period: MealPeriod,
    totalMeals: Int,
    totalExpense: BigDecimal,
    mealRate: BigDecimal,
    isSelected: Boolean,
    onOpenExpenses: () -> Unit,
    onOpenBill: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenExpenses),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) AccentBlue else OutlineSubtle.copy(alpha = 0.6f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 0.5.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = period.periodName,
                        style = MaterialTheme.typography.titleMedium,
                        color = NavyPrimary
                    )
                    Text(
                        text = DateUtils.formatPeriodRange(period.startDate, period.endDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit period", tint = AccentBlue, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete period", tint = PayRed, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(IceBlueSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniPeriodStat("মোট বাজার", MoneyUtils.formatCompactRupee(totalExpense))
                MiniPeriodStat("Total Meals", totalMeals.toString())
                MiniPeriodStat("Meal Rate", MoneyUtils.formatRupee(mealRate))
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenExpenses,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Text("বাজার ও মিল", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onOpenBill,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Text("হিসাব দেখুন", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun MiniPeriodStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
    }
}
