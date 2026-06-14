package com.dasoj.vplus.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VPlusDao {
    @Query("SELECT * FROM asset_accounts ORDER BY name") fun observeAccounts(): Flow<List<AssetAccountEntity>>
    @Query("SELECT * FROM credit_cards ORDER BY name") fun observeCreditCards(): Flow<List<CreditCardEntity>>
    @Query("SELECT * FROM debts ORDER BY name") fun observeDebts(): Flow<List<DebtEntity>>
    @Query("SELECT * FROM debt_payments ORDER BY date") fun observeDebtPayments(): Flow<List<DebtPaymentEntity>>
    @Query("SELECT * FROM income_events ORDER BY date") fun observeIncomes(): Flow<List<IncomeEntity>>
    @Query("SELECT * FROM required_payments ORDER BY dueDate") fun observeRequiredPayments(): Flow<List<RequiredPaymentEntity>>
    @Query("SELECT * FROM expenses ORDER BY date DESC") fun observeExpenses(): Flow<List<ExpenseEntity>>
    @Query("SELECT * FROM subscriptions ORDER BY nextChargeDate") fun observeSubscriptions(): Flow<List<SubscriptionEntity>>
    @Query("SELECT * FROM task_items ORDER BY plannedDate, title") fun observeTasks(): Flow<List<TaskEntity>>
    @Query("SELECT * FROM evening_plans ORDER BY date DESC") fun observeEveningPlans(): Flow<List<EveningPlanEntity>>
    @Query("SELECT * FROM debt_payments ORDER BY date") fun debtPaymentFlow(): Flow<List<DebtPaymentEntity>>
    @Query("SELECT * FROM credit_card_payments ORDER BY date") fun creditCardPaymentFlow(): Flow<List<CreditCardPaymentEntity>>
    @Query("SELECT * FROM credit_card_fees ORDER BY date") fun creditCardFeeFlow(): Flow<List<CreditCardFeeEntity>>
    @Query("SELECT * FROM corrections ORDER BY date") fun correctionFlow(): Flow<List<CorrectionEntity>>
    @Query("SELECT * FROM financial_strategies LIMIT 1") fun strategyFlow(): Flow<FinancialStrategyEntity?>
    @Query("SELECT * FROM wishlist ORDER BY createdAt DESC") fun wishlistFlow(): Flow<List<WishlistEntity>>
    @Query("SELECT * FROM asset_accounts ORDER BY name") suspend fun accounts(): List<AssetAccountEntity>
    @Query("SELECT * FROM credit_cards ORDER BY name") suspend fun creditCards(): List<CreditCardEntity>
    @Query("SELECT * FROM debts ORDER BY name") suspend fun debts(): List<DebtEntity>
    @Query("SELECT * FROM income_events ORDER BY date") suspend fun incomes(): List<IncomeEntity>
    @Query("SELECT * FROM required_payments ORDER BY dueDate") suspend fun requiredPayments(): List<RequiredPaymentEntity>
    @Query("SELECT * FROM expenses ORDER BY date") suspend fun expenses(): List<ExpenseEntity>
    @Query("SELECT * FROM subscriptions ORDER BY nextChargeDate") suspend fun subscriptions(): List<SubscriptionEntity>
    @Query("SELECT * FROM task_items ORDER BY title") suspend fun tasks(): List<TaskEntity>
    @Query("SELECT * FROM debt_payments ORDER BY date") suspend fun debtPayments(): List<DebtPaymentEntity>
    @Query("SELECT * FROM credit_card_payments ORDER BY date") suspend fun creditCardPayments(): List<CreditCardPaymentEntity>
    @Query("SELECT * FROM credit_card_fees ORDER BY date") suspend fun creditCardFees(): List<CreditCardFeeEntity>
    @Query("SELECT * FROM financial_strategies") suspend fun strategies(): List<FinancialStrategyEntity>
    @Query("SELECT * FROM wishlist ORDER BY createdAt DESC") suspend fun wishlist(): List<WishlistEntity>
    @Query("SELECT * FROM evening_plans ORDER BY date") suspend fun eveningPlans(): List<EveningPlanEntity>
    @Query("SELECT * FROM projection_history ORDER BY generatedAt DESC") suspend fun projectionHistory(): List<ProjectionSnapshotEntity>

    @Upsert suspend fun upsertAccount(value: AssetAccountEntity)
    @Upsert suspend fun upsertCreditCard(value: CreditCardEntity)
    @Upsert suspend fun upsertDebt(value: DebtEntity)
    @Upsert suspend fun upsertDebtPayment(value: DebtPaymentEntity)
    @Upsert suspend fun upsertIncome(value: IncomeEntity)
    @Upsert suspend fun upsertRequiredPayment(value: RequiredPaymentEntity)
    @Upsert suspend fun upsertExpense(value: ExpenseEntity)
    @Upsert suspend fun upsertSubscription(value: SubscriptionEntity)
    @Upsert suspend fun upsertSnapshot(value: BalanceSnapshotEntity)
    @Upsert suspend fun upsertCorrection(value: CorrectionEntity)
    @Upsert suspend fun upsertTask(value: TaskEntity)
    @Upsert suspend fun upsertEveningPlan(value: EveningPlanEntity)
    @Upsert suspend fun upsertCreditCardPayment(value: CreditCardPaymentEntity)
    @Upsert suspend fun upsertCreditCardFee(value: CreditCardFeeEntity)
    @Upsert suspend fun upsertStrategy(value: FinancialStrategyEntity)
    @Upsert suspend fun upsertWishlist(value: WishlistEntity)
    @Upsert suspend fun upsertAccounts(value: List<AssetAccountEntity>)
    @Upsert suspend fun upsertCreditCards(value: List<CreditCardEntity>)
    @Upsert suspend fun upsertDebts(value: List<DebtEntity>)
    @Upsert suspend fun upsertIncomes(value: List<IncomeEntity>)
    @Upsert suspend fun upsertRequiredPayments(value: List<RequiredPaymentEntity>)
    @Upsert suspend fun upsertExpenses(value: List<ExpenseEntity>)
    @Upsert suspend fun upsertSubscriptions(value: List<SubscriptionEntity>)
    @Upsert suspend fun upsertTasks(value: List<TaskEntity>)
    @Upsert suspend fun upsertDebtPayments(value: List<DebtPaymentEntity>)
    @Upsert suspend fun upsertCreditCardPayments(value: List<CreditCardPaymentEntity>)
    @Upsert suspend fun upsertCreditCardFees(value: List<CreditCardFeeEntity>)
    @Upsert suspend fun upsertStrategies(value: List<FinancialStrategyEntity>)
    @Upsert suspend fun upsertWishlist(value: List<WishlistEntity>)
    @Upsert suspend fun upsertSnapshots(value: List<BalanceSnapshotEntity>)
    @Upsert suspend fun upsertCorrections(value: List<CorrectionEntity>)
    @Upsert suspend fun upsertEveningPlans(value: List<EveningPlanEntity>)
    @Upsert suspend fun upsertProjectionHistory(value: List<ProjectionSnapshotEntity>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertProjectionSnapshot(value: ProjectionSnapshotEntity)

    @Delete suspend fun deleteTask(value: TaskEntity)
    @Query("DELETE FROM asset_accounts WHERE id = :id") suspend fun deleteAccount(id: String)
    @Query("DELETE FROM credit_cards WHERE id = :id") suspend fun deleteCreditCard(id: String)
    @Query("DELETE FROM credit_card_payments WHERE cardId = :id") suspend fun deleteCreditCardPayments(id: String)
    @Query("DELETE FROM credit_card_fees WHERE cardId = :id") suspend fun deleteCreditCardFees(id: String)
    @Query("DELETE FROM debts WHERE id = :id") suspend fun deleteDebt(id: String)
    @Query("DELETE FROM debt_payments WHERE debtId = :id") suspend fun deleteDebtPayments(id: String)
    @Query("DELETE FROM income_events WHERE id = :id") suspend fun deleteIncome(id: String)
    @Query("DELETE FROM required_payments WHERE id = :id") suspend fun deleteRequiredPayment(id: String)
    @Query("DELETE FROM expenses WHERE id = :id") suspend fun deleteExpense(id: String)
    @Query("DELETE FROM subscriptions WHERE id = :id") suspend fun deleteSubscription(id: String)
    @Query("SELECT * FROM balance_snapshots ORDER BY capturedAt DESC") suspend fun snapshots(): List<BalanceSnapshotEntity>
    @Query("SELECT * FROM corrections ORDER BY date") suspend fun corrections(): List<CorrectionEntity>
}
