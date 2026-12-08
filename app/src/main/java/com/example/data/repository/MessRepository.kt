package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AppSettings
import com.example.data.local.entity.ExportedPdf
import com.example.data.local.entity.MarketExpense
import com.example.data.local.entity.MealEntryWithParticipants
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.MealSession
import com.example.data.local.entity.TeamMember
import com.example.data.local.entity.UserProfile
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.math.BigDecimal

sealed class OperationResult<out T> {
    data class Success<T>(val data: T) : OperationResult<T>()
    data class Error(val message: String) : OperationResult<Nothing>()
}

data class MemberHistoryCheck(
    val expenseCount: Int,
    val mealCount: Int
) {
    val hasHistory: Boolean get() = expenseCount > 0 || mealCount > 0
}

class MessRepository(private val db: AppDatabase) {
    private val profileDao = db.userProfileDao()
    private val memberDao = db.teamMemberDao()
    private val periodDao = db.mealPeriodDao()
    private val expenseDao = db.marketExpenseDao()
    private val mealDao = db.mealDao()
    private val pdfDao = db.exportedPdfDao()
    private val settingsDao = db.appSettingsDao()

    val userProfile: Flow<UserProfile?> = profileDao.observeProfile()
    val allMembers: Flow<List<TeamMember>> = memberDao.observeAllMembers()
    val activeMembers: Flow<List<TeamMember>> = memberDao.observeActiveMembers()
    val allPeriods: Flow<List<MealPeriod>> = periodDao.observeAllPeriods()
    val allExpenses: Flow<List<MarketExpense>> = expenseDao.observeAllExpenses()
    val allMeals: Flow<List<MealEntryWithParticipants>> = mealDao.observeAllMeals()
    val allExportedPdfs: Flow<List<ExportedPdf>> = pdfDao.observeAllPdfs()
    val appSettings: Flow<AppSettings?> = settingsDao.observeSettings()

    fun observePeriod(periodId: Long): Flow<MealPeriod?> = periodDao.observePeriodById(periodId)
    fun observeExpensesForPeriod(periodId: Long): Flow<List<MarketExpense>> = expenseDao.observeExpensesForPeriod(periodId)
    fun observeMealsForPeriod(periodId: Long): Flow<List<MealEntryWithParticipants>> = mealDao.observeMealsForPeriod(periodId)
    fun observePdfsForPeriod(periodId: Long): Flow<List<ExportedPdf>> = pdfDao.observePdfsForPeriod(periodId)

    suspend fun saveUserProfile(name: String, mobileNumber: String): OperationResult<Unit> {
        val trimmedName = name.trim()
        val trimmedMobile = mobileNumber.trim()
        if (trimmedName.isEmpty()) return OperationResult.Error("অনুগ্রহ করে আপনার নাম লিখুন")
        if (trimmedMobile.length < 10) return OperationResult.Error("সঠিক মোবাইল নম্বর লিখুন")
        profileDao.upsertProfile(UserProfile(id = 1L, name = trimmedName, mobileNumber = trimmedMobile))
        return OperationResult.Success(Unit)
    }

    suspend fun setSelectedPeriodId(periodId: Long?) {
        val current = settingsDao.getSettingsOnce() ?: AppSettings()
        settingsDao.upsertSettings(current.copy(lastSelectedPeriodId = periodId))
    }

    suspend fun addMembers(members: List<Pair<String, BigDecimal>>): OperationResult<List<Long>> {
        val valid = members.mapNotNull { (rawName, balance) ->
            val trimmed = rawName.trim()
            if (trimmed.isEmpty()) null else TeamMember(name = trimmed, initialBalance = balance)
        }
        if (valid.isEmpty()) return OperationResult.Error("কমপক্ষে একজন সদস্যের নাম লিখুন")
        val ids = memberDao.insertMembers(valid)
        return OperationResult.Success(ids)
    }

    suspend fun updateMember(member: TeamMember): OperationResult<Unit> {
        val trimmed = member.name.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("সদস্যের নাম খালি রাখা যাবে না")
        memberDao.updateMember(member.copy(name = trimmed))
        return OperationResult.Success(Unit)
    }

    suspend fun checkMemberHistory(memberId: Long): MemberHistoryCheck {
        return MemberHistoryCheck(
            expenseCount = memberDao.countExpensesForMember(memberId),
            mealCount = memberDao.countMealParticipationsForMember(memberId)
        )
    }

    suspend fun deleteOrDeactivateMember(member: TeamMember, forceDeactivateOnly: Boolean = false): OperationResult<String> {
        val history = checkMemberHistory(member.id)
        return if (history.hasHistory || forceDeactivateOnly) {
            memberDao.updateMember(member.copy(isActive = false))
            OperationResult.Success("${member.name} কে নিষ্ক্রিয় (Deactivate) করা হয়েছে যাতে পুরোনো হিসাব সুরক্ষিত থাকে।")
        } else {
            memberDao.deleteMember(member)
            OperationResult.Success("${member.name} কে মুছে ফেলা হয়েছে।")
        }
    }

    suspend fun reactivateMember(member: TeamMember) {
        memberDao.updateMember(member.copy(isActive = true))
    }

    suspend fun suggestNextPeriodDates(): Pair<Long, Long> {
        val existing = periodDao.getAllPeriodsOnce()
        return if (existing.isEmpty()) {
            DateUtils.firstDayOfCurrentMonthUtc() to DateUtils.lastDayOfCurrentMonthUtc()
        } else {
            val maxEnd = existing.maxOf { it.endDate }
            val nextStart = DateUtils.addDays(maxEnd, 1)
            val suggestedEnd = DateUtils.endOfMonthFor(nextStart)
            val finalEnd = if (suggestedEnd < nextStart) DateUtils.addDays(nextStart, 29) else suggestedEnd
            nextStart to finalEnd
        }
    }

    suspend fun createPeriod(periodName: String, startDateUtc: Long, endDateUtc: Long): OperationResult<Long> {
        val s = DateUtils.normalizeToUtcMidnight(startDateUtc)
        val e = DateUtils.normalizeToUtcMidnight(endDateUtc)
        val validationError = validatePeriodDates(s, e, excludePeriodId = null)
        if (validationError != null) return OperationResult.Error(validationError)

        val finalName = periodName.trim().ifEmpty { DateUtils.formatPeriodRange(s, e) }
        val id = periodDao.insertPeriod(
            MealPeriod(periodName = finalName, startDate = s, endDate = e)
        )
        setSelectedPeriodId(id)
        return OperationResult.Success(id)
    }

    suspend fun updatePeriod(period: MealPeriod): OperationResult<Unit> {
        val s = DateUtils.normalizeToUtcMidnight(period.startDate)
        val e = DateUtils.normalizeToUtcMidnight(period.endDate)
        val validationError = validatePeriodDates(s, e, excludePeriodId = period.id)
        if (validationError != null) return OperationResult.Error(validationError)

        val finalName = period.periodName.trim().ifEmpty { DateUtils.formatPeriodRange(s, e) }
        periodDao.updatePeriod(period.copy(periodName = finalName, startDate = s, endDate = e))
        return OperationResult.Success(Unit)
    }

    suspend fun deletePeriod(period: MealPeriod) {
        val pdfs = pdfDao.getAllPdfsOnce().filter { it.periodId == period.id }
        pdfs.forEach { pdf -> runCatching { File(pdf.filePath).delete() } }
        periodDao.deletePeriod(period)
    }

    private suspend fun validatePeriodDates(startUtc: Long, endUtc: Long, excludePeriodId: Long?): String? {
        if (startUtc > endUtc) {
            return "শুরুর তারিখ শেষের তারিখের পরে হতে পারে না (Invalid date range)"
        }
        val existing = periodDao.getAllPeriodsOnce().filter { it.id != excludePeriodId }
        for (p in existing) {
            if (p.startDate == startUtc && p.endDate == endUtc) {
                return "এই তারিখ রেঞ্জের period আগে থেকেই আছে (${p.periodName})"
            }
            if (DateUtils.rangesOverlap(startUtc, endUtc, p.startDate, p.endDate)) {
                return "তারিখটি অন্য period-এর সাথে ওভারল্যাপ করছে: ${p.periodName} (${DateUtils.formatPeriodRange(p.startDate, p.endDate)})"
            }
        }
        return null
    }

    suspend fun saveMarketExpense(
        expenseId: Long = 0L,
        periodId: Long,
        description: String,
        amount: BigDecimal,
        paidByMemberId: Long,
        dateUtc: Long,
        notes: String
    ): OperationResult<Long> {
        val trimmedDesc = description.trim()
        if (trimmedDesc.isEmpty()) return OperationResult.Error("বাজারের নাম / বিবরণ লিখুন")
        if (amount <= BigDecimal.ZERO) return OperationResult.Error("টাকার পরিমাণ ০-এর বেশি হতে হবে")

        val normalizedDate = DateUtils.normalizeToUtcMidnight(dateUtc)
        val expense = MarketExpense(
            id = expenseId,
            periodId = periodId,
            description = trimmedDesc,
            amount = amount,
            paidByMemberId = paidByMemberId,
            date = normalizedDate,
            notes = notes.trim()
        )
        return if (expenseId == 0L) {
            OperationResult.Success(expenseDao.insertExpense(expense))
        } else {
            expenseDao.updateExpense(expense)
            OperationResult.Success(expenseId)
        }
    }

    suspend fun deleteMarketExpense(expense: MarketExpense) {
        expenseDao.deleteExpense(expense)
    }

    suspend fun saveDailyMeals(
        periodId: Long,
        dateUtc: Long,
        lunchMemberIds: List<Long>,
        dinnerMemberIds: List<Long>
    ): OperationResult<Unit> {
        val normalizedDate = DateUtils.normalizeToUtcMidnight(dateUtc)
        if (lunchMemberIds.isEmpty() && dinnerMemberIds.isEmpty()) {
            return OperationResult.Error("দুপুর বা রাতের মিলের জন্য কমপক্ষে একজন সদস্য নির্বাচন করুন")
        }
        db.withTransaction {
            val existingLunch = mealDao.findMealEntry(periodId, normalizedDate, MealSession.LUNCH)
            if (lunchMemberIds.isNotEmpty()) {
                mealDao.upsertMealWithParticipants(periodId, normalizedDate, MealSession.LUNCH, lunchMemberIds)
            } else if (existingLunch != null) {
                mealDao.deleteMealEntry(existingLunch)
            }

            val existingDinner = mealDao.findMealEntry(periodId, normalizedDate, MealSession.DINNER)
            if (dinnerMemberIds.isNotEmpty()) {
                mealDao.upsertMealWithParticipants(periodId, normalizedDate, MealSession.DINNER, dinnerMemberIds)
            } else if (existingDinner != null) {
                mealDao.deleteMealEntry(existingDinner)
            }
        }
        return OperationResult.Success(Unit)
    }

    suspend fun deleteMealEntry(entryWithParticipants: MealEntryWithParticipants) {
        mealDao.deleteMealEntry(entryWithParticipants.entry)
    }

    suspend fun deleteMealsForDate(periodId: Long, dateUtc: Long) {
        val normalized = DateUtils.normalizeToUtcMidnight(dateUtc)
        db.withTransaction {
            mealDao.findMealEntry(periodId, normalized, MealSession.LUNCH)?.let { mealDao.deleteMealEntry(it) }
            mealDao.findMealEntry(periodId, normalized, MealSession.DINNER)?.let { mealDao.deleteMealEntry(it) }
        }
    }

    suspend fun recordExportedPdf(pdf: ExportedPdf): Long = pdfDao.insertPdf(pdf)

    suspend fun deleteExportedPdf(pdf: ExportedPdf) {
        runCatching { File(pdf.filePath).delete() }
        pdfDao.deletePdf(pdf)
    }

    suspend fun getPeriodSnapshot(periodId: Long): Triple<MealPeriod?, List<MarketExpense>, List<MealEntryWithParticipants>> {
        val period = periodDao.getPeriodById(periodId)
        val expenses = expenseDao.getExpensesForPeriodOnce(periodId)
        val meals = mealDao.getMealsForPeriodOnce(periodId)
        return Triple(period, expenses, meals)
    }

    suspend fun getAllMembersOnce(): List<TeamMember> = memberDao.getAllMembersOnce()
}
