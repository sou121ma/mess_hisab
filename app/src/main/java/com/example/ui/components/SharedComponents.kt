package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.TeamMember
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.GetGreen
import com.example.ui.theme.GetGreenBg
import com.example.ui.theme.IceBlueSurface
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PayRed
import com.example.ui.theme.PayRedBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SettledSlate
import com.example.ui.theme.SettledSlateBg
import com.example.ui.theme.SoftBlueSurface
import com.example.ui.theme.TextSecondary
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import java.math.BigDecimal

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    actionTestTag: String = "empty_action_button",
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(SoftBlueSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NavyPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NavyPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier.testTag(actionTestTag),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun BalanceBadge(dueAmount: BigDecimal, modifier: Modifier = Modifier) {
    val rounded = MoneyUtils.roundDisplay(dueAmount)
    val (bg, fg) = when {
        rounded < BigDecimal.ZERO -> GetGreenBg to GetGreen
        rounded > BigDecimal.ZERO -> PayRedBg to PayRed
        else -> SettledSlateBg to SettledSlate
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = MoneyUtils.formatSignedBalance(rounded),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MesserDatePickerDialog(
    initialDateUtc: Long,
    onDismiss: () -> Unit,
    onDateSelected: (Long) -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = DateUtils.normalizeToUtcMidnight(initialDateUtc)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onDateSelected(DateUtils.normalizeToUtcMidnight(it))
                    }
                    onDismiss()
                },
                modifier = Modifier.testTag("date_picker_confirm")
            ) {
                Text("OK", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = state)
    }
}

@Composable
fun DateFieldButton(
    label: String,
    dateUtc: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "date_field_button"
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = IceBlueSurface,
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = label,
                tint = NavyPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(
                    DateUtils.formatSlashDate(dateUtc),
                    style = MaterialTheme.typography.titleSmall,
                    color = NavyPrimary
                )
            }
        }
    }
}

private data class DraftMemberRow(val id: Int, var name: String = "", var initialBalanceText: String = "0")

@Composable
fun CreateTeamDialog(
    title: String = "Create Team (সদস্য যোগ করুন)",
    onDismiss: () -> Unit,
    onSave: (List<Pair<String, BigDecimal>>) -> Unit
) {
    val rows = remember {
        mutableStateListOf(
            DraftMemberRow(1, "", "0"),
            DraftMemberRow(2, "", "0")
        )
    }
    var nextId by remember { mutableStateOf(3) }
    var errorText by remember { mutableStateOf<String?>(null) }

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
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, tint = NavyPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(title, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                Text(
                    text = "Initial Amount: 100 = জমা (₹100), 0 = সমান, -100 = আগের বাকি (₹100)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rows.forEachIndexed { idx, draft ->
                        var nameVal by remember(draft.id) { mutableStateOf(draft.name) }
                        var amtVal by remember(draft.id) { mutableStateOf(draft.initialBalanceText) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = nameVal,
                                onValueChange = {
                                    nameVal = it
                                    rows[idx] = draft.copy(name = it, initialBalanceText = amtVal)
                                    errorText = null
                                },
                                label = { Text("Member ${idx + 1}") },
                                placeholder = { Text("নাম") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("member_name_input_$idx")
                            )
                            OutlinedTextField(
                                value = amtVal,
                                onValueChange = {
                                    amtVal = it
                                    rows[idx] = draft.copy(name = nameVal, initialBalanceText = it)
                                    errorText = null
                                },
                                label = { Text("Initial (₹)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .testTag("member_balance_input_$idx")
                            )
                            if (rows.size > 1) {
                                IconButton(
                                    onClick = { rows.removeAt(idx) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Remove row",
                                        tint = PayRed
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        rows.add(DraftMemberRow(nextId++, "", "0"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_member_row_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("+ Add Member")
                }

                errorText?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = PayRed)
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val parsed = mutableListOf<Pair<String, BigDecimal>>()
                            for (row in rows) {
                                val trimmedName = row.name.trim()
                                if (trimmedName.isEmpty()) continue
                                val rawAmt = row.initialBalanceText.trim().ifEmpty { "0" }
                                val dec = MoneyUtils.parseDecimal(rawAmt)
                                if (dec == null) {
                                    errorText = "${trimmedName}-এর Initial Amount সঠিক সংখ্যা নয়"
                                    return@Button
                                }
                                parsed.add(trimmedName to dec)
                            }
                            if (parsed.isEmpty()) {
                                errorText = "কমপক্ষে একজন সদস্যের নাম লিখুন"
                                return@Button
                            }
                            onSave(parsed)
                        },
                        modifier = Modifier.testTag("save_team_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Team")
                    }
                }
            }
        }
    }
}

@Composable
fun EditMemberDialog(
    member: TeamMember,
    onDismiss: () -> Unit,
    onSave: (TeamMember) -> Unit
) {
    var name by remember(member) { mutableStateOf(member.name) }
    var balanceText by remember(member) { mutableStateOf(member.initialBalance.stripTrailingZeros().toPlainString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("সদস্য সম্পাদনা (Edit Member)", color = NavyPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Member Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_member_name")
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it; error = null },
                    label = { Text("Initial Amount (₹)") },
                    supportingText = { Text("+ জমা, 0 সমান, - আগের বাকি") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("edit_member_balance")
                )
                error?.let { Text(it, color = PayRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    val parsed = MoneyUtils.parseDecimal(balanceText.ifBlank { "0" })
                    when {
                        trimmed.isEmpty() -> error = "নাম খালি রাখা যাবে না"
                        parsed == null -> error = "সঠিক সংখ্যা লিখুন"
                        else -> onSave(member.copy(name = trimmed, initialBalance = parsed))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PeriodFormDialog(
    existingPeriod: MealPeriod? = null,
    initialStartUtc: Long,
    initialEndUtc: Long,
    externalError: String? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, startUtc: Long, endUtc: Long) -> Unit
) {
    var startUtc by remember { mutableStateOf(existingPeriod?.startDate ?: initialStartUtc) }
    var endUtc by remember { mutableStateOf(existingPeriod?.endDate ?: initialEndUtc) }
    var periodName by remember {
        mutableStateOf(
            existingPeriod?.periodName ?: DateUtils.formatPeriodRange(initialStartUtc, initialEndUtc)
        )
    }
    var userEditedName by remember { mutableStateOf(existingPeriod != null) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DateRange, contentDescription = null, tint = NavyPrimary)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (existingPeriod == null) "নতুন Period তৈরি করুন" else "Period সম্পাদনা করুন",
                    color = NavyPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = periodName,
                    onValueChange = {
                        periodName = it
                        userEditedName = true
                        localError = null
                    },
                    label = { Text("Period Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("period_name_input")
                )
                DateFieldButton(
                    label = "Start Date (শুরুর তারিখ)",
                    dateUtc = startUtc,
                    onClick = { showStartPicker = true },
                    testTag = "period_start_date_btn"
                )
                DateFieldButton(
                    label = "End Date (শেষের তারিখ)",
                    dateUtc = endUtc,
                    onClick = { showEndPicker = true },
                    testTag = "period_end_date_btn"
                )
                val shownError = localError ?: externalError
                if (shownError != null) {
                    Surface(
                        color = PayRedBg,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = shownError,
                            color = PayRed,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (startUtc > endUtc) {
                        localError = "শুরুর তারিখ শেষের তারিখের পরে হতে পারে না"
                        return@Button
                    }
                    onSave(periodName.trim().ifEmpty { DateUtils.formatPeriodRange(startUtc, endUtc) }, startUtc, endUtc)
                },
                modifier = Modifier.testTag("save_period_button"),
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
            ) {
                Text("Save Period")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showStartPicker) {
        MesserDatePickerDialog(
            initialDateUtc = startUtc,
            onDismiss = { showStartPicker = false },
            onDateSelected = { picked ->
                startUtc = picked
                if (!userEditedName) {
                    periodName = DateUtils.formatPeriodRange(startUtc, endUtc)
                }
                localError = null
            }
        )
    }

    if (showEndPicker) {
        MesserDatePickerDialog(
            initialDateUtc = endUtc,
            onDismiss = { showEndPicker = false },
            onDateSelected = { picked ->
                endUtc = picked
                if (!userEditedName) {
                    periodName = DateUtils.formatPeriodRange(startUtc, endUtc)
                }
                localError = null
            }
        )
    }
}

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    confirmColor: Color = PayRed,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = NavyPrimary) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = confirmColor)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
