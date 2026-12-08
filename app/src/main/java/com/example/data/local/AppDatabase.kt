package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.dao.AppSettingsDao
import com.example.data.local.dao.ExportedPdfDao
import com.example.data.local.dao.MarketExpenseDao
import com.example.data.local.dao.MealDao
import com.example.data.local.dao.MealPeriodDao
import com.example.data.local.dao.TeamMemberDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.AppSettings
import com.example.data.local.entity.ExportedPdf
import com.example.data.local.entity.MarketExpense
import com.example.data.local.entity.MealEntry
import com.example.data.local.entity.MealParticipant
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.TeamMember
import com.example.data.local.entity.UserProfile

@Database(
    entities = [
        UserProfile::class,
        TeamMember::class,
        MealPeriod::class,
        MarketExpense::class,
        MealEntry::class,
        MealParticipant::class,
        ExportedPdf::class,
        AppSettings::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun teamMemberDao(): TeamMemberDao
    abstract fun mealPeriodDao(): MealPeriodDao
    abstract fun marketExpenseDao(): MarketExpenseDao
    abstract fun mealDao(): MealDao
    abstract fun exportedPdfDao(): ExportedPdfDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        const val DB_NAME = "messer_hisab.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
