package com.dasoj.vplus.backup

import androidx.room.withTransaction
import com.dasoj.vplus.data.local.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

class JsonBackupManager(private val database: VPlusDatabase) {
    suspend fun exportJson(): String {
        val dao = database.dao()
        return JSONObject()
            .put("formatVersion", 6)
            .put("exportedAt", Instant.now().toString())
            .put("accounts", JSONArray().apply { dao.accounts().forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("type", it.type).put("balance", it.balance).put("currency", it.currency).put("isLiquid", it.isLiquid).put("canWithdraw", it.canWithdraw).put("updatedAt", it.updatedAt).putOpt("withdrawalPenalty", it.withdrawalPenalty).putOpt("availableFromDate", it.availableFromDate?.toString())) } })
            .put("cards", JSONArray().apply { dao.creditCards().forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("limit", it.creditLimit).put("debt", it.currentDebt).put("available", it.availableLimit).putOpt("statementDay", it.statementDay).putOpt("paymentDueDay", it.paymentDueDay).put("graceEnabled", it.gracePeriodEnabled).put("graceDebt", it.graceEligibleDebt).put("nonGraceDebt", it.nonGraceDebt).put("cashDebt", it.cashAdvanceDebt).put("installmentDebt", it.installmentDebt).put("feesDebt", it.feesAndInterestDebt).put("minimum", it.minPaymentFixed).putOpt("apr", it.interestRateAprBasisPoints).putOpt("cashApr", it.cashAdvanceAprBasisPoints).putOpt("lateFee", it.lateFeeFixed).putOpt("cashFee", it.cashAdvanceFeeFixed).putOpt("lastStatementBalance", it.lastStatementBalance).putOpt("lastStatementDate", it.lastStatementDate?.toString()).putOpt("due", it.nextDueDate?.toString()).put("blocked", it.isBlocked).put("updatedAt", it.updatedAt)) } })
            .put("debts", JSONArray().apply { dao.debts().forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("type", it.type).put("principal", it.remainingPrincipal).putOpt("apr", it.interestRateAprBasisPoints).put("early", it.earlyRepaymentAllowed).putOpt("penalty", it.penaltyFixed).putOpt("earlyFee", it.earlyRepaymentFeeFixed).put("revolving", it.isRevolving).put("updatedAt", it.updatedAt)) } })
            .put("debtPayments", JSONArray().apply { dao.debtPayments().forEach { put(JSONObject().put("id", it.id).put("debtId", it.debtId).put("date", it.date).put("amount", it.amount).putOpt("principal", it.principalPart).put("paid", it.isPaid)) } })
            .put("cardPayments", JSONArray().apply { dao.creditCardPayments().forEach { put(JSONObject().put("id", it.id).put("cardId", it.cardId).put("date", it.date).put("amount", it.amount).put("paid", it.isPaid)) } })
            .put("cardFees", JSONArray().apply { dao.creditCardFees().forEach { put(JSONObject().put("id", it.id).put("cardId", it.cardId).put("date", it.date).put("amount", it.amount).put("name", it.name)) } })
            .put("incomes", JSONArray().apply { dao.incomes().forEach { put(JSONObject().put("id", it.id).put("amount", it.amount).put("date", it.date).putOpt("recurrence", it.recurrence).put("confidence", it.confidence).put("source", it.sourceName).put("received", it.isReceived)) } })
            .put("payments", JSONArray().apply { dao.requiredPayments().forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount).put("date", it.dueDate).putOpt("recurrence", it.recurrence).put("category", it.category).put("priority", it.priority).put("delay", it.canBeDelayed).put("paid", it.isPaid).putOpt("delayPenalty", it.delayPenaltyFixed).putOpt("allowedSources", it.allowedSourceIds).put("cashOnly", it.cashOnly)) } })
            .put("expenses", JSONArray().apply { dao.expenses().forEach { put(JSONObject().put("id", it.id).put("amount", it.amount).put("date", it.date).put("category", it.category).put("source", it.paymentSourceId).put("necessity", it.necessity).put("recurring", it.isRecurring).put("planned", it.isPlanned).put("status", it.status).putOpt("comment", it.comment)) } })
            .put("subscriptions", JSONArray().apply { dao.subscriptions().forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount).put("date", it.nextChargeDate).put("recurrence", it.recurrence).putOpt("source", it.paymentSourceId).put("active", it.isActive)) } })
            .put("tasks", JSONArray().apply { dao.tasks().forEach { put(JSONObject().put("id", it.id).put("title", it.title).putOpt("description", it.description).putOpt("estimate", it.estimateMinutes).put("type", it.type).put("importance", it.importance).put("status", it.status).putOpt("date", it.plannedDate?.toString()).put("moved", it.movedCount).putOpt("done", it.doneDefinition)) } })
            .put("eveningPlans", JSONArray().apply { dao.eveningPlans().forEach { put(JSONObject().put("date", it.date).putOpt("primary", it.primaryTaskId).putOpt("secondary", it.secondaryTaskId).put("minimum", it.minimumAction).put("budget", it.eveningBudget).put("primaryDone", it.primaryDone).put("secondaryDone", it.secondaryDone)) } })
            .put("snapshots", JSONArray().apply { dao.snapshots().forEach { put(JSONObject().put("id", it.id).put("accountId", it.accountId).put("balance", it.balance).put("capturedAt", it.capturedAt).put("source", it.source)) } })
            .put("corrections", JSONArray().apply { dao.corrections().forEach { put(JSONObject().put("id", it.id).put("accountId", it.accountId).put("amount", it.amount).put("date", it.date).put("reason", it.reason)) } })
            .put("strategies", JSONArray().apply { dao.strategies().forEach { put(JSONObject().put("id", it.id).put("type", it.type).putOpt("targetDate", it.targetDate?.toString()).putOpt("targetAmount", it.targetAmount).putOpt("comfort", it.comfortMonthlyBudget).putOpt("desired", it.desiredEndBalance).putOpt("reserve", it.minimumReserve).put("grace", it.preserveGracePeriod).put("interest", it.minimizeInterest).putOpt("unexpectedReserveFixed", it.unexpectedReserveFixed).putOpt("unexpectedReservePercent", it.unexpectedReservePercentBasisPoints).put("unexpectedReserveHistory", it.unexpectedReserveBasedOnHistory).putOpt("minimumLiving", it.minimumLivingMonthlyBudget).putOpt("postDebtComfort", it.postDebtComfortMonthlyBudget)) } })
            .put("wishlist", JSONArray().apply { dao.wishlist().forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount).put("category", it.category).putOpt("source", it.preferredSourceId).put("createdAt", it.createdAt).putOpt("date", it.plannedDate?.toString())) } })
            .put("projectionHistory", JSONArray().apply { dao.projectionHistory().forEach { put(JSONObject().put("id", it.id).put("generatedAt", it.generatedAt).put("horizonEnd", it.horizonEnd).put("endBalance", it.endBalance).putOpt("desiredLimit", it.desiredDailyLimit).putOpt("criticalLimit", it.criticalDailyLimit).put("state", it.primaryState).put("confidence", it.confidence)) } })
            .toString(2)
    }

    suspend fun importJson(json: String) {
        val root = JSONObject(json)
        require(root.getInt("formatVersion") in 1..6) { "Неподдерживаемая версия резервной копии" }
        val dao = database.dao()
        database.withTransaction {
            dao.upsertAccounts(root.array("accounts").objects().map { AssetAccountEntity(it.s("id"), it.s("name"), it.s("type"), it.l("balance"), it.s("currency"), it.b("isLiquid"), it.b("canWithdraw"), Instant.parse(it.s("updatedAt")), it.optLongOrNull("withdrawalPenalty"), it.optDate("availableFromDate")) })
            dao.upsertCreditCards(root.array("cards").objects().map { CreditCardEntity(it.s("id"), it.s("name"), it.l("limit"), it.l("debt"), it.l("available"), it.optIntOrNull("statementDay"), it.optIntOrNull("paymentDueDay"), it.optBoolean("graceEnabled", true), it.l("graceDebt"), it.l("nonGraceDebt"), it.l("cashDebt"), it.l("installmentDebt"), it.l("feesDebt"), it.l("minimum"), it.optIntOrNull("apr"), it.optLongOrNull("lastStatementBalance"), it.optDate("due"), it.b("blocked"), Instant.parse(it.s("updatedAt")), it.optIntOrNull("cashApr"), it.optLongOrNull("lateFee"), it.optLongOrNull("cashFee"), it.optDate("lastStatementDate")) })
            dao.upsertDebts(root.array("debts").objects().map { DebtEntity(it.s("id"), it.s("name"), it.s("type"), it.l("principal"), it.optIntOrNull("apr"), it.b("early"), it.b("revolving"), Instant.parse(it.s("updatedAt")), it.optLongOrNull("penalty"), it.optLongOrNull("earlyFee")) })
            dao.upsertDebtPayments(root.array("debtPayments").objects().map { DebtPaymentEntity(it.s("id"), it.s("debtId"), LocalDate.parse(it.s("date")), it.l("amount"), it.optLongOrNull("principal"), it.b("paid")) })
            dao.upsertCreditCardPayments(root.array("cardPayments").objects().map { CreditCardPaymentEntity(it.s("id"), it.s("cardId"), LocalDate.parse(it.s("date")), it.l("amount"), it.b("paid")) })
            dao.upsertCreditCardFees(root.array("cardFees").objects().map { CreditCardFeeEntity(it.s("id"), it.s("cardId"), LocalDate.parse(it.s("date")), it.l("amount"), it.s("name")) })
            dao.upsertIncomes(root.array("incomes").objects().map { IncomeEntity(it.s("id"), it.l("amount"), LocalDate.parse(it.s("date")), it.optStringOrNull("recurrence"), it.s("confidence"), it.s("source"), it.b("received")) })
            dao.upsertRequiredPayments(root.array("payments").objects().map { RequiredPaymentEntity(it.s("id"), it.s("name"), it.l("amount"), LocalDate.parse(it.s("date")), it.optStringOrNull("recurrence"), it.s("category"), it.s("priority"), it.b("delay"), it.b("paid"), it.optLongOrNull("delayPenalty"), it.optStringOrNull("allowedSources"), it.optBoolean("cashOnly", false)) })
            dao.upsertExpenses(root.array("expenses").objects().map { ExpenseEntity(it.s("id"), it.l("amount"), LocalDate.parse(it.s("date")), it.s("category"), it.s("source"), it.s("necessity"), it.b("recurring"), it.b("planned"), it.s("status"), it.optStringOrNull("comment")) })
            dao.upsertSubscriptions(root.array("subscriptions").objects().map { SubscriptionEntity(it.s("id"), it.s("name"), it.l("amount"), LocalDate.parse(it.s("date")), it.s("recurrence"), it.optStringOrNull("source"), it.b("active")) })
            dao.upsertTasks(root.array("tasks").objects().map { TaskEntity(it.s("id"), it.s("title"), it.optStringOrNull("description"), it.optIntOrNull("estimate"), it.s("type"), it.s("importance"), it.s("status"), it.optDate("date"), it.getInt("moved"), it.optStringOrNull("done")) })
            dao.upsertEveningPlans(root.array("eveningPlans").objects().map { EveningPlanEntity(LocalDate.parse(it.s("date")), it.optStringOrNull("primary"), it.optStringOrNull("secondary"), it.s("minimum"), it.l("budget"), it.b("primaryDone"), it.b("secondaryDone")) })
            dao.upsertSnapshots(root.array("snapshots").objects().map { BalanceSnapshotEntity(it.s("id"), it.s("accountId"), it.l("balance"), Instant.parse(it.s("capturedAt")), it.s("source")) })
            dao.upsertCorrections(root.array("corrections").objects().map { CorrectionEntity(it.s("id"), it.s("accountId"), it.l("amount"), LocalDate.parse(it.s("date")), it.s("reason")) })
            dao.upsertStrategies(root.array("strategies").objects().map { FinancialStrategyEntity(it.s("id"), it.s("type"), it.optDate("targetDate"), it.optLongOrNull("targetAmount"), it.optLongOrNull("comfort"), it.optLongOrNull("desired"), it.optLongOrNull("reserve"), it.b("grace"), it.b("interest"), it.optLongOrNull("unexpectedReserveFixed"), it.optIntOrNull("unexpectedReservePercent"), it.optBoolean("unexpectedReserveHistory", false), it.optLongOrNull("minimumLiving"), it.optLongOrNull("postDebtComfort")) })
            dao.upsertWishlist(root.array("wishlist").objects().map { WishlistEntity(it.s("id"), it.s("name"), it.l("amount"), it.s("category"), it.optStringOrNull("source"), Instant.parse(it.s("createdAt")), it.optDate("date")) })
            dao.upsertProjectionHistory(root.array("projectionHistory").objects().map { ProjectionSnapshotEntity(it.s("id"), Instant.parse(it.s("generatedAt")), LocalDate.parse(it.s("horizonEnd")), it.l("endBalance"), it.optLongOrNull("desiredLimit"), it.optLongOrNull("criticalLimit"), it.s("state"), it.s("confidence")) })
        }
    }

    private fun JSONObject.array(key: String): JSONArray = optJSONArray(key) ?: JSONArray()
    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)
    private fun JSONObject.s(key: String) = getString(key)
    private fun JSONObject.l(key: String) = getLong(key)
    private fun JSONObject.b(key: String) = getBoolean(key)
    private fun JSONObject.optDate(key: String) = optStringOrNull(key)?.let(LocalDate::parse)
    private fun JSONObject.optIntOrNull(key: String) = if (has(key) && !isNull(key)) getInt(key) else null
    private fun JSONObject.optLongOrNull(key: String) = if (has(key) && !isNull(key)) getLong(key) else null
    private fun JSONObject.optStringOrNull(key: String) = if (has(key) && !isNull(key)) getString(key) else null
    private fun JSONObject.optBoolean(key: String, fallback: Boolean) = if (has(key) && !isNull(key)) getBoolean(key) else fallback
}
