package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.MarketExpense
import com.example.data.local.entity.MealEntry
import com.example.data.local.entity.MealEntryWithParticipants
import com.example.data.local.entity.MealParticipant
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.MealSession
import com.example.data.local.entity.TeamMember
import com.example.data.repository.MessRepository
import com.example.data.repository.OperationResult
import com.example.domain.FinancialCalculator
import com.example.service.BackupRestoreService
import com.example.service.BackupValidationResult
import com.example.service.PdfExportService
import com.example.service.StorageManagerService
import com.example.util.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MesserHisabEndToEndTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: MessRepository
    private lateinit var backupService: BackupRestoreService
    private lateinit var pdfService: PdfExportService
    private lateinit var storageService: StorageManagerService

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = MessRepository(db)
        backupService = BackupRestoreService(db)
        pdfService = PdfExportService(context)
        storageService = StorageManagerService(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `reference meal bill summary calculations match exact paisa and sum to zero`() {
        val period = MealPeriod(
            id = 1L,
            periodName = "01 Dec – 24 Dec 2026",
            startDate = DateUtils.utcMidnight(2026, 11, 1),
            endDate = DateUtils.utcMidnight(2026, 11, 24)
        )
        val members = listOf(
            TeamMember(id = 1L, name = "Suraj", initialBalance = BigDecimal.ZERO),
            TeamMember(id = 2L, name = "Sutanu", initialBalance = BigDecimal.ZERO),
            TeamMember(id = 3L, name = "Soumajit", initialBalance = BigDecimal.ZERO),
            TeamMember(id = 4L, name = "Krishna", initialBalance = BigDecimal.ZERO),
            TeamMember(id = 5L, name = "Suman", initialBalance = BigDecimal.ZERO),
            TeamMember(id = 6L, name = "Pradip", initialBalance = BigDecimal.ZERO)
        )
        val expenses = listOf(
            MarketExpense(id = 1, periodId = 1, description = "বাজার Suraj", amount = BigDecimal("717"), paidByMemberId = 1, date = period.startDate),
            MarketExpense(id = 2, periodId = 1, description = "বাজার Sutanu", amount = BigDecimal("317"), paidByMemberId = 2, date = period.startDate),
            MarketExpense(id = 3, periodId = 1, description = "বাজার Soumajit", amount = BigDecimal("731"), paidByMemberId = 3, date = period.startDate),
            MarketExpense(id = 4, periodId = 1, description = "বাজার Krishna", amount = BigDecimal("419"), paidByMemberId = 4, date = period.startDate),
            MarketExpense(id = 5, periodId = 1, description = "বাজার Suman", amount = BigDecimal("190"), paidByMemberId = 5, date = period.startDate),
            MarketExpense(id = 6, periodId = 1, description = "বাজার Pradip", amount = BigDecimal("350"), paidByMemberId = 6, date = period.startDate)
        )
        val targetCounts = mapOf(1L to 13, 2L to 10, 3L to 17, 4L to 11, 5L to 8, 6L to 9)
        val meals = mutableListOf<MealEntryWithParticipants>()
        var entryId = 1L
        for (day in 1..17) {
            val d = DateUtils.utcMidnight(2026, 11, day)
            val eatingToday = targetCounts.filterValues { it >= day }.keys.toList()
            if (eatingToday.isNotEmpty()) {
                val entry = MealEntry(id = entryId, periodId = 1L, date = d, mealSession = MealSession.LUNCH)
                val parts = eatingToday.mapIndexed { idx, mId ->
                    MealParticipant(id = entryId * 100 + idx, mealEntryId = entryId, memberId = mId)
                }
                meals.add(MealEntryWithParticipants(entry, parts))
                entryId++
            }
        }

        val summary = FinancialCalculator.calculatePeriodSummary(period, members, expenses, meals)

        assertEquals(6, summary.totalMembers)
        assertEquals(68, summary.totalMeals)
        assertEquals(BigDecimal("2724.00"), summary.totalExpense)
        assertEquals(BigDecimal("40.06"), summary.mealRateDisplay)
        assertEquals(BigDecimal("0.00"), summary.netBalanceDisplay)

        val rowMap = summary.rows.associateBy { it.member.name }
        assertEquals(BigDecimal("520.76"), rowMap["Suraj"]!!.displayMealCost)
        assertEquals(BigDecimal("-196.24"), rowMap["Suraj"]!!.displayDue)
        assertTrue(rowMap["Suraj"]!!.isGet)

        assertEquals(BigDecimal("400.59"), rowMap["Sutanu"]!!.displayMealCost)
        assertEquals(BigDecimal("83.59"), rowMap["Sutanu"]!!.displayDue)
        assertTrue(rowMap["Sutanu"]!!.isPay)

        assertEquals(BigDecimal("681.00"), rowMap["Soumajit"]!!.displayMealCost)
        assertEquals(BigDecimal("-50.00"), rowMap["Soumajit"]!!.displayDue)

        assertEquals(BigDecimal("440.65"), rowMap["Krishna"]!!.displayMealCost)
        assertEquals(BigDecimal("21.65"), rowMap["Krishna"]!!.displayDue)

        assertEquals(BigDecimal("320.47"), rowMap["Suman"]!!.displayMealCost)
        assertEquals(BigDecimal("130.47"), rowMap["Suman"]!!.displayDue)

        assertEquals(BigDecimal("360.53"), rowMap["Pradip"]!!.displayMealCost)
        assertEquals(BigDecimal("10.53"), rowMap["Pradip"]!!.displayDue)
    }

    @Test
    fun `zero meals calculation does not divide by zero and initial balances work`() {
        val period = MealPeriod(
            id = 1L,
            periodName = "Empty Meals",
            startDate = DateUtils.utcMidnight(2026, 11, 1),
            endDate = DateUtils.utcMidnight(2026, 11, 15)
        )
        val members = listOf(
            TeamMember(id = 1L, name = "A", initialBalance = BigDecimal("100")),
            TeamMember(id = 2L, name = "B", initialBalance = BigDecimal("-100"))
        )
        val summary = FinancialCalculator.calculatePeriodSummary(period, members, emptyList(), emptyList())
        assertEquals(0, summary.totalMeals)
        assertEquals(BigDecimal("0.00"), summary.mealRateDisplay)
        assertEquals(BigDecimal("-100.00"), summary.rows[0].displayDue) // gets 100
        assertEquals(BigDecimal("100.00"), summary.rows[1].displayDue)  // pays 100
        assertEquals(BigDecimal("0.00"), summary.netBalanceDisplay)
    }

    @Test
    fun `full workflow database periods expenses meals edit delete pdf backup restore and cache`() = runTest {
        // 1. Profile
        assertTrue(repo.saveUserProfile("Soumajit Maity", "7585081578") is OperationResult.Success)

        // 2. Create 6 members with positive, zero, and negative initial balances
        val addRes = repo.addMembers(
            listOf(
                "Suraj" to BigDecimal("100"),
                "Sutanu" to BigDecimal("-100"),
                "Soumajit" to BigDecimal.ZERO,
                "Krishna" to BigDecimal("50"),
                "Suman" to BigDecimal("-50"),
                "Pradip" to BigDecimal.ZERO
            )
        )
        assertTrue(addRes is OperationResult.Success)
        val memberIds = (addRes as OperationResult.Success).data
        assertEquals(6, memberIds.size)

        // 3. Create period & test overlap rejection + next period suggestion
        val dec1 = DateUtils.utcMidnight(2026, 11, 1)
        val dec24 = DateUtils.utcMidnight(2026, 11, 24)
        val p1Res = repo.createPeriod("01 Dec – 24 Dec 2026", dec1, dec24)
        assertTrue(p1Res is OperationResult.Success)
        val periodId = (p1Res as OperationResult.Success).data

        // Overlap must fail
        val overlapRes = repo.createPeriod("Overlap", DateUtils.utcMidnight(2026, 11, 10), DateUtils.utcMidnight(2026, 11, 28))
        assertTrue(overlapRes is OperationResult.Error)

        // Next suggested start date should be Dec 25
        val suggested = repo.suggestNextPeriodDates()
        assertEquals(DateUtils.utcMidnight(2026, 11, 25), suggested.first)

        // 4. Add expenses, edit one, delete one
        val exp1 = (repo.saveMarketExpense(0L, periodId, "চাল", BigDecimal("500"), memberIds[0], dec1, "5kg") as OperationResult.Success).data
        val exp2 = (repo.saveMarketExpense(0L, periodId, "মাছ + সবজি", BigDecimal("300"), memberIds[2], dec1, "") as OperationResult.Success).data
        repo.saveMarketExpense(exp1, periodId, "চাল + ডাল", BigDecimal("600"), memberIds[0], dec1, "edited")

        var expenses = repo.observeExpensesForPeriod(periodId).first()
        assertEquals(2, expenses.size)
        assertEquals(BigDecimal("600"), expenses.first { it.id == exp1 }.amount)

        repo.deleteMarketExpense(expenses.first { it.id == exp2 })
        expenses = repo.observeExpensesForPeriod(periodId).first()
        assertEquals(1, expenses.size)

        // 5. Add Lunch & Dinner meals and edit same date without creating duplicates
        assertTrue(repo.saveDailyMeals(periodId, dec1, memberIds, memberIds.take(4)) is OperationResult.Success)
        assertTrue(repo.saveDailyMeals(periodId, dec1, memberIds.take(3), memberIds.take(3)) is OperationResult.Success)
        val meals = repo.observeMealsForPeriod(periodId).first()
        assertEquals(2, meals.size) // Exactly 1 LUNCH + 1 DINNER entry, no duplicates
        assertEquals(6, meals.sumOf { it.participants.size }) // 3 lunch + 3 dinner

        // 6. Member with history should be deactivated (protected), not hard deleted
        val memberWithHistory = repo.getAllMembersOnce().first { it.id == memberIds[0] }
        val hist = repo.checkMemberHistory(memberWithHistory.id)
        assertTrue(hist.hasHistory)
        repo.deleteOrDeactivateMember(memberWithHistory)
        val afterDeactivate = repo.getAllMembersOnce().first { it.id == memberIds[0] }
        assertFalse(afterDeactivate.isActive)
        // Historical expense still intact!
        assertEquals(1, repo.observeExpensesForPeriod(periodId).first().size)

        // 7. Exported PDF management (Option A & Option B) + storage + deletion
        val pdfDir = pdfService.getPdfDirectory()
        val pdfDetailedFile = File(pdfDir, "MesserHisab_detailed_test.pdf").apply { writeBytes("%PDF-1.4\n%detailed".toByteArray()) }
        val pdfSimpleFile = File(pdfDir, "MesserHisab_summary_test.pdf").apply { writeBytes("%PDF-1.4\n%summary".toByteArray()) }

        val pdfDetailed = com.example.data.local.entity.ExportedPdf(
            periodId = periodId,
            fileName = pdfDetailedFile.name,
            filePath = pdfDetailedFile.absolutePath,
            includesMarketDetails = true
        )
        val pdfSimple = com.example.data.local.entity.ExportedPdf(
            periodId = periodId,
            fileName = pdfSimpleFile.name,
            filePath = pdfSimpleFile.absolutePath,
            includesMarketDetails = false
        )
        val detailedId = repo.recordExportedPdf(pdfDetailed)
        val simpleId = repo.recordExportedPdf(pdfSimple)
        assertEquals(2, repo.observePdfsForPeriod(periodId).first().size)

        // Delete one PDF and confirm both DB record and file are deleted
        repo.deleteExportedPdf(pdfDetailed.copy(id = detailedId))
        assertFalse(pdfDetailedFile.exists())
        assertEquals(1, repo.observePdfsForPeriod(periodId).first().size)

        // 8. Backup JSON, validate invalid JSON rejection, wipe DB, and Restore
        val backupJson = backupService.exportBackupJson()
        assertTrue(backupService.validateBackupJson("{invalid json") is BackupValidationResult.Invalid)
        assertTrue(backupService.validateBackupJson("{\"app\":\"WrongApp\"}") is BackupValidationResult.Invalid)

        val validResult = backupService.validateBackupJson(backupJson)
        assertTrue(validResult is BackupValidationResult.Valid)
        val parsed = (validResult as BackupValidationResult.Valid).backup
        assertEquals(6, parsed.summary.memberCount)
        assertEquals(1, parsed.summary.periodCount)
        assertEquals(1, parsed.summary.expenseCount)
        assertEquals(2, parsed.summary.mealEntryCount)

        // Wipe DB then restore
        db.clearAllTables()
        assertEquals(0, repo.getAllMembersOnce().size)

        backupService.restoreBackup(parsed)
        assertNotNull(repo.userProfile.first())
        assertEquals("Soumajit Maity", repo.userProfile.first()!!.name)
        assertEquals(6, repo.getAllMembersOnce().size)
        assertEquals(1, repo.allPeriods.first().size)
        assertEquals(1, repo.observeExpensesForPeriod(periodId).first().size)
        assertEquals(2, repo.observeMealsForPeriod(periodId).first().size)
        assertEquals(1, repo.observePdfsForPeriod(periodId).first().size)

        // 9. Safe cache clearing preserves exported PDFs & DB
        val tempFile = File(context.cacheDir, "dummy_temp.tmp").apply { writeText("temp cache data") }
        assertTrue(tempFile.exists())
        val statsBefore = storageService.calculateStorageStats()
        assertTrue(statsBefore.pdfStorageBytes > 0L)
        assertTrue(statsBefore.cacheBytes > 0L)
        storageService.clearSafeCache()
        assertFalse(tempFile.exists())
        assertTrue(pdfSimpleFile.exists()) // Exported PDF untouched!
        repo.deleteExportedPdf(pdfSimple.copy(id = simpleId))
    }
}
