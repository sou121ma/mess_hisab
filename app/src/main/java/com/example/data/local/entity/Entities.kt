package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.math.BigDecimal

enum class MealSession(val labelBn: String, val labelEn: String) {
    LUNCH("দুপুর", "Lunch"),
    DINNER("রাত", "Dinner");

    val displayLabel: String get() = "$labelEn / $labelBn"
}

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Long = 1L,
    val name: String,
    val mobileNumber: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "team_members")
data class TeamMember(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val initialBalance: BigDecimal = BigDecimal.ZERO,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

@Entity(
    tableName = "meal_periods",
    indices = [Index(value = ["startDate", "endDate"], unique = true)]
)
data class MealPeriod(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val periodName: String,
    val startDate: Long,
    val endDate: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "market_expenses",
    foreignKeys = [
        ForeignKey(
            entity = MealPeriod::class,
            parentColumns = ["id"],
            childColumns = ["periodId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TeamMember::class,
            parentColumns = ["id"],
            childColumns = ["paidByMemberId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["periodId"]),
        Index(value = ["paidByMemberId"]),
        Index(value = ["date"])
    ]
)
data class MarketExpense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val periodId: Long,
    val description: String,
    val amount: BigDecimal,
    val paidByMemberId: Long,
    val date: Long,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meal_entries",
    foreignKeys = [
        ForeignKey(
            entity = MealPeriod::class,
            parentColumns = ["id"],
            childColumns = ["periodId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["periodId"]),
        Index(value = ["periodId", "date", "mealSession"], unique = true)
    ]
)
data class MealEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val periodId: Long,
    val date: Long,
    val mealSession: MealSession,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meal_participants",
    foreignKeys = [
        ForeignKey(
            entity = MealEntry::class,
            parentColumns = ["id"],
            childColumns = ["mealEntryId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TeamMember::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["mealEntryId"]),
        Index(value = ["memberId"]),
        Index(value = ["mealEntryId", "memberId"], unique = true)
    ]
)
data class MealParticipant(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mealEntryId: Long,
    val memberId: Long
)

data class MealEntryWithParticipants(
    @Embedded val entry: MealEntry,
    @Relation(
        parentColumn = "id",
        entityColumn = "mealEntryId"
    )
    val participants: List<MealParticipant>
)

@Entity(
    tableName = "exported_pdfs",
    foreignKeys = [
        ForeignKey(
            entity = MealPeriod::class,
            parentColumns = ["id"],
            childColumns = ["periodId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["periodId"])]
)
data class ExportedPdf(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val periodId: Long,
    val fileName: String,
    val filePath: String,
    val exportedAt: Long = System.currentTimeMillis(),
    val includesMarketDetails: Boolean = true
)

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Long = 1L,
    val theme: String = "LIGHT",
    val currencySymbol: String = "₹",
    val lastSelectedPeriodId: Long? = null
)
