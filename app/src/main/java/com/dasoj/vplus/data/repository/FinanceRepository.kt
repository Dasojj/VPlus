package com.dasoj.vplus.data.repository

import com.dasoj.vplus.data.local.*
import kotlinx.coroutines.flow.Flow

interface FinanceRepository {
    fun accounts(): Flow<List<AssetAccountEntity>>
    fun creditCards(): Flow<List<CreditCardEntity>>
    fun debts(): Flow<List<DebtEntity>>
    fun incomes(): Flow<List<IncomeEntity>>
    fun requiredPayments(): Flow<List<RequiredPaymentEntity>>
    fun expenses(): Flow<List<ExpenseEntity>>
    fun subscriptions(): Flow<List<SubscriptionEntity>>
    suspend fun saveAccount(value: AssetAccountEntity)
    suspend fun saveCreditCard(value: CreditCardEntity)
    suspend fun saveDebt(value: DebtEntity)
    suspend fun saveIncome(value: IncomeEntity)
    suspend fun saveRequiredPayment(value: RequiredPaymentEntity)
    suspend fun saveExpense(value: ExpenseEntity)
    suspend fun saveSubscription(value: SubscriptionEntity)
    suspend fun deleteAccount(id: String)
    suspend fun deleteCreditCard(id: String)
    suspend fun deleteDebt(id: String)
    suspend fun deleteIncome(id: String)
    suspend fun deleteRequiredPayment(id: String)
    suspend fun deleteExpense(id: String)
    suspend fun deleteSubscription(id: String)
}

class RoomFinanceRepository(private val dao: VPlusDao) : FinanceRepository {
    override fun accounts() = dao.observeAccounts()
    override fun creditCards() = dao.observeCreditCards()
    override fun debts() = dao.observeDebts()
    override fun incomes() = dao.observeIncomes()
    override fun requiredPayments() = dao.observeRequiredPayments()
    override fun expenses() = dao.observeExpenses()
    override fun subscriptions() = dao.observeSubscriptions()
    override suspend fun saveAccount(value: AssetAccountEntity) = dao.upsertAccount(value)
    override suspend fun saveCreditCard(value: CreditCardEntity) = dao.upsertCreditCard(value)
    override suspend fun saveDebt(value: DebtEntity) = dao.upsertDebt(value)
    override suspend fun saveIncome(value: IncomeEntity) = dao.upsertIncome(value)
    override suspend fun saveRequiredPayment(value: RequiredPaymentEntity) = dao.upsertRequiredPayment(value)
    override suspend fun saveExpense(value: ExpenseEntity) = dao.upsertExpense(value)
    override suspend fun saveSubscription(value: SubscriptionEntity) = dao.upsertSubscription(value)
    override suspend fun deleteAccount(id: String) = dao.deleteAccount(id)
    override suspend fun deleteCreditCard(id: String) = dao.deleteCreditCard(id)
    override suspend fun deleteDebt(id: String) = dao.deleteDebt(id)
    override suspend fun deleteIncome(id: String) = dao.deleteIncome(id)
    override suspend fun deleteRequiredPayment(id: String) = dao.deleteRequiredPayment(id)
    override suspend fun deleteExpense(id: String) = dao.deleteExpense(id)
    override suspend fun deleteSubscription(id: String) = dao.deleteSubscription(id)
}
