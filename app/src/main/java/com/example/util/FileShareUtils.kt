package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object FileShareUtils {

    private fun fileUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun viewPdf(context: Context, filePath: String) {
        val file = File(filePath)
        if (!file.exists()) {
            Toast.makeText(context, "PDF ফাইলটি পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = fileUri(context, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "PDF দেখুন"))
        }.onFailure {
            Toast.makeText(context, "PDF দেখার জন্য কোনো অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
        }
    }

    fun sharePdf(context: Context, filePath: String, title: String) {
        val file = File(filePath)
        if (!file.exists()) {
            Toast.makeText(context, "PDF ফাইলটি পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = fileUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "মেসের হিসাব - $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "PDF শেয়ার করুন"))
        }.onFailure {
            Toast.makeText(context, "শেয়ার করার অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareBackupFile(context: Context, jsonContent: String): File {
        val dir = File(context.filesDir, "backups")
        if (!dir.exists()) dir.mkdirs()
        val fileName = "MesserHisab_Backup_${System.currentTimeMillis()}.json"
        val file = File(dir, fileName)
        file.writeText(jsonContent)

        val uri = fileUri(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Messer Hisab Backup")
            putExtra(Intent.EXTRA_TEXT, "মেসের হিসাব (Messer Hisab) Data Backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Backup শেয়ার / সেভ করুন"))
        }.onFailure {
            Toast.makeText(context, "Backup সংরক্ষিত হয়েছে: ${file.name}", Toast.LENGTH_LONG).show()
        }
        return file
    }

    fun openExternalUrl(context: Context, url: String, fallbackError: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, fallbackError, Toast.LENGTH_SHORT).show()
        }
    }

    fun openWhatsApp(context: Context, phoneWithCountryCode: String) {
        openExternalUrl(
            context,
            "https://wa.me/$phoneWithCountryCode",
            "WhatsApp খোলা যায়নি"
        )
    }

    fun openUpiSupport(context: Context, upiId: String, payeeName: String) {
        val uri = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", upiId)
            .appendQueryParameter("pn", payeeName)
            .appendQueryParameter("tn", "Support Messer Hisab App")
            .appendQueryParameter("cu", "INR")
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri)
        runCatching {
            context.startActivity(Intent.createChooser(intent, "UPI অ্যাপ নির্বাচন করুন"))
        }.onFailure {
            Toast.makeText(context, "কোনো UPI অ্যাপ পাওয়া যায়নি। UPI ID কপি করে ব্যবহার করুন।", Toast.LENGTH_LONG).show()
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String, toastMessage: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }
}
