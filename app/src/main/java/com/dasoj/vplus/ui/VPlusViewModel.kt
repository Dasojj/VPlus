package com.dasoj.vplus.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dasoj.vplus.app.VPlusApplication
import com.dasoj.vplus.data.local.*
import com.dasoj.vplus.domain.engine.FinancialProjectionEngine
import com.dasoj.vplus.domain.engine.PurchaseAssessmentEngine
import com.dasoj.vplus.domain.engine.ReportEngine
import com.dasoj.vplus.domain.engine.TaskPlanningEngine
import com.dasoj.vplus.domain.engine.NotificationPlanEngine
import com.dasoj.vplus.domain.engine.NotificationKind
import com.dasoj.vplus.domain.engine.StrategyProgressEngine
import com.dasoj.vplus.domain.usecase.GenerateFinancialTasksUseCase
import com.dasoj.vplus.domain.model.*
import com.dasoj.vplus.core.date.decodeRecurrence
import com.dasoj.vplus.core.date.encode
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

data class AppUiState(
    val accounts: List<AssetAccountEntity> = emptyList(), val cards: List<CreditCardEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(), val incomes: List<IncomeEntity> = emptyList(),
    val payments: List<RequiredPaymentEntity> = emptyList(), val expenses: List<ExpenseEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList(), val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val cardPayments: List<CreditCardPaymentEntity> = emptyList(), val corrections: List<CorrectionEntity> = emptyList(),
    val strategy: FinancialStrategyEntity? = null, val wishlist: List<WishlistEntity> = emptyList(),
    val projection: FinancialProjectionResult? = null, val strategyProgress: StrategyProgress? = null,
)

class VPlusViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as VPlusApplication
    private val repository = app.financeRepository
    private val projectionEngine = FinancialProjectionEngine()
    private val assessmentEngine = PurchaseAssessmentEngine(projectionEngine)
    private val reportEngine = ReportEngine()
    private val taskPlanningEngine = TaskPlanningEngine()
    private val notificationPlanEngine = NotificationPlanEngine()
    private val generateFinancialTasks = GenerateFinancialTasksUseCase()
    private val strategyProgressEngine = StrategyProgressEngine()
    private val dao = app.database.dao()

    private val baseFlow = combine(
        repository.accounts(), repository.creditCards(), repository.debts(), repository.incomes(),
        repository.requiredPayments(), repository.expenses(), repository.subscriptions(),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        FinanceBase(
            values[0] as List<AssetAccountEntity>, values[1] as List<CreditCardEntity>,
            values[2] as List<DebtEntity>, values[3] as List<IncomeEntity>, values[4] as List<RequiredPaymentEntity>,
            values[5] as List<ExpenseEntity>, values[6] as List<SubscriptionEntity>,
        )
    }

    private val extrasFlow = combine(
        dao.debtPaymentFlow(), dao.creditCardPaymentFlow(), dao.creditCardFeeFlow(),
        dao.correctionFlow(), dao.strategyFlow(),
    ) { debtPayments, cardPayments, cardFees, corrections, strategy ->
        ProjectionExtras(debtPayments, cardPayments, cardFees, corrections, strategy)
    }

    val state = combine(baseFlow, extrasFlow, app.planningRepository.wishlist(), app.settingsRepository.settings) { base, extras, wishlist, appSettings ->
        val input = projectionInput(base, extras, appSettings.expectedIncomeAllowed)
        AppUiState(
            accounts = base.accounts, cards = base.cards, debts = base.debts, incomes = base.incomes,
            payments = base.payments, expenses = base.expenses, subscriptions = base.subscriptions,
            debtPayments = extras.debtPayments, cardPayments = extras.cardPayments, corrections = extras.corrections,
            strategy = extras.strategy, wishlist = wishlist, projection = projectionEngine.project(input),
            strategyProgress = strategyProgressEngine.calculate(input),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    val settings = app.settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.dasoj.vplus.data.repository.AppSettings())
    val tasks = app.planningRepository.tasks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val eveningPlans = app.planningRepository.eveningPlans().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _assessment = MutableStateFlow<PurchaseAssessmentResult?>(null)
    val assessment = _assessment.asStateFlow()
    private val _backupText = MutableStateFlow("")
    val backupText = _backupText.asStateFlow()
    private val _planningWarnings = MutableStateFlow<List<String>>(emptyList())
    val planningWarnings = _planningWarnings.asStateFlow()

    init {
        viewModelScope.launch {
            combine(state.filter { it.projection != null }, tasks, settings) { current, taskEntities, appSettings ->
                Triple(current.projection!!, taskEntities, appSettings)
            }.collect { (projection, taskEntities, appSettings) ->
                dao.insertProjectionSnapshot(
                    ProjectionSnapshotEntity(
                        projection.horizonStart.toString(), projection.generatedAt, projection.horizonEnd,
                        projection.endBalance, projection.desiredDailyLimit, projection.criticalDailyLimit,
                        projection.primaryState.name, projection.confidence.name,
                    )
                )
                val domainTasks = taskEntities.map { it.toDomain() }
                generateFinancialTasks.execute(projection, domainTasks, LocalDate.now()).forEach { app.planningRepository.saveTask(it.toEntity()) }
                if (appSettings.notificationsEnabled) {
                    val plans = notificationPlanEngine.build(projection, domainTasks, LocalDate.now()).filter {
                        when (it.kind) {
                            NotificationKind.PAYMENT, NotificationKind.GRACE_PERIOD -> appSettings.paymentNotifications
                            NotificationKind.CASHFLOW_GAP, NotificationKind.STALE_BALANCE, NotificationKind.DESIRED_LIMIT, NotificationKind.CRITICAL_LIMIT, NotificationKind.LOW_CREDIT_LIMIT -> appSettings.riskNotifications
                            NotificationKind.EVENING_PLAN, NotificationKind.WEEKEND_PLAN, NotificationKind.REPEATED_TASK -> appSettings.planningNotifications
                            NotificationKind.WEEKLY_REPORT, NotificationKind.MONTHLY_REPORT -> appSettings.reportNotifications
                        }
                    }
                    app.notificationScheduler.schedule(plans)
                }
            }
        }
    }

    fun addMoneyItem(kind: String, name: String, amount: Long) = viewModelScope.launch {
        val id = UUID.randomUUID().toString()
        val now = Instant.now()
        val today = LocalDate.now()
        when (kind) {
            "Счета" -> repository.saveAccount(AssetAccountEntity(id, name, AssetAccountType.DEBIT_CARD.name, amount, "RUB", true, true, now))
            "Кредитки" -> repository.saveCreditCard(CreditCardEntity(id, name, amount, 0, amount, null, null, true, 0, 0, 0, 0, 0, 0, null, null, null, false, now))
            "Долги" -> repository.saveDebt(DebtEntity(id, name, DebtInstrumentType.LOAN.name, amount, null, true, false, now))
            "Доходы" -> repository.saveIncome(IncomeEntity(id, amount, today, null, IncomeConfidence.GUARANTEED.name, name, false))
            "Платежи" -> repository.saveRequiredPayment(RequiredPaymentEntity(id, name, amount, today.plusDays(7), null, RequiredPaymentCategory.OTHER.name, PaymentPriority.NORMAL.name, false, false))
            "Подписки" -> repository.saveSubscription(SubscriptionEntity(id, name, amount, today.plusMonths(1), "MONTHLY:1", null, true))
        }
    }

    fun addExpense(
        amount: Long, category: ExpenseCategory, sourceId: String, comment: String? = null,
        date: LocalDate = LocalDate.now(), necessity: ExpenseNecessity = ExpenseNecessity.NORMAL,
        status: TransactionStatus = TransactionStatus.POSTED, planned: Boolean = false,
    ) = viewModelScope.launch {
        repository.saveExpense(ExpenseEntity(UUID.randomUUID().toString(), amount, date, category.name, sourceId, necessity.name, false, planned, status.name, comment))
    }

    fun saveAccount(name: String, type: AssetAccountType, balance: Long, liquid: Boolean, canWithdraw: Boolean, withdrawalPenalty: Long?, availableFromDate: LocalDate?) = viewModelScope.launch {
        repository.saveAccount(AssetAccountEntity(UUID.randomUUID().toString(), name, type.name, balance, "RUB", liquid, canWithdraw, Instant.now(), withdrawalPenalty, availableFromDate))
    }

    fun saveCreditCard(
        name: String, limit: Long, graceDebt: Long, nonGraceDebt: Long, cashDebt: Long, installmentDebt: Long,
        statementDay: Int?, nextDueDate: LocalDate?, nextPaymentAmount: Long?, minimum: Long, aprBasisPoints: Int?, cashAprBasisPoints: Int?,
        lateFee: Long?, cashAdvanceFee: Long?, graceEnabled: Boolean,
    ) = viewModelScope.launch {
        val id = UUID.randomUUID().toString()
        val debt = graceDebt + nonGraceDebt + cashDebt + installmentDebt
        repository.saveCreditCard(CreditCardEntity(id, name, limit, debt, (limit - debt).coerceAtLeast(0), statementDay?.coerceIn(1, 31), nextDueDate?.dayOfMonth, graceEnabled, graceDebt, nonGraceDebt, cashDebt, installmentDebt, 0, minimum, aprBasisPoints, graceDebt + nonGraceDebt, nextDueDate, false, Instant.now(), cashAprBasisPoints, lateFee, cashAdvanceFee))
        if (nextPaymentAmount != null && nextDueDate != null) {
            dao.upsertCreditCardPayment(CreditCardPaymentEntity(UUID.randomUUID().toString(), id, nextDueDate, nextPaymentAmount, false))
        }
    }

    fun saveIncome(name: String, amount: Long, date: LocalDate, confidence: IncomeConfidence, recurrence: RecurrenceRule?) = viewModelScope.launch {
        repository.saveIncome(IncomeEntity(UUID.randomUUID().toString(), amount, date, recurrence?.encode(), confidence.name, name, false))
    }

    fun saveRequiredPayment(
        name: String, amount: Long, date: LocalDate, category: RequiredPaymentCategory, priority: PaymentPriority,
        recurrence: RecurrenceRule?, canBeDelayed: Boolean, delayPenalty: Long?, allowedSourceIds: Set<String>, cashOnly: Boolean,
    ) = viewModelScope.launch {
        repository.saveRequiredPayment(RequiredPaymentEntity(UUID.randomUUID().toString(), name, amount, date, recurrence?.encode(), category.name, priority.name, canBeDelayed, false, delayPenalty, allowedSourceIds.joinToString(",").ifBlank { null }, cashOnly))
    }

    fun saveSubscription(name: String, amount: Long, date: LocalDate, recurrence: RecurrenceRule, sourceId: String?) = viewModelScope.launch {
        repository.saveSubscription(SubscriptionEntity(UUID.randomUUID().toString(), name, amount, date, recurrence.encode(), sourceId, true))
    }

    fun saveDebt(
        name: String, type: DebtInstrumentType, principal: Long, aprBasisPoints: Int?,
        payments: List<Pair<LocalDate, Long>>, penaltyFixed: Long?, earlyRepaymentAllowed: Boolean,
        earlyRepaymentFeeFixed: Long?,
    ) = viewModelScope.launch {
        val id = UUID.randomUUID().toString()
        repository.saveDebt(DebtEntity(id, name, type.name, principal, aprBasisPoints, earlyRepaymentAllowed, false, Instant.now(), penaltyFixed, earlyRepaymentFeeFixed))
        payments.forEach { (date, amount) -> dao.upsertDebtPayment(DebtPaymentEntity(UUID.randomUUID().toString(), id, date, amount, amount, false)) }
    }

    fun saveStrategy(
        type: StrategyType, targetDate: LocalDate?, minimumLivingBudget: Long?, payoffBudget: Long?,
        postDebtComfortBudget: Long?, minimumReserve: Long?,
        preserveGrace: Boolean, unexpectedReserveFixed: Long?, unexpectedReservePercentBasisPoints: Int?,
        unexpectedReserveBasedOnHistory: Boolean,
    ) = viewModelScope.launch {
        dao.upsertStrategy(
            FinancialStrategyEntity(
                "default", type.name, targetDate, null, payoffBudget, null, minimumReserve,
                preserveGrace, type == StrategyType.MINIMIZE_INTEREST || type == StrategyType.EXIT_DEBT_ASAP,
                unexpectedReserveFixed, unexpectedReservePercentBasisPoints, unexpectedReserveBasedOnHistory,
                minimumLivingBudget, postDebtComfortBudget,
            )
        )
    }

    fun addCorrection(accountId: String, amount: Long, reason: String) = viewModelScope.launch {
        dao.upsertCorrection(CorrectionEntity(UUID.randomUUID().toString(), accountId, amount, LocalDate.now(), reason))
        dao.upsertSnapshot(BalanceSnapshotEntity(UUID.randomUUID().toString(), accountId, amount, Instant.now(), BalanceSource.MANUAL.name))
    }

    fun updateAccountBalance(account: AssetAccountEntity, newBalance: Long) = viewModelScope.launch {
        repository.saveAccount(account.copy(balance = newBalance, updatedAt = Instant.now()))
        dao.upsertSnapshot(BalanceSnapshotEntity(UUID.randomUUID().toString(), account.id, newBalance, Instant.now(), BalanceSource.MANUAL.name))
    }

    fun markIncomeReceived(income: IncomeEntity) = viewModelScope.launch { repository.saveIncome(income.copy(isReceived = true)) }
    fun markPaymentPaid(payment: RequiredPaymentEntity) = viewModelScope.launch { repository.saveRequiredPayment(payment.copy(isPaid = true)) }

    fun deleteFinanceItem(kind: String, id: String) = viewModelScope.launch {
        when (kind) {
            "Счета" -> repository.deleteAccount(id)
            "Кредитки" -> {
                dao.deleteCreditCardPayments(id)
                dao.deleteCreditCardFees(id)
                repository.deleteCreditCard(id)
            }
            "Долги" -> {
                dao.deleteDebtPayments(id)
                repository.deleteDebt(id)
            }
            "Доходы" -> repository.deleteIncome(id)
            "Платежи" -> repository.deleteRequiredPayment(id)
            "Подписки" -> repository.deleteSubscription(id)
            "Расходы" -> repository.deleteExpense(id)
        }
    }

    fun saveCardScheduleItem(cardId: String, date: LocalDate, amount: Long, isFee: Boolean, name: String) = viewModelScope.launch {
        if (isFee) dao.upsertCreditCardFee(CreditCardFeeEntity(UUID.randomUUID().toString(), cardId, date, amount, name.ifBlank { "Комиссия" }))
        else dao.upsertCreditCardPayment(CreditCardPaymentEntity(UUID.randomUUID().toString(), cardId, date, amount, false))
    }

    fun assessPurchase(amount: Long, category: ExpenseCategory, sourceId: String, date: LocalDate = LocalDate.now(), comment: String? = null) {
        val current = state.value
        if (amount <= 0 || sourceId.isBlank()) return
        val purchase = Expense("preview", amount, date, category, sourceId, ExpenseNecessity.DISCRETIONARY, comment = comment)
        _assessment.value = assessmentEngine.assess(
            projectionInput(current.toBase(), current.toExtras()),
            purchase,
        )
    }

    fun confirmAssessedPurchase(amount: Long, category: ExpenseCategory, sourceId: String, date: LocalDate = LocalDate.now(), comment: String? = null) {
        addExpense(amount, category, sourceId, comment ?: "Осознанная покупка", date, ExpenseNecessity.DISCRETIONARY)
        _assessment.value = null
    }

    fun deferPurchase(amount: Long, category: ExpenseCategory, sourceId: String, name: String = "Отложенная покупка") = viewModelScope.launch {
        app.planningRepository.saveWishlist(WishlistEntity(UUID.randomUUID().toString(), name, amount, category.name, sourceId, Instant.now(), null))
        _assessment.value = null
    }

    fun addTask(title: String, type: TaskType = TaskType.OTHER, importance: TaskImportance = TaskImportance.NORMAL, estimateMinutes: Int? = 30, plannedDate: LocalDate? = null, doneDefinition: String? = null) = viewModelScope.launch {
        app.planningRepository.saveTask(TaskEntity(UUID.randomUUID().toString(), title, null, estimateMinutes, type.name, importance.name, if (plannedDate == null) TaskStatus.BACKLOG.name else TaskStatus.TODO.name, plannedDate, 0, doneDefinition))
    }

    fun moveTask(task: TaskEntity, status: TaskStatus) = viewModelScope.launch {
        val candidate = task.copy(
            status = if (status == TaskStatus.MOVED) TaskStatus.BACKLOG.name else status.name,
            plannedDate = when (status) {
                TaskStatus.TODO -> LocalDate.now().plusDays(1)
                TaskStatus.MOVED -> null
                else -> task.plannedDate
            },
            movedCount = task.movedCount + if (status == TaskStatus.MOVED) 1 else 0,
        )
        val all = tasks.value.filterNot { it.id == task.id }.map { it.toDomain() } + candidate.toDomain()
        val warnings = candidate.plannedDate?.let { taskPlanningEngine.validatePlan(all, it) }.orEmpty()
        _planningWarnings.value = warnings
        if (warnings.none { it.contains("максимум") }) app.planningRepository.saveTask(candidate)
    }

    fun saveEveningPlan(primaryTaskId: String?, secondaryTaskId: String?, minimumAction: String, budget: Long, primaryDone: Boolean = false, secondaryDone: Boolean = false) = viewModelScope.launch {
        val dailyLimit = state.value.projection?.desiredDailyLimit
        val linkedBudget = dailyLimit?.let { budget.coerceAtMost(it) } ?: budget
        if (dailyLimit != null && budget > dailyLimit) {
            _planningWarnings.value = _planningWarnings.value + "Вечерний бюджет снижен до доступной суммы по вашему плану."
        }
        app.planningRepository.saveEveningPlan(EveningPlanEntity(LocalDate.now(), primaryTaskId, secondaryTaskId, minimumAction, linkedBudget, primaryDone, secondaryDone))
    }

    fun exportBackup() = viewModelScope.launch { _backupText.value = app.backupManager.exportJson() }
    fun exportBackup(uri: Uri) = viewModelScope.launch {
        runCatching {
            app.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(app.backupManager.exportJson()) }
                ?: error("Не удалось открыть файл")
        }.onSuccess { _backupText.value = "Резервная копия сохранена" }
            .onFailure { _backupText.value = "Ошибка экспорта: ${it.message}" }
    }

    fun importBackup(uri: Uri) = viewModelScope.launch {
        val json = runCatching {
            app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Не удалось открыть файл")
        }.getOrElse {
            _backupText.value = "Ошибка чтения: ${it.message}"
            return@launch
        }
        importBackup(json)
    }

    fun importBackup(json: String) = viewModelScope.launch {
        runCatching { app.backupManager.importJson(json) }
            .onSuccess { _backupText.value = "Импорт завершён" }
            .onFailure { _backupText.value = "Ошибка импорта: ${it.message}" }
    }

    fun setNotifications(enabled: Boolean) = viewModelScope.launch {
        app.settingsRepository.setNotificationsEnabled(enabled)
        if (enabled) app.notificationScheduler.scheduleRegularChecks() else app.notificationScheduler.cancelAll()
    }
    fun setPaymentNotifications(enabled: Boolean) = viewModelScope.launch { app.settingsRepository.setPaymentNotifications(enabled) }
    fun setRiskNotifications(enabled: Boolean) = viewModelScope.launch { app.settingsRepository.setRiskNotifications(enabled) }
    fun setPlanningNotifications(enabled: Boolean) = viewModelScope.launch { app.settingsRepository.setPlanningNotifications(enabled) }
    fun setReportNotifications(enabled: Boolean) = viewModelScope.launch { app.settingsRepository.setReportNotifications(enabled) }
    fun setExpectedIncomeAllowed(enabled: Boolean) = viewModelScope.launch { app.settingsRepository.setExpectedIncomeAllowed(enabled) }
    fun setOnboardingCompleted(completed: Boolean) = viewModelScope.launch { app.settingsRepository.setOnboardingCompleted(completed) }

    fun moveDebtFreeTargetTo(date: LocalDate) = viewModelScope.launch {
        state.value.strategy?.let { dao.upsertStrategy(it.copy(targetDate = date, type = StrategyType.EXIT_DEBT_BY_DATE.name)) }
    }

    fun useMinimumBudgetUntilDebtFree() = viewModelScope.launch {
        state.value.strategy?.let { strategy ->
            val minimum = strategy.minimumLivingMonthlyBudget ?: return@let
            dao.upsertStrategy(strategy.copy(type = StrategyType.EXIT_DEBT_ASAP.name, comfortMonthlyBudget = minimum))
        }
    }

    fun weeklyReport() = state.value.projection?.let { reportEngine.weekly(LocalDate.now(), state.value.expenses.map { it.toDomain() }, it) }
    fun monthlyReport() = state.value.projection?.let { reportEngine.monthly(YearMonth.now(), state.value.expenses.map { it.toDomain() }, it) }

    private fun projectionInput(base: FinanceBase, extras: ProjectionExtras, expectedIncomeAllowed: Boolean = settings.value.expectedIncomeAllowed): ProjectionInput {
        val today = LocalDate.now()
        val strategy = extras.strategy?.let {
            UserFinancialStrategy(it.id, enumValueOf(it.type), it.targetDate, it.targetAmount, it.comfortMonthlyBudget, it.desiredEndBalance, it.minimumReserve, it.preserveGracePeriod, it.minimizeInterest, it.minimumLivingMonthlyBudget, it.postDebtComfortMonthlyBudget)
        } ?: UserFinancialStrategy("default", StrategyType.COMFORT_BUDGET_THEN_DEBT, comfortMonthlyBudget = 6_000_000, minimumReserve = 500_000, preserveGracePeriod = true, minimumLivingMonthlyBudget = 4_000_000, postDebtComfortMonthlyBudget = 8_000_000)
        return ProjectionInput(
            today = today, horizonEnd = today.plusMonths(6),
            accounts = base.accounts.map { AssetAccount(it.id, it.name, enumValueOf(it.type), it.balance, it.currency, it.isLiquid, it.canWithdraw, it.withdrawalPenalty, it.availableFromDate, it.updatedAt) },
            creditCards = base.cards.map { card ->
                CreditCard(card.id, card.name, card.creditLimit, card.currentDebt, card.availableLimit, card.statementDay, card.paymentDueDay, card.gracePeriodEnabled, card.graceEligibleDebt, card.nonGraceDebt, card.cashAdvanceDebt, card.installmentDebt, card.feesAndInterestDebt, MinPaymentRule.Fixed(card.minPaymentFixed), card.interestRateAprBasisPoints, card.cashAdvanceAprBasisPoints, card.lateFeeFixed?.let(FeeRule::Fixed), card.cashAdvanceFeeFixed?.let(FeeRule::Fixed), annualFeeEvents = extras.cardFees.filter { it.cardId == card.id }.map { FeeEvent(it.date, it.amount, it.name) }, lastStatementBalance = card.lastStatementBalance, lastStatementDate = card.lastStatementDate, nextDueDate = card.nextDueDate, manualPaymentSchedule = extras.cardPayments.filter { it.cardId == card.id }.map { ScheduledPayment(it.date, it.amount, it.isPaid) }, isBlocked = card.isBlocked, updatedAt = card.updatedAt)
            },
            debts = base.debts.map { debt -> DebtInstrument(debt.id, debt.name, enumValueOf(debt.type), debt.remainingPrincipal, extras.debtPayments.filter { it.debtId == debt.id }.map { ScheduledDebtPayment(it.date, it.amount, it.principalPart, it.isPaid) }, debt.interestRateAprBasisPoints, debt.penaltyFixed?.let(FeeRule::Fixed), debt.earlyRepaymentAllowed, debt.earlyRepaymentFeeFixed?.let(FeeRule::Fixed), debt.isRevolving, debt.updatedAt) },
            incomes = base.incomes.map { IncomeEvent(it.id, it.amount, it.date, decodeRecurrence(it.recurrence), enumValueOf(it.confidence), it.sourceName, it.isReceived) },
            requiredPayments = base.payments.map { RequiredPayment(it.id, it.name, it.amount, it.dueDate, decodeRecurrence(it.recurrence), enumValueOf(it.category), enumValueOf(it.priority), it.canBeDelayed, it.delayPenaltyFixed?.let(FeeRule::Fixed), FundingRestrictions(it.allowedSourceIds?.split(",")?.filter(String::isNotBlank)?.toSet().orEmpty(), it.cashOnly), it.isPaid) },
            expenses = base.expenses.map { Expense(it.id, it.amount, it.date, enumValueOf(it.category), it.paymentSourceId, enumValueOf(it.necessity), it.isRecurring, it.isPlanned, enumValueOf(it.status), it.comment) },
            subscriptions = base.subscriptions.map { Subscription(it.id, it.name, it.amount, it.nextChargeDate, decodeRecurrence(it.recurrence) ?: RecurrenceRule(RecurrenceFrequency.MONTHLY), it.paymentSourceId, it.isActive) },
            corrections = extras.corrections.map { CorrectionTransaction(it.id, it.accountId, it.amount, it.date, it.reason) },
            strategy = strategy,
            unexpectedExpenseReserve = extras.strategy?.let { UnexpectedExpenseReserve(it.unexpectedReserveFixed, it.unexpectedReservePercentBasisPoints, it.unexpectedReserveBasedOnHistory) },
            expectedIncomeAllowed = expectedIncomeAllowed,
        )
    }

    private fun nextDayOfMonth(day: Int): LocalDate {
        val now = LocalDate.now()
        val candidate = now.withDayOfMonth(day.coerceIn(1, now.lengthOfMonth()))
        return if (candidate < now) candidate.plusMonths(1).withDayOfMonth(day.coerceIn(1, candidate.plusMonths(1).lengthOfMonth())) else candidate
    }

    private fun AppUiState.toBase() = FinanceBase(accounts, cards, debts, incomes, payments, expenses, subscriptions)
    private fun AppUiState.toExtras() = ProjectionExtras(debtPayments, cardPayments, emptyList(), corrections, strategy)

    private fun TaskEntity.toDomain() = TaskItem(id, title, description, estimateMinutes, enumValueOf(type), enumValueOf(importance), enumValueOf(status), plannedDate, movedCount, doneDefinition)
    private fun TaskItem.toEntity() = TaskEntity(id, title, description, estimateMinutes, type.name, importance.name, status.name, plannedDate, movedCount, doneDefinition)
    private fun ExpenseEntity.toDomain() = Expense(id, amount, date, enumValueOf(category), paymentSourceId, enumValueOf(necessity), isRecurring, isPlanned, enumValueOf(status), comment)

    private data class FinanceBase(
        val accounts: List<AssetAccountEntity>, val cards: List<CreditCardEntity>, val debts: List<DebtEntity>,
        val incomes: List<IncomeEntity>, val payments: List<RequiredPaymentEntity>, val expenses: List<ExpenseEntity>,
        val subscriptions: List<SubscriptionEntity>,
    )
    private data class ProjectionExtras(
        val debtPayments: List<DebtPaymentEntity>, val cardPayments: List<CreditCardPaymentEntity>,
        val cardFees: List<CreditCardFeeEntity>, val corrections: List<CorrectionEntity>,
        val strategy: FinancialStrategyEntity?,
    )
}
