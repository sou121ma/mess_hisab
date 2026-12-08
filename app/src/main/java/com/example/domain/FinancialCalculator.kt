package com.example.domain

import com.example.data.local.entity.MarketExpense
import com.example.data.local.entity.MealEntryWithParticipants
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.MealSession
import com.example.data.local.entity.TeamMember
import java.math.BigDecimal
import java.math.RoundingMode

data class MemberFinancialRow(
    val member: TeamMember,
    val totalMeals: Int,
    val lunchMeals: Int,
    val dinnerMeals: Int,
    val initialBalance: BigDecimal,
    val marketPayments: BigDecimal,
    val totalDeposit: BigDecimal,
    val exactMealCost: BigDecimal,
    val displayMealCost: BigDecimal,
    /**
     * Due = Meal Cost - Total Deposit.
     * Negative => Member will GET money back (Green).
     * Positive => Member needs to PAY money (Red).
     * Zero => Settled (Neutral).
     */
    val exactDue: BigDecimal,
    val displayDue: BigDecimal,
    val memberExpenses: List<MarketExpense>
) {
    val isGet: Boolean get() = displayDue < BigDecimal.ZERO
    val isPay: Boolean get() = displayDue > BigDecimal.ZERO
    val isSettled: Boolean get() = displayDue.compareTo(BigDecimal.ZERO) == 0
}

data class PeriodFinancialSummary(
    val period: MealPeriod?,
    val totalMembers: Int,
    val totalMeals: Int,
    val totalExpense: BigDecimal,
    val mealRateExact: BigDecimal,
    val mealRateDisplay: BigDecimal,
    val totalDeposits: BigDecimal,
    val totalInitialBalances: BigDecimal,
    val totalMealCostDisplay: BigDecimal,
    val totalDueToPay: BigDecimal,
    val totalGetBack: BigDecimal,
    val netBalanceDisplay: BigDecimal,
    val roundingDifference: BigDecimal,
    val rows: List<MemberFinancialRow>
)

object FinancialCalculator {
    private const val INTERNAL_SCALE = 10

    fun calculatePeriodSummary(
        period: MealPeriod?,
        allMembers: List<TeamMember>,
        expenses: List<MarketExpense>,
        meals: List<MealEntryWithParticipants>
    ): PeriodFinancialSummary {
        val expenseMemberIds = expenses.map { it.paidByMemberId }.toSet()
        val mealMemberIds = meals.flatMap { entry -> entry.participants.map { it.memberId } }.toSet()

        // Include all active members plus any deactivated members who have historical records in this period
        val relevantMembers = allMembers.filter { member ->
            member.isActive || member.id in expenseMemberIds || member.id in mealMemberIds
        }

        val totalExpense = expenses.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
        val totalMeals = meals.sumOf { it.participants.size }

        val mealRateExact = if (totalMeals > 0) {
            totalExpense.divide(BigDecimal(totalMeals), INTERNAL_SCALE, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
        val mealRateDisplay = mealRateExact.setScale(2, RoundingMode.HALF_UP)

        val expensesByMember = expenses.groupBy { it.paidByMemberId }

        val lunchCounts = mutableMapOf<Long, Int>()
        val dinnerCounts = mutableMapOf<Long, Int>()
        for (entryWithParticipants in meals) {
            val targetMap = when (entryWithParticipants.entry.mealSession) {
                MealSession.LUNCH -> lunchCounts
                MealSession.DINNER -> dinnerCounts
            }
            for (participant in entryWithParticipants.participants) {
                targetMap[participant.memberId] = (targetMap[participant.memberId] ?: 0) + 1
            }
        }

        val rows = relevantMembers.map { member ->
            val lunch = lunchCounts[member.id] ?: 0
            val dinner = dinnerCounts[member.id] ?: 0
            val memberMeals = lunch + dinner
            val memberExpenses = expensesByMember[member.id].orEmpty()
            val marketPayments = memberExpenses.fold(BigDecimal.ZERO) { acc, e -> acc + e.amount }
            val totalDeposit = member.initialBalance + marketPayments

            val exactMealCost = if (totalMeals > 0) {
                mealRateExact.multiply(BigDecimal(memberMeals))
            } else {
                BigDecimal.ZERO
            }
            val displayMealCost = exactMealCost.setScale(2, RoundingMode.HALF_UP)

            // Due = Meal Cost - Total Deposit (Negative = Get money back; Positive = Pay money)
            val exactDue = exactMealCost - totalDeposit
            val displayDue = (displayMealCost - totalDeposit).setScale(2, RoundingMode.HALF_UP)

            MemberFinancialRow(
                member = member,
                totalMeals = memberMeals,
                lunchMeals = lunch,
                dinnerMeals = dinner,
                initialBalance = member.initialBalance,
                marketPayments = marketPayments,
                totalDeposit = totalDeposit,
                exactMealCost = exactMealCost,
                displayMealCost = displayMealCost,
                exactDue = exactDue,
                displayDue = displayDue,
                memberExpenses = memberExpenses
            )
        }

        val totalDeposits = rows.fold(BigDecimal.ZERO) { acc, r -> acc + r.totalDeposit }
        val totalInitialBalances = rows.fold(BigDecimal.ZERO) { acc, r -> acc + r.initialBalance }
        val totalMealCostDisplay = rows.fold(BigDecimal.ZERO) { acc, r -> acc + r.displayMealCost }
            .setScale(2, RoundingMode.HALF_UP)

        val totalDueToPay = rows
            .filter { it.displayDue > BigDecimal.ZERO }
            .fold(BigDecimal.ZERO) { acc, r -> acc + r.displayDue }
            .setScale(2, RoundingMode.HALF_UP)

        val totalGetBack = rows
            .filter { it.displayDue < BigDecimal.ZERO }
            .fold(BigDecimal.ZERO) { acc, r -> acc + r.displayDue.abs() }
            .setScale(2, RoundingMode.HALF_UP)

        val netBalanceDisplay = rows
            .fold(BigDecimal.ZERO) { acc, r -> acc + r.displayDue }
            .setScale(2, RoundingMode.HALF_UP)

        val roundingDiff = if (totalMeals > 0) {
            (totalMealCostDisplay - totalExpense.setScale(2, RoundingMode.HALF_UP)).setScale(2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        }

        return PeriodFinancialSummary(
            period = period,
            totalMembers = relevantMembers.size,
            totalMeals = totalMeals,
            totalExpense = totalExpense.setScale(2, RoundingMode.HALF_UP),
            mealRateExact = mealRateExact,
            mealRateDisplay = mealRateDisplay,
            totalDeposits = totalDeposits.setScale(2, RoundingMode.HALF_UP),
            totalInitialBalances = totalInitialBalances.setScale(2, RoundingMode.HALF_UP),
            totalMealCostDisplay = totalMealCostDisplay,
            totalDueToPay = totalDueToPay,
            totalGetBack = totalGetBack,
            netBalanceDisplay = netBalanceDisplay,
            roundingDifference = roundingDiff,
            rows = rows
        )
    }
}
