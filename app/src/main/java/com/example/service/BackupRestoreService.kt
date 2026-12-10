package com.example.service

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AppSettings
import com.example.data.local.entity.ExportedPdf
import com.example.data.local.entity.MarketExpense
import com.example.data.local.entity.MealEntry
import com.example.data.local.entity.MealEntryWithParticipants
import com.example.data.local.entity.MealParticipant
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.MealSession
import com.example.data.local.entity.TeamMember
import com.example.data.local.entity.UserProfile
import com.example.domain.FinancialCalculator
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

data class WebBackupSnapshot(
    val payloadMap: Map<String, Any>,
    val memberCount: Int,
    val periodCount: Int,
    val expenseCount: Int,
    val mealEntryCount: Int
)

data class BackupSummary(
    val memberCount: Int,
    val periodCount: Int,
    val expenseCount: Int,
    val mealEntryCount: Int,
    val exportedAt: Long
)

data class ParsedBackup(
    val summary: BackupSummary,
    val userProfile: UserProfile?,
    val appSettings: AppSettings?,
    val teamMembers: List<TeamMember>,
    val mealPeriods: List<MealPeriod>,
    val marketExpenses: List<MarketExpense>,
    val mealEntries: List<MealEntry>,
    val mealParticipants: List<MealParticipant>,
    val exportedPdfs: List<ExportedPdf>
)

sealed class BackupValidationResult {
    data class Valid(val backup: ParsedBackup) : BackupValidationResult()
    data class Invalid(val errorMessage: String) : BackupValidationResult()
}

class BackupRestoreService(private val db: AppDatabase) {

    companion object {
        const val APP_SIGNATURE = "MesserHisab"
        const val SCHEMA_VERSION = 1
    }

    suspend fun exportBackupJson(): String {
        val profile = db.userProfileDao().getProfileOnce()
        val settings = db.appSettingsDao().getSettingsOnce()
        val members = db.teamMemberDao().getAllMembersOnce()
        val periods = db.mealPeriodDao().getAllPeriodsOnce()
        val expenses = db.marketExpenseDao().getAllExpensesOnce()
        val mealEntries = db.mealDao().getAllMealEntriesOnce()
        val participants = db.mealDao().getAllMealParticipantsOnce()
        val pdfs = db.exportedPdfDao().getAllPdfsOnce()

        val root = JSONObject().apply {
            put("app", APP_SIGNATURE)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", System.currentTimeMillis())

            put("userProfile", profile?.let { p ->
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("mobileNumber", p.mobileNumber)
                    put("updatedAt", p.updatedAt)
                }
            } ?: JSONObject.NULL)

            put("appSettings", settings?.let { s ->
                JSONObject().apply {
                    put("id", s.id)
                    put("theme", s.theme)
                    put("currencySymbol", s.currencySymbol)
                    put("lastSelectedPeriodId", s.lastSelectedPeriodId ?: JSONObject.NULL)
                }
            } ?: JSONObject.NULL)

            put("teamMembers", JSONArray().apply {
                members.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("name", m.name)
                        put("initialBalance", m.initialBalance.toPlainString())
                        put("createdAt", m.createdAt)
                        put("isActive", m.isActive)
                    })
                }
            })

            put("mealPeriods", JSONArray().apply {
                periods.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("periodName", p.periodName)
                        put("startDate", p.startDate)
                        put("endDate", p.endDate)
                        put("createdAt", p.createdAt)
                    })
                }
            })

            put("marketExpenses", JSONArray().apply {
                expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("periodId", e.periodId)
                        put("description", e.description)
                        put("amount", e.amount.toPlainString())
                        put("paidByMemberId", e.paidByMemberId)
                        put("date", e.date)
                        put("notes", e.notes)
                        put("createdAt", e.createdAt)
                    })
                }
            })

            put("mealEntries", JSONArray().apply {
                mealEntries.forEach { me ->
                    put(JSONObject().apply {
                        put("id", me.id)
                        put("periodId", me.periodId)
                        put("date", me.date)
                        put("mealSession", me.mealSession.name)
                        put("createdAt", me.createdAt)
                    })
                }
            })

            put("mealParticipants", JSONArray().apply {
                participants.forEach { mp ->
                    put(JSONObject().apply {
                        put("id", mp.id)
                        put("mealEntryId", mp.mealEntryId)
                        put("memberId", mp.memberId)
                    })
                }
            })

            put("exportedPdfs", JSONArray().apply {
                pdfs.forEach { pdf ->
                    put(JSONObject().apply {
                        put("id", pdf.id)
                        put("periodId", pdf.periodId)
                        put("fileName", pdf.fileName)
                        put("filePath", pdf.filePath)
                        put("exportedAt", pdf.exportedAt)
                        put("includesMarketDetails", pdf.includesMarketDetails)
                    })
                }
            })
        }

        return root.toString(2)
    }

    /**
     * Collects the latest local database records plus computed period financial summaries
     * into a Firestore-safe native Map mirroring the exact MesserHisab JSON backup schema.
     * Does not alter the existing local Backup/Restore JSON format.
     */
    suspend fun buildWebBackupSnapshot(): WebBackupSnapshot {
        val members = db.teamMemberDao().getAllMembersOnce()
        val periods = db.mealPeriodDao().getAllPeriodsOnce()
        val expenses = db.marketExpenseDao().getAllExpensesOnce()
        val mealEntries = db.mealDao().getAllMealEntriesOnce()
        val participants = db.mealDao().getAllMealParticipantsOnce()

        val participantsByEntryId = participants.groupBy { it.mealEntryId }
        val mealsWithParticipants = mealEntries.map { entry ->
            MealEntryWithParticipants(
                entry = entry,
                participants = participantsByEntryId[entry.id].orEmpty()
            )
        }
        val expensesByPeriod = expenses.groupBy { it.periodId }
        val mealsByPeriod = mealsWithParticipants.groupBy { it.entry.periodId }

        val periodSummariesJson = JSONArray().apply {
            periods.forEach { period ->
                val summary = FinancialCalculator.calculatePeriodSummary(
                    period = period,
                    allMembers = members,
                    expenses = expensesByPeriod[period.id].orEmpty(),
                    meals = mealsByPeriod[period.id].orEmpty()
                )
                put(JSONObject().apply {
                    put("periodId", period.id)
                    put("periodName", period.periodName)
                    put("startDate", period.startDate)
                    put("endDate", period.endDate)
                    put("totalMembers", summary.totalMembers)
                    put("totalMeals", summary.totalMeals)
                    put("totalExpense", summary.totalExpense.toPlainString())
                    put("mealRate", summary.mealRateDisplay.toPlainString())
                    put("totalDeposits", summary.totalDeposits.toPlainString())
                    put("totalInitialBalances", summary.totalInitialBalances.toPlainString())
                    put("totalMealCost", summary.totalMealCostDisplay.toPlainString())
                    put("totalDueToPay", summary.totalDueToPay.toPlainString())
                    put("totalGetBack", summary.totalGetBack.toPlainString())
                    put("netBalance", summary.netBalanceDisplay.toPlainString())
                    put("memberBalances", JSONArray().apply {
                        summary.rows.forEach { row ->
                            put(JSONObject().apply {
                                put("memberId", row.member.id)
                                put("memberName", row.member.name)
                                put("isActive", row.member.isActive)
                                put("totalMeals", row.totalMeals)
                                put("lunchMeals", row.lunchMeals)
                                put("dinnerMeals", row.dinnerMeals)
                                put("initialBalance", row.initialBalance.toPlainString())
                                put("marketPayments", row.marketPayments.toPlainString())
                                put("totalDeposit", row.totalDeposit.toPlainString())
                                put("mealCost", row.displayMealCost.toPlainString())
                                put("due", row.displayDue.toPlainString())
                                put(
                                    "status",
                                    when {
                                        row.isGet -> "GET"
                                        row.isPay -> "PAY"
                                        else -> "SETTLED"
                                    }
                                )
                            })
                        }
                    })
                })
            }
        }

        val root = JSONObject(exportBackupJson()).apply {
            put("fileName", WebSyncRepository.FIXED_BACKUP_FILE_NAME)
            put("periodSummaries", periodSummariesJson)
        }

        return WebBackupSnapshot(
            payloadMap = jsonObjectToFirestoreMap(root),
            memberCount = members.size,
            periodCount = periods.size,
            expenseCount = expenses.size,
            mealEntryCount = mealEntries.size
        )
    }

    private fun jsonObjectToFirestoreMap(obj: JSONObject): Map<String, Any> {
        val map = LinkedHashMap<String, Any>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!obj.isNull(key)) {
                val converted = toFirestoreValue(obj.get(key))
                if (converted != null) {
                    map[key] = converted
                }
            }
        }
        return map
    }

    private fun jsonArrayToFirestoreList(arr: JSONArray): List<Any> {
        val list = ArrayList<Any>(arr.length())
        for (i in 0 until arr.length()) {
            if (!arr.isNull(i)) {
                val converted = toFirestoreValue(arr.get(i))
                if (converted != null) {
                    list.add(converted)
                }
            }
        }
        return list
    }

    private fun toFirestoreValue(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonObjectToFirestoreMap(value)
        is JSONArray -> jsonArrayToFirestoreList(value)
        is Int -> value.toLong()
        is Long, is Double, is Boolean, is String -> value
        is Number -> value.toDouble()
        else -> value.toString()
    }

    fun validateBackupJson(jsonString: String): BackupValidationResult {
        return try {
            val root = JSONObject(jsonString)
            if (root.optString("app") != APP_SIGNATURE) {
                return BackupValidationResult.Invalid("এটি বৈধ মেসের হিসাব (Messer Hisab) backup ফাইল নয়।")
            }
            val version = root.optInt("schemaVersion", -1)
            if (version !in 1..SCHEMA_VERSION) {
                return BackupValidationResult.Invalid("Backup ফাইলটির version সমর্থিত নয় (v$version)।")
            }

            val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

            val userProfile = if (!root.isNull("userProfile")) {
                val obj = root.getJSONObject("userProfile")
                UserProfile(
                    id = 1L,
                    name = obj.getString("name").trim().ifEmpty {
                        return BackupValidationResult.Invalid("Profile-এর নাম সঠিক নয়।")
                    },
                    mobileNumber = obj.getString("mobileNumber"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            } else null

            val appSettings = if (!root.isNull("appSettings")) {
                val obj = root.getJSONObject("appSettings")
                AppSettings(
                    id = 1L,
                    theme = obj.optString("theme", "LIGHT"),
                    currencySymbol = obj.optString("currencySymbol", "₹"),
                    lastSelectedPeriodId = if (obj.isNull("lastSelectedPeriodId")) null else obj.getLong("lastSelectedPeriodId")
                )
            } else null

            val membersArr = root.getJSONArray("teamMembers")
            val members = buildList {
                for (i in 0 until membersArr.length()) {
                    val o = membersArr.getJSONObject(i)
                    val balance = BigDecimal(o.getString("initialBalance"))
                    add(
                        TeamMember(
                            id = o.getLong("id"),
                            name = o.getString("name"),
                            initialBalance = balance,
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            isActive = o.optBoolean("isActive", true)
                        )
                    )
                }
            }
            val memberIds = members.map { it.id }.toSet()

            val periodsArr = root.getJSONArray("mealPeriods")
            val periods = buildList {
                for (i in 0 until periodsArr.length()) {
                    val o = periodsArr.getJSONObject(i)
                    val s = o.getLong("startDate")
                    val e = o.getLong("endDate")
                    if (s > e) return BackupValidationResult.Invalid("Backup-এ অবৈধ period তারিখ পাওয়া গেছে।")
                    add(
                        MealPeriod(
                            id = o.getLong("id"),
                            periodName = o.getString("periodName"),
                            startDate = s,
                            endDate = e,
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            val periodIds = periods.map { it.id }.toSet()

            val expensesArr = root.getJSONArray("marketExpenses")
            val expenses = buildList {
                for (i in 0 until expensesArr.length()) {
                    val o = expensesArr.getJSONObject(i)
                    val pId = o.getLong("periodId")
                    val mId = o.getLong("paidByMemberId")
                    if (pId !in periodIds || mId !in memberIds) {
                        return BackupValidationResult.Invalid("Backup-এ বাজার খরচের সম্পর্ক (foreign key) অসম্পূর্ণ।")
                    }
                    add(
                        MarketExpense(
                            id = o.getLong("id"),
                            periodId = pId,
                            description = o.getString("description"),
                            amount = BigDecimal(o.getString("amount")),
                            paidByMemberId = mId,
                            date = o.getLong("date"),
                            notes = o.optString("notes", ""),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val entriesArr = root.getJSONArray("mealEntries")
            val entries = buildList {
                for (i in 0 until entriesArr.length()) {
                    val o = entriesArr.getJSONObject(i)
                    val pId = o.getLong("periodId")
                    if (pId !in periodIds) {
                        return BackupValidationResult.Invalid("Backup-এ মিল এন্ট্রির period সম্পর্ক সঠিক নয়।")
                    }
                    add(
                        MealEntry(
                            id = o.getLong("id"),
                            periodId = pId,
                            date = o.getLong("date"),
                            mealSession = MealSession.valueOf(o.getString("mealSession")),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            val entryIds = entries.map { it.id }.toSet()

            val participantsArr = root.getJSONArray("mealParticipants")
            val participants = buildList {
                for (i in 0 until participantsArr.length()) {
                    val o = participantsArr.getJSONObject(i)
                    val eId = o.getLong("mealEntryId")
                    val mId = o.getLong("memberId")
                    if (eId !in entryIds || mId !in memberIds) {
                        return BackupValidationResult.Invalid("Backup-এ মিল সদস্যের সম্পর্ক সঠিক নয়।")
                    }
                    add(
                        MealParticipant(
                            id = o.getLong("id"),
                            mealEntryId = eId,
                            memberId = mId
                        )
                    )
                }
            }

            val pdfs = mutableListOf<ExportedPdf>()
            if (root.has("exportedPdfs") && !root.isNull("exportedPdfs")) {
                val pdfsArr = root.getJSONArray("exportedPdfs")
                for (i in 0 until pdfsArr.length()) {
                    val o = pdfsArr.getJSONObject(i)
                    val pId = o.getLong("periodId")
                    if (pId in periodIds) {
                        pdfs.add(
                            ExportedPdf(
                                id = o.getLong("id"),
                                periodId = pId,
                                fileName = o.getString("fileName"),
                                filePath = o.getString("filePath"),
                                exportedAt = o.optLong("exportedAt", System.currentTimeMillis()),
                                includesMarketDetails = o.optBoolean("includesMarketDetails", true)
                            )
                        )
                    }
                }
            }

            val parsed = ParsedBackup(
                summary = BackupSummary(
                    memberCount = members.size,
                    periodCount = periods.size,
                    expenseCount = expenses.size,
                    mealEntryCount = entries.size,
                    exportedAt = exportedAt
                ),
                userProfile = userProfile,
                appSettings = appSettings,
                teamMembers = members,
                mealPeriods = periods,
                marketExpenses = expenses,
                mealEntries = entries,
                mealParticipants = participants,
                exportedPdfs = pdfs
            )
            BackupValidationResult.Valid(parsed)
        } catch (e: Exception) {
            BackupValidationResult.Invalid("Backup ফাইলটি ত্রুটিপূর্ণ বা ভুল ফরম্যাটের: ${e.localizedMessage ?: "Invalid JSON"}")
        }
    }

    suspend fun restoreBackup(parsed: ParsedBackup) {
        db.withTransaction {
            // Delete children before parents to honor foreign key constraints
            db.mealDao().clearAllParticipants()
            db.mealDao().clearAllEntries()
            db.marketExpenseDao().clearAll()
            db.exportedPdfDao().clearAll()
            db.mealPeriodDao().clearAll()
            db.teamMemberDao().clearAll()
            db.userProfileDao().clearAll()
            db.appSettingsDao().clearAll()

            parsed.userProfile?.let { db.userProfileDao().upsertProfile(it) }
            parsed.appSettings?.let { db.appSettingsDao().upsertSettings(it) }
            if (parsed.teamMembers.isNotEmpty()) db.teamMemberDao().insertMembers(parsed.teamMembers)
            if (parsed.mealPeriods.isNotEmpty()) db.mealPeriodDao().insertPeriods(parsed.mealPeriods)
            if (parsed.marketExpenses.isNotEmpty()) db.marketExpenseDao().insertExpenses(parsed.marketExpenses)
            if (parsed.mealEntries.isNotEmpty()) db.mealDao().insertMealEntries(parsed.mealEntries)
            if (parsed.mealParticipants.isNotEmpty()) db.mealDao().insertParticipants(parsed.mealParticipants)
            if (parsed.exportedPdfs.isNotEmpty()) db.exportedPdfDao().insertPdfs(parsed.exportedPdfs)
        }
    }
}
