package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.local.entity.ExportedPdf
import com.example.data.local.entity.UserProfile
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AppBackground
import com.example.ui.theme.GetGreen
import com.example.ui.theme.GetGreenBg
import com.example.ui.theme.IceBlueSurface
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PayRed
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBlueSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.MainViewModel
import com.example.util.DateUtils
import com.example.util.FileShareUtils
import com.example.util.MoneyUtils

private const val DEV_WHATSAPP_NUMBER = "917585081578"
private const val DEV_MOBILE_DISPLAY = "7585081578"
private const val DEV_FACEBOOK_URL = "https://www.facebook.com/sou121ma"
private const val DEV_INSTAGRAM_URL = "https://www.instagram.com/sou121ma"
private const val DEV_UPI_ID = "dvideo121@okhdfcbank"

@Composable
fun SettingsScreen(
    profile: UserProfile?,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestoreBackup.collectAsStateWithLifecycle()
    val allPdfs by viewModel.allExportedPdfs.collectAsStateWithLifecycle()
    val googleUser by viewModel.googleUser.collectAsStateWithLifecycle()
    val isSigningInGoogle by viewModel.isSigningInGoogle.collectAsStateWithLifecycle()

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showBackupOptionsDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showHelpMeDialog by remember { mutableStateOf(false) }
    var pdfPendingDelete by remember { mutableStateOf<ExportedPdf?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.saveBackupToUri(it) }
    }

    val restoreFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.inspectBackupFromUri(it) }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageStats()
    }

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
                Text("Settings", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                Text("প্রোফাইল, Backup & Restore, Storage এবং Developer", style = MaterialTheme.typography.bodySmall, color = SoftBlueSurface)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // A. Profile Edit Section
            item {
                SettingsSectionCard(title = "User Profile (প্রোফাইল)", icon = Icons.Default.Person) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.name ?: "Set Name",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Mobile: ${profile?.mobileNumber ?: "-"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = { showEditProfileDialog = true },
                            modifier = Modifier.testTag("settings_edit_profile_btn"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit")
                        }
                    }
                }
            }

            // B. Backup & Restore Section
            item {
                SettingsSectionCard(title = "Backup & Restore (ডেটা ব্যাকআপ)", icon = Icons.Default.Backup) {
                    Text(
                        text = "সমস্ত সদস্য, Period, বাজার খরচ, মিল এবং প্রোফাইল JSON ফাইলে সংরক্ষণ বা Restore করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showBackupOptionsDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_data_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup Data")
                        }
                        OutlinedButton(
                            onClick = {
                                restoreFilePicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_data_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore Data")
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = OutlineSubtle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = if (googleUser != null) GetGreen else TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Firebase Web Sync",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NavyPrimary
                                )
                            }
                            Text(
                                text = googleUser?.email ?: "Google অ্যাকাউন্ট সংযুক্ত নয়",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        if (googleUser != null) {
                            OutlinedButton(
                                onClick = { viewModel.signOutGoogle(context) },
                                modifier = Modifier.testTag("settings_google_sign_out_btn"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sign Out", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.signInWithGoogle(context) },
                                enabled = !isSigningInGoogle,
                                modifier = Modifier.testTag("settings_google_sign_in_btn"),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Sign in with Google", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // C. Storage & Cache Management
            item {
                SettingsSectionCard(title = "Storage & Cache Management", icon = Icons.Default.Storage) {
                    StorageStatRow("Database Size", MoneyUtils.formatBytes(storageStats.databaseBytes))
                    StorageStatRow("PDF Storage Size", MoneyUtils.formatBytes(storageStats.pdfStorageBytes))
                    StorageStatRow("Temporary Files Size", MoneyUtils.formatBytes(storageStats.tempFilesBytes))
                    StorageStatRow("Cache Size", MoneyUtils.formatBytes(storageStats.cacheBytes))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = OutlineSubtle)
                    StorageStatRow(
                        label = "Total App Data Size",
                        value = MoneyUtils.formatBytes(storageStats.totalAppDataBytes),
                        bold = true
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showClearCacheDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_cache_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NavyPrimary)
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Cache (শুধুমাত্র নিরাপদ ক্যাশ মুছুন)")
                    }
                }
            }

            // All Exported PDFs Section
            if (allPdfs.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Saved PDF Reports (${allPdfs.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = NavyPrimary
                        )
                    }
                }
                items(allPdfs, key = { "settings_pdf_${it.id}" }) { pdf ->
                    ExportedPdfCard(
                        pdf = pdf,
                        onView = { FileShareUtils.viewPdf(context, pdf.filePath) },
                        onShare = { FileShareUtils.sharePdf(context, pdf.filePath, pdf.fileName) },
                        onDelete = { pdfPendingDelete = pdf }
                    )
                }
            }

            // D. Developer Section
            item {
                SettingsSectionCard(title = "Developer Info", icon = Icons.Default.Code) {
                    Text(
                        text = "Developer: Soumajit Maity",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = NavyPrimary
                    )
                    Text(
                        text = "Mobile / WhatsApp: $DEV_MOBILE_DISPLAY",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "App Version: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentBlue
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SocialActionButton(
                            label = "WhatsApp",
                            icon = Icons.Default.Chat,
                            containerColor = GetGreen,
                            modifier = Modifier.weight(1f).testTag("dev_whatsapp_btn"),
                            onClick = { FileShareUtils.openWhatsApp(context, DEV_WHATSAPP_NUMBER) }
                        )
                        SocialActionButton(
                            label = "Facebook",
                            icon = Icons.Default.Public,
                            containerColor = Color(0xFF1877F2),
                            modifier = Modifier.weight(1f).testTag("dev_facebook_btn"),
                            onClick = { FileShareUtils.openExternalUrl(context, DEV_FACEBOOK_URL, "Facebook খোলা যায়নি") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SocialActionButton(
                            label = "Instagram",
                            icon = Icons.Default.CameraAlt,
                            containerColor = Color(0xFFC13584),
                            modifier = Modifier.weight(1f).testTag("dev_instagram_btn"),
                            onClick = { FileShareUtils.openExternalUrl(context, DEV_INSTAGRAM_URL, "Instagram খোলা যায়নি") }
                        )
                        SocialActionButton(
                            label = "Help Me",
                            icon = Icons.Default.Favorite,
                            containerColor = NavyPrimary,
                            modifier = Modifier.weight(1f).testTag("dev_help_me_btn"),
                            onClick = { showHelpMeDialog = true }
                        )
                    }
                }
            }
        }
    }

    // Edit Profile Dialog
    if (showEditProfileDialog) {
        var name by remember(profile) { mutableStateOf(profile?.name.orEmpty()) }
        var mobile by remember(profile) { mutableStateOf(profile?.mobileNumber.orEmpty()) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("প্রোফাইল সম্পাদনা (Edit Profile)", color = NavyPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; error = null },
                        label = { Text("User Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15); error = null },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    error?.let { Text(it, color = PayRed, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            name.trim().isEmpty() -> error = "অনুগ্রহ করে নাম লিখুন"
                            mobile.trim().length < 10 -> error = "সঠিক মোবাইল নম্বর লিখুন"
                            else -> viewModel.saveProfile(name, mobile) { showEditProfileDialog = false }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Backup Destination Options Dialog
    if (showBackupOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showBackupOptionsDialog = false },
            title = { Text("Backup JSON সংরক্ষণ করুন", color = NavyPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "আপনার ফোনের Downloads বা যেকোনো ফোল্ডারে সেভ করুন অথবা WhatsApp / Google Drive-এ শেয়ার করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Button(
                        onClick = {
                            showBackupOptionsDialog = false
                            createBackupLauncher.launch(FileShareUtils.defaultBackupFileName())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_backup_to_phone_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save to Phone (Downloads / Folder)")
                    }
                    OutlinedButton(
                        onClick = {
                            showBackupOptionsDialog = false
                            viewModel.exportAndShareBackup(context)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_backup_file_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share Backup (WhatsApp / Drive)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBackupOptionsDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Restore Confirmation Dialog
    pendingRestore?.let { parsed ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingRestore() },
            title = { Text("Restore Data নিশ্চিত করুন", color = NavyPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "এই Backup ফাইলটি Restore করলে বর্তমান অ্যাপের সমস্ত ডেটা প্রতিস্থাপিত (Replace) হবে।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PayRed,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(color = IceBlueSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Backup-এ প্রাপ্ত তথ্য:", style = MaterialTheme.typography.labelLarge, color = NavyPrimary)
                            Text("• Team Members: ${parsed.summary.memberCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Meal Periods: ${parsed.summary.periodCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Market Expenses: ${parsed.summary.expenseCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Daily Meal Records: ${parsed.summary.mealEntryCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Backup Date: ${DateUtils.formatTimestamp(parsed.summary.exportedAt)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmRestoreBackup() },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmAmber)
                ) {
                    Text("Restore Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingRestore() }) { Text("Cancel") }
            }
        )
    }

    // Clear Cache Confirmation Dialog
    if (showClearCacheDialog) {
        ConfirmDestructiveDialog(
            title = "Clear Cache নিশ্চিত করুন",
            message = "শুধুমাত্র অস্থায়ী ক্যাশ ফাইল (Cache) মুছে ফেলা হবে। আপনার প্রোফাইল, সদস্য, বাজার খরচ, মিল হিসাব, Backup বা Exported PDF কিছুই মুছবে না।",
            confirmLabel = "Clear Cache",
            confirmColor = NavyPrimary,
            onDismiss = { showClearCacheDialog = false },
            onConfirm = { viewModel.clearSafeCache() }
        )
    }

    // Help Me / Support Developer Popup
    if (showHelpMeDialog) {
        AlertDialog(
            onDismissRequest = { showHelpMeDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(GetGreenBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = GetGreen, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("Support Developer", color = NavyPrimary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "আপনারা চাইলে আমাকে ₹5 থেকে ₹10 দিয়ে support করতে পারেন। আপনাদের ছোট্ট contribution আমাকে এই app আরও ভালো করতে সাহায্য করবে। ❤️",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Start
                    )
                    Surface(
                        color = IceBlueSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("UPI ID: $DEV_UPI_ID", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                            Text("UPI Number: $DEV_MOBILE_DISPLAY", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                FileShareUtils.copyToClipboard(context, "UPI ID", DEV_UPI_ID, "UPI ID কপি করা হয়েছে")
                            },
                            modifier = Modifier.weight(1f).testTag("copy_upi_id_btn"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy UPI ID", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                FileShareUtils.copyToClipboard(context, "UPI Number", DEV_MOBILE_DISPLAY, "UPI নম্বর কপি করা হয়েছে")
                            },
                            modifier = Modifier.weight(1f).testTag("copy_upi_number_btn"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Number", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Button(
                        onClick = {
                            FileShareUtils.openUpiSupport(context, DEV_UPI_ID, "Soumajit Maity")
                        },
                        modifier = Modifier.fillMaxWidth().testTag("support_via_upi_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = GetGreen),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Support via UPI")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpMeDialog = false }) { Text("Close") }
            }
        )
    }

    pdfPendingDelete?.let { pdf ->
        ConfirmDestructiveDialog(
            title = "PDF মুছে ফেলবেন?",
            message = "\"${pdf.fileName}\" মুছে ফেলতে চান?",
            onDismiss = { pdfPendingDelete = null },
            onConfirm = { viewModel.deleteExportedPdf(pdf) }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SoftBlueSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun StorageStatRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (bold) NavyPrimary else TextSecondary
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = NavyPrimary
        )
    }
}

@Composable
private fun SocialActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 10.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
