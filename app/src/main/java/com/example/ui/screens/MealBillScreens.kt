package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.ExportedPdf
import com.example.domain.FinancialCalculator
import com.example.domain.MemberFinancialRow
import com.example.ui.components.BalanceBadge
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AppBackground
import com.example.ui.theme.GetGreen
import com.example.ui.theme.IceBlueSurface
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PayRed
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SettledSlate
import com.example.ui.theme.SoftBlueSurface
import com.example.ui.theme.TableHeaderBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.util.DateUtils
import com.example.util.FileShareUtils
import com.example.util.MoneyUtils
import java.math.BigDecimal

@Composable
fun MealBillPeriodsScreen(
    uiState: DashboardUiState,
    onSelectPeriod: (Long) -> Unit,
    onGoCreatePeriod: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavyPrimary)
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Column {
                Text("মিল হিসাব", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                Text("Individual Financial Summary & PDF Export", style = MaterialTheme.typography.bodySmall, color = SoftBlueSurface)
            }
        }

        if (uiState.periods.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Default.Calculate,
                    title = "কোনো হিসাব Period পাওয়া যায়নি",
                    subtitle = "মিল হিসাব ও সদস্যদের জমা/বাকি দেখতে আগে একটি Meal & Expenses period তৈরি করুন।",
                    actionLabel = "খরচ / বাজার-এ যান",
                    onAction = onGoCreatePeriod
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
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPeriod(period.id) }
                            .testTag("bill_period_card_${period.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(period.periodName, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                                    Text(
                                        DateUtils.formatPeriodRange(period.startDate, period.endDate),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Surface(color = SoftBlueSurface, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "হিসাব দেখুন",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = NavyPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(IceBlueSurface)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BillMiniStat("Members", (summary?.totalMembers ?: 0).toString())
                                BillMiniStat("Meals", (summary?.totalMeals ?: 0).toString())
                                BillMiniStat("Expense", MoneyUtils.formatCompactRupee(summary?.totalExpense ?: BigDecimal.ZERO))
                                BillMiniStat("Rate", MoneyUtils.formatRupee(summary?.mealRateDisplay ?: BigDecimal.ZERO))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = NavyPrimary)
    }
}

@Composable
fun MealBillDetailScreen(
    periodId: Long,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    val period by remember(periodId) { viewModel.repository.observePeriod(periodId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val expenses by remember(periodId) { viewModel.repository.observeExpensesForPeriod(periodId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val meals by remember(periodId) { viewModel.repository.observeMealsForPeriod(periodId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val pdfHistory by remember(periodId) { viewModel.repository.observePdfsForPeriod(periodId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allMembers by viewModel.allMembers.collectAsStateWithLifecycle()
    val isExportingPdf by viewModel.isExportingPdf.collectAsStateWithLifecycle()

    val summary = remember(period, allMembers, expenses, meals) {
        FinancialCalculator.calculatePeriodSummary(period, allMembers, expenses, meals)
    }

    var selectedMemberDetail by remember { mutableStateOf<MemberFinancialRow?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var includeMarketDetails by remember { mutableStateOf(true) }
    var recentlyExportedPdf by remember { mutableStateOf<ExportedPdf?>(null) }
    var pdfPendingDelete by remember { mutableStateOf<ExportedPdf?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        // Top App Bar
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("bill_detail_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "মিল হিসাব (Meal Bill)",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                    period?.let {
                        Text(
                            text = "${it.periodName} • ${DateUtils.formatPeriodRange(it.startDate, it.endDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftBlueSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Main Meal Bill Summary Card — Directly inspired by Reference Image 1
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        // Deep Navy Title Banner
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(NavyPrimary)
                                .padding(vertical = 14.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "MEAL BILL SUMMARY",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = PureWhite
                                )
                                period?.let {
                                    Text(
                                        text = it.periodName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftBlueSurface
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Soft Light Blue Summary Strip (4 stats)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SoftBlueSurface)
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            SummaryStripMetric("Members", summary.totalMembers.toString())
                            SummaryStripMetric("Total Meals", summary.totalMeals.toString())
                            SummaryStripMetric("Total Expense", MoneyUtils.formatCompactRupee(summary.totalExpense))
                            SummaryStripMetric("Meal Rate", MoneyUtils.formatRupee(summary.mealRateDisplay))
                        }

                        if (summary.totalMeals == 0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "এই period-এ এখনও কোনো মিল এন্ট্রি নেই (Meal Rate: ₹0.00)।",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        // Member-wise Financial Table
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(PureWhite)
                        ) {
                            // Table Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(TableHeaderBg)
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TableHeaderCell("Name", Modifier.weight(1.25f), TextAlign.Start)
                                TableHeaderCell("Meal", Modifier.weight(0.55f), TextAlign.Center)
                                TableHeaderCell("Deposit", Modifier.weight(0.95f), TextAlign.End)
                                TableHeaderCell("Cost", Modifier.weight(0.95f), TextAlign.End)
                                TableHeaderCell("জমা / বাকি", Modifier.weight(1.35f), TextAlign.End)
                            }
                            HorizontalDivider(color = NavyPrimary.copy(alpha = 0.25f), thickness = 1.dp)

                            if (summary.rows.isEmpty()) {
                                Text(
                                    text = "কোনো সদস্যের তথ্য নেই",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(20.dp)
                                )
                            } else {
                                summary.rows.forEachIndexed { idx, row ->
                                    val rowBg = if (idx % 2 == 1) IceBlueSurface else PureWhite
                                    val balanceColor = when {
                                        row.isGet -> GetGreen
                                        row.isPay -> PayRed
                                        else -> SettledSlate
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(rowBg)
                                            .clickable { selectedMemberDetail = row }
                                            .padding(horizontal = 8.dp, vertical = 11.dp)
                                            .testTag("bill_member_row_${row.member.id}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = row.member.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1.25f)
                                        )
                                        Text(
                                            text = row.totalMeals.toString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(0.55f)
                                        )
                                        Text(
                                            text = MoneyUtils.formatCompactRupee(row.totalDeposit),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary,
                                            textAlign = TextAlign.End,
                                            maxLines = 1,
                                            modifier = Modifier.weight(0.95f)
                                        )
                                        Text(
                                            text = MoneyUtils.formatRupee(row.displayMealCost),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary,
                                            textAlign = TextAlign.End,
                                            maxLines = 1,
                                            modifier = Modifier.weight(0.95f)
                                        )
                                        Text(
                                            text = MoneyUtils.formatSignedBalance(row.displayDue),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = balanceColor,
                                            textAlign = TextAlign.End,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1.35f)
                                        )
                                    }
                                    HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.4f))
                                }

                                // Bold Total Row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(TableHeaderBg)
                                        .padding(horizontal = 8.dp, vertical = 12.dp)
                                        .testTag("bill_total_row"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Total",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = NavyPrimary,
                                        modifier = Modifier.weight(1.25f)
                                    )
                                    Text(
                                        text = summary.totalMeals.toString(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = NavyPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(0.55f)
                                    )
                                    Text(
                                        text = MoneyUtils.formatCompactRupee(summary.totalDeposits),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = NavyPrimary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.95f)
                                    )
                                    Text(
                                        text = MoneyUtils.formatRupee(summary.totalMealCostDisplay),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = NavyPrimary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.95f)
                                    )
                                    Text(
                                        text = MoneyUtils.formatPlainAmount(summary.netBalanceDisplay),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = NavyPrimary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1.35f)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "টিপস: যেকোনো সদস্যের নামের উপর ট্যাপ করে বিস্তারিত হিসাব ও বাজারের তালিকা দেখুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        if (summary.roundingDifference.compareTo(BigDecimal.ZERO) != 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Rounding adjustment across individual rows: ${MoneyUtils.formatRupee(summary.roundingDifference)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Export to PDF CTA
            item {
                Button(
                    onClick = { showExportDialog = true },
                    enabled = !isExportingPdf && period != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("export_pdf_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    if (isExportingPdf) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("PDF তৈরি হচ্ছে...")
                    } else {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Export to PDF",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            // Exported PDF History Section
            item {
                Text(
                    text = "Exported PDF History (${pdfHistory.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = NavyPrimary
                )
            }

            if (pdfHistory.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "এই period-এর এখনও কোনো PDF export করা হয়নি।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(pdfHistory, key = { it.id }) { pdf ->
                    ExportedPdfCard(
                        pdf = pdf,
                        onView = { FileShareUtils.viewPdf(context, pdf.filePath) },
                        onShare = { FileShareUtils.sharePdf(context, pdf.filePath, pdf.fileName) },
                        onDelete = { pdfPendingDelete = pdf }
                    )
                }
            }
        }
    }

    // Member Detail Breakdown Dialog
    selectedMemberDetail?.let { row ->
        AlertDialog(
            onDismissRequest = { selectedMemberDetail = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(row.member.name, color = NavyPrimary)
                    BalanceBadge(dueAmount = row.displayDue)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(color = IceBlueSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BreakdownLine("Initial Balance", MoneyUtils.formatCompactRupee(row.initialBalance))
                            BreakdownLine("Total Market Payments", MoneyUtils.formatCompactRupee(row.marketPayments))
                            BreakdownLine("Total Deposit", MoneyUtils.formatCompactRupee(row.totalDeposit), bold = true)
                            HorizontalDivider(color = OutlineSubtle)
                            BreakdownLine("Total Meals", "${row.totalMeals} (দুপুর ${row.lunchMeals}, রাত ${row.dinnerMeals})")
                            BreakdownLine("Meal Rate", MoneyUtils.formatRupee(summary.mealRateDisplay))
                            BreakdownLine("Total Meal Cost", MoneyUtils.formatRupee(row.displayMealCost), bold = true)
                            HorizontalDivider(color = OutlineSubtle)
                            BreakdownLine(
                                label = "Final Get / Pay",
                                value = MoneyUtils.formatSignedBalance(row.displayDue),
                                bold = true
                            )
                        }
                    }

                    Text(
                        text = "বাজারের ইতিহাস (${row.memberExpenses.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary
                    )
                    if (row.memberExpenses.isEmpty()) {
                        Text(
                            text = "এই period-এ কোনো বাজারের এন্ট্রি নেই।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        row.memberExpenses.sortedByDescending { it.date }.forEach { exp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AppBackground)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(exp.description, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                    Text(DateUtils.formatSlashDate(exp.date), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Text(
                                    MoneyUtils.formatCompactRupee(exp.amount),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NavyPrimary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { selectedMemberDetail = null }, colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)) {
                    Text("Close")
                }
            }
        )
    }

    // Export PDF Options Dialog
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = NavyPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("PDF Export Options", color = NavyPrimary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(IceBlueSurface)
                            .clickable { includeMarketDetails = !includeMarketDetails }
                            .padding(8.dp)
                            .testTag("pdf_include_market_checkbox"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includeMarketDetails,
                            onCheckedChange = { includeMarketDetails = it },
                            colors = CheckboxDefaults.colors(checkedColor = NavyPrimary)
                        )
                        Text(
                            text = "বাজারের Details যোগ করুন",
                            style = MaterialTheme.typography.titleSmall,
                            color = NavyPrimary
                        )
                    }
                    Text(
                        text = if (includeMarketDetails) {
                            "সম্পূর্ণ PDF: উপরে তারিখ অনুযায়ী সমস্ত বাজারের তালিকা + নিচে সদস্যদের মিল বিল সারাংশ টেবিল থাকবে।"
                        } else {
                            "সংক্ষিপ্ত PDF: শুধুমাত্র Period সারাংশ এবং সদস্যদের মিল বিল টেবিল থাকবে (বাজারের তালিকা ছাড়া)।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportDialog = false
                        viewModel.exportPdfForPeriod(periodId, includeMarketDetails) { exported ->
                            recentlyExportedPdf = exported
                        }
                    },
                    modifier = Modifier.testTag("confirm_export_pdf_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Text("Generate PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Post-Export Quick View/Share Dialog
    recentlyExportedPdf?.let { pdf ->
        AlertDialog(
            onDismissRequest = { recentlyExportedPdf = null },
            title = { Text("PDF সফলভাবে তৈরি হয়েছে!", color = GetGreen) },
            text = {
                Text(
                    text = "${pdf.fileName}\n\nআপনি এখন PDF টি দেখতে বা WhatsApp/অন্য অ্যাপে শেয়ার করতে পারেন।",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        recentlyExportedPdf = null
                        FileShareUtils.sharePdf(context, pdf.filePath, pdf.fileName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    recentlyExportedPdf = null
                    FileShareUtils.viewPdf(context, pdf.filePath)
                }) {
                    Text("View PDF")
                }
            }
        )
    }

    pdfPendingDelete?.let { pdf ->
        ConfirmDestructiveDialog(
            title = "PDF মুছে ফেলবেন?",
            message = "\"${pdf.fileName}\" ফাইলটি স্থায়ীভাবে মুছে ফেলতে চান?",
            onDismiss = { pdfPendingDelete = null },
            onConfirm = { viewModel.deleteExportedPdf(pdf) }
        )
    }
}

@Composable
private fun SummaryStripMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = NavyPrimary.copy(alpha = 0.8f))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = NavyPrimary
        )
    }
}

@Composable
private fun TableHeaderCell(text: String, modifier: Modifier, align: TextAlign) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = TextSecondary,
        textAlign = align,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
private fun BreakdownLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            color = NavyPrimary
        )
    }
}

@Composable
fun ExportedPdfCard(
    pdf: ExportedPdf,
    onView: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SoftBlueSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Description, contentDescription = null, tint = NavyPrimary)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pdf.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (pdf.includesMarketDetails) "Full Details" else "Summary Only"} • ${DateUtils.formatTimestamp(pdf.exportedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onView, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Visibility, contentDescription = "View PDF", tint = NavyPrimary, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onShare, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Share, contentDescription = "Share PDF", tint = AccentBlue, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete PDF", tint = PayRed, modifier = Modifier.size(19.dp))
            }
        }
    }
}
