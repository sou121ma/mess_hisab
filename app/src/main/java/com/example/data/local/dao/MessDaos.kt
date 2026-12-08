package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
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
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfile)

    @Query("DELETE FROM user_profile")
    suspend fun clearAll()
}

@Dao
interface TeamMemberDao {
    @Query("SELECT * FROM team_members ORDER BY isActive DESC, createdAt ASC, id ASC")
    fun observeAllMembers(): Flow<List<TeamMember>>

    @Query("SELECT * FROM team_members WHERE isActive = 1 ORDER BY createdAt ASC, id ASC")
    fun observeActiveMembers(): Flow<List<TeamMember>>

    @Query("SELECT * FROM team_members ORDER BY id ASC")
    suspend fun getAllMembersOnce(): List<TeamMember>

    @Query("SELECT * FROM team_members WHERE id = :id")
    suspend fun getMemberById(id: Long): TeamMember?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: TeamMember): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<TeamMember>): List<Long>

    @Update
    suspend fun updateMember(member: TeamMember)

    @Delete
    suspend fun deleteMember(member: TeamMember)

    @Query("SELECT COUNT(*) FROM market_expenses WHERE paidByMemberId = :memberId")
    suspend fun countExpensesForMember(memberId: Long): Int

    @Query("SELECT COUNT(*) FROM meal_participants WHERE memberId = :memberId")
    suspend fun countMealParticipationsForMember(memberId: Long): Int

    @Query("DELETE FROM team_members")
    suspend fun clearAll()
}

@Dao
interface MealPeriodDao {
    @Query("SELECT * FROM meal_periods ORDER BY startDate DESC, id DESC")
    fun observeAllPeriods(): Flow<List<MealPeriod>>

    @Query("SELECT * FROM meal_periods WHERE id = :periodId")
    fun observePeriodById(periodId: Long): Flow<MealPeriod?>

    @Query("SELECT * FROM meal_periods ORDER BY startDate DESC, id DESC")
    suspend fun getAllPeriodsOnce(): List<MealPeriod>

    @Query("SELECT * FROM meal_periods WHERE id = :periodId")
    suspend fun getPeriodById(periodId: Long): MealPeriod?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPeriod(period: MealPeriod): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeriods(periods: List<MealPeriod>)

    @Update
    suspend fun updatePeriod(period: MealPeriod)

    @Delete
    suspend fun deletePeriod(period: MealPeriod)

    @Query("DELETE FROM meal_periods")
    suspend fun clearAll()
}

@Dao
interface MarketExpenseDao {
    @Query("SELECT * FROM market_expenses WHERE periodId = :periodId ORDER BY date DESC, id DESC")
    fun observeExpensesForPeriod(periodId: Long): Flow<List<MarketExpense>>

    @Query("SELECT * FROM market_expenses ORDER BY date DESC, id DESC")
    fun observeAllExpenses(): Flow<List<MarketExpense>>

    @Query("SELECT * FROM market_expenses ORDER BY id ASC")
    suspend fun getAllExpensesOnce(): List<MarketExpense>

    @Query("SELECT * FROM market_expenses WHERE periodId = :periodId ORDER BY date ASC, id ASC")
    suspend fun getExpensesForPeriodOnce(periodId: Long): List<MarketExpense>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: MarketExpense): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<MarketExpense>)

    @Update
    suspend fun updateExpense(expense: MarketExpense)

    @Delete
    suspend fun deleteExpense(expense: MarketExpense)

    @Query("DELETE FROM market_expenses")
    suspend fun clearAll()
}

@Dao
interface MealDao {
    @Transaction
    @Query("SELECT * FROM meal_entries WHERE periodId = :periodId ORDER BY date DESC, mealSession ASC")
    fun observeMealsForPeriod(periodId: Long): Flow<List<MealEntryWithParticipants>>

    @Transaction
    @Query("SELECT * FROM meal_entries ORDER BY date DESC, mealSession ASC")
    fun observeAllMeals(): Flow<List<MealEntryWithParticipants>>

    @Query("SELECT * FROM meal_entries ORDER BY id ASC")
    suspend fun getAllMealEntriesOnce(): List<MealEntry>

    @Query("SELECT * FROM meal_participants ORDER BY id ASC")
    suspend fun getAllMealParticipantsOnce(): List<MealParticipant>

    @Transaction
    @Query("SELECT * FROM meal_entries WHERE periodId = :periodId ORDER BY date ASC, mealSession ASC")
    suspend fun getMealsForPeriodOnce(periodId: Long): List<MealEntryWithParticipants>

    @Query("SELECT * FROM meal_entries WHERE periodId = :periodId AND date = :date AND mealSession = :session LIMIT 1")
    suspend fun findMealEntry(periodId: Long, date: Long, session: MealSession): MealEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealEntry(entry: MealEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealEntries(entries: List<MealEntry>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipants(participants: List<MealParticipant>)

    @Query("DELETE FROM meal_participants WHERE mealEntryId = :mealEntryId")
    suspend fun deleteParticipantsForEntry(mealEntryId: Long)

    @Delete
    suspend fun deleteMealEntry(entry: MealEntry)

    @Query("DELETE FROM meal_participants")
    suspend fun clearAllParticipants()

    @Query("DELETE FROM meal_entries")
    suspend fun clearAllEntries()

    @Transaction
    suspend fun upsertMealWithParticipants(
        periodId: Long,
        date: Long,
        session: MealSession,
        memberIds: List<Long>
    ): Long {
        val existing = findMealEntry(periodId, date, session)
        val entryId = if (existing != null) {
            deleteParticipantsForEntry(existing.id)
            existing.id
        } else {
            insertMealEntry(MealEntry(periodId = periodId, date = date, mealSession = session))
        }
        val uniqueIds = memberIds.distinct()
        if (uniqueIds.isNotEmpty()) {
            insertParticipants(uniqueIds.map { MealParticipant(mealEntryId = entryId, memberId = it) })
        }
        return entryId
    }
}

@Dao
interface ExportedPdfDao {
    @Query("SELECT * FROM exported_pdfs ORDER BY exportedAt DESC")
    fun observeAllPdfs(): Flow<List<ExportedPdf>>

    @Query("SELECT * FROM exported_pdfs WHERE periodId = :periodId ORDER BY exportedAt DESC")
    fun observePdfsForPeriod(periodId: Long): Flow<List<ExportedPdf>>

    @Query("SELECT * FROM exported_pdfs ORDER BY id ASC")
    suspend fun getAllPdfsOnce(): List<ExportedPdf>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPdf(pdf: ExportedPdf): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPdfs(pdfs: List<ExportedPdf>)

    @Delete
    suspend fun deletePdf(pdf: ExportedPdf)

    @Query("DELETE FROM exported_pdfs")
    suspend fun clearAll()
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettings?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettingsOnce(): AppSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettings)

    @Query("DELETE FROM app_settings")
    suspend fun clearAll()
}
