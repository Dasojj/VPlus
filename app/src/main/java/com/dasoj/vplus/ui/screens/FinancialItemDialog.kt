package com.dasoj.vplus.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dasoj.vplus.domain.model.*
import com.dasoj.vplus.ui.AppUiState
import com.dasoj.vplus.ui.VPlusViewModel
import com.dasoj.vplus.ui.uiLabel
import java.time.LocalDate

@Composable
fun FinancialItemDialog(kind: String, state: AppUiState, viewModel: VPlusViewModel, dismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var extra by remember { mutableStateOf("") }
    var secondExtra by remember { mutableStateOf("") }
    var dateText by remember(kind) { mutableStateOf(if (kind == "Кредитки") "" else LocalDate.now().plusDays(7).toString()) }
    var count by remember { mutableStateOf("6") }
    var recurring by remember { mutableStateOf(false) }
    var preserveGrace by remember { mutableStateOf(true) }
    var graceEnabled by remember { mutableStateOf(true) }
    var statementDayText by remember { mutableStateOf("") }
    var reservePercent by remember { mutableStateOf("") }
    var reserveFromHistory by remember { mutableStateOf(false) }
    var earlyRepaymentAllowed by remember { mutableStateOf(true) }
    var canBeDelayed by remember { mutableStateOf(false) }
    var cashOnly by remember { mutableStateOf(false) }
    var restrictSource by remember { mutableStateOf(false) }
    var accountType by remember { mutableStateOf(AssetAccountType.DEBIT_CARD) }
    var debtType by remember { mutableStateOf(DebtInstrumentType.LOAN) }
    var confidence by remember { mutableStateOf(IncomeConfidence.GUARANTEED) }
    var strategy by remember { mutableStateOf(StrategyType.COMFORT_BUDGET_THEN_DEBT) }
    var category by remember { mutableStateOf(ExpenseCategory.OTHER) }
    var sourceId by remember(kind, state.accounts, state.cards) {
        mutableStateOf(
            if (kind == "Платежи по кредиткам") state.cards.firstOrNull()?.id.orEmpty()
            else (state.accounts.firstOrNull()?.id ?: state.cards.firstOrNull()?.id).orEmpty()
        )
    }
    var liquid by remember { mutableStateOf(true) }
    var decreaseBalance by remember { mutableStateOf(false) }
    var necessity by remember { mutableStateOf(ExpenseNecessity.NORMAL) }
    var transactionStatus by remember { mutableStateOf(TransactionStatus.POSTED) }
    var comment by remember { mutableStateOf("") }
    var isFee by remember { mutableStateOf(false) }
    var nonGraceDebt by remember { mutableStateOf("") }
    var cashDebt by remember { mutableStateOf("") }
    var installmentDebt by remember { mutableStateOf("") }
    var cashApr by remember { mutableStateOf("") }
    var lateFee by remember { mutableStateOf("") }
    var cashFee by remember { mutableStateOf("") }
    var apr by remember { mutableStateOf("") }
    var nextPaymentAmount by remember { mutableStateOf("") }
    var showAdvancedCard by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Добавить: $kind") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (kind !in listOf("Стратегия", "Корректировка", "Расходы")) {
                    OutlinedTextField(name, { name = it }, label = { Text("Название") })
                }
                OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text(amountLabel(kind)) })
                when (kind) {
                    "Счета" -> {
                        ChoiceRow(AssetAccountType.entries, accountType, { accountType = it })
                        TextButton(onClick = { showAdvanced = !showAdvanced }) { Text(if (showAdvanced) "Скрыть редкие настройки" else "Редкие настройки") }
                        if (showAdvanced) {
                            Row { Checkbox(liquid, { liquid = it }); Text("Можно свободно потратить") }
                            OutlinedTextField(lateFee, { lateFee = it.filter(Char::isDigit) }, label = { Text("Штраф за снятие, ₽") })
                        }
                        if (accountType == AssetAccountType.LOCKED_DEPOSIT) {
                            OutlinedTextField(dateText, { dateText = it }, label = { Text("Доступен с: ГГГГ-ММ-ДД") })
                        }
                    }
                    "Кредитки" -> {
                        Text("Для начала достаточно полей ниже. Если банк ещё не сообщил платёж, оставьте его пустым.", style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            extra, { extra = it.filter(Char::isDigit) },
                            label = { Text("Текущий долг, ₽") },
                            supportingText = { Text("Сколько сейчас должны банку целиком") },
                        )
                        OutlinedTextField(
                            statementDayText, { statementDayText = it.filter(Char::isDigit) },
                            label = { Text("День выписки (1–31)") },
                            supportingText = { Text("Например, 12, если выписка формируется 12-го числа") },
                        )
                        OutlinedTextField(
                            dateText, { dateText = it },
                            label = { Text("Дата ближайшего платежа") },
                            supportingText = { Text("Формат: ГГГГ-ММ-ДД") },
                        )
                        OutlinedTextField(
                            nextPaymentAmount, { nextPaymentAmount = it.filter(Char::isDigit) },
                            label = { Text("Сумма ближайшего платежа, ₽") },
                            supportingText = { Text("Заполните после выписки, когда сумма стала известна") },
                        )
                        TextButton(onClick = { showAdvancedCard = !showAdvancedCard }) {
                            Text(if (showAdvancedCard) "Скрыть дополнительные настройки" else "Дополнительные настройки")
                        }
                        if (showAdvancedCard) {
                            Text("Эти поля нужны только если вы знаете условия банка.", style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(nonGraceDebt, { nonGraceDebt = it.filter(Char::isDigit) }, label = { Text("Долг вне льготного периода, ₽") })
                            OutlinedTextField(cashDebt, { cashDebt = it.filter(Char::isDigit) }, label = { Text("Снятие наличных / переводы, ₽") })
                            OutlinedTextField(installmentDebt, { installmentDebt = it.filter(Char::isDigit) }, label = { Text("Рассрочки на карте, ₽") })
                            OutlinedTextField(
                                secondExtra, { secondExtra = it.filter(Char::isDigit) },
                                label = { Text("Минимальный платёж, ₽") },
                                supportingText = { Text("Не путайте с суммой ближайшего платежа") },
                            )
                            OutlinedTextField(apr, { apr = it.filter(Char::isDigit) }, label = { Text("Процентная ставка, % годовых") })
                            OutlinedTextField(cashApr, { cashApr = it.filter(Char::isDigit) }, label = { Text("Ставка на снятие наличных, %") })
                            OutlinedTextField(lateFee, { lateFee = it.filter(Char::isDigit) }, label = { Text("Штраф за просрочку, ₽") })
                            OutlinedTextField(cashFee, { cashFee = it.filter(Char::isDigit) }, label = { Text("Комиссия снятия/перевода, ₽") })
                            Row { Checkbox(graceEnabled, { graceEnabled = it }); Text("Есть льготный период") }
                        }
                    }
                    "Платежи по кредиткам" -> {
                        CardSourceChoices(state, sourceId) { sourceId = it }
                        OutlinedTextField(dateText, { dateText = it }, label = { Text("Дата: ГГГГ-ММ-ДД") })
                        OutlinedTextField(name, { name = it }, label = { Text("Название комиссии") })
                        Row { Checkbox(isFee, { isFee = it }); Text("Это комиссия, а не платёж") }
                    }
                    "Долги" -> {
                        ChoiceRow(DebtInstrumentType.entries, debtType, { debtType = it })
                        OutlinedTextField(extra, { extra = it.filter(Char::isDigit) }, label = { Text("Ежемесячный платёж, ₽") })
                        OutlinedTextField(count, { count = it.filter(Char::isDigit) }, label = { Text("Количество платежей") })
                        OutlinedTextField(dateText, { dateText = it }, label = { Text("Первый платёж: ГГГГ-ММ-ДД") })
                        TextButton(onClick = { showAdvanced = !showAdvanced }) { Text(if (showAdvanced) "Скрыть дополнительные условия" else "Дополнительные условия") }
                        if (showAdvanced) {
                            OutlinedTextField(cashApr, { cashApr = it.filter(Char::isDigit) }, label = { Text("Процентная ставка, % годовых") })
                            OutlinedTextField(lateFee, { lateFee = it.filter(Char::isDigit) }, label = { Text("Штраф за пропуск платежа, ₽") })
                            OutlinedTextField(cashFee, { cashFee = it.filter(Char::isDigit) }, label = { Text("Комиссия досрочного погашения, ₽") })
                            Row { Checkbox(earlyRepaymentAllowed, { earlyRepaymentAllowed = it }); Text("Досрочное погашение разрешено") }
                        }
                    }
                    "Доходы" -> {
                        ChoiceRow(IncomeConfidence.entries, confidence, { confidence = it })
                        OutlinedTextField(dateText, { dateText = it }, label = { Text("Дата: ГГГГ-ММ-ДД") })
                        Row { Checkbox(recurring, { recurring = it }); Text("Ежемесячный доход") }
                    }
                    "Платежи", "Подписки" -> {
                        OutlinedTextField(dateText, { dateText = it }, label = { Text("Дата: ГГГГ-ММ-ДД") })
                        Row { Checkbox(recurring, { recurring = it }); Text("Повторять ежемесячно") }
                        if (kind == "Платежи") {
                            TextButton(onClick = { showAdvanced = !showAdvanced }) { Text(if (showAdvanced) "Скрыть дополнительные условия" else "Дополнительные условия") }
                            if (showAdvanced) {
                                Row { Checkbox(canBeDelayed, { canBeDelayed = it }); Text("Можно задержать") }
                                OutlinedTextField(lateFee, { lateFee = it.filter(Char::isDigit) }, label = { Text("Штраф задержки, ₽") })
                                Row { Checkbox(cashOnly, { cashOnly = it }); Text("Только наличные или дебетовая карта") }
                                Row { Checkbox(restrictSource, { restrictSource = it }); Text("Можно оплатить только с выбранного счёта") }
                                if (restrictSource) SourceChoices(state, sourceId) { sourceId = it }
                            }
                        }
                    }
                    "Расходы" -> {
                        ChoiceRow(ExpenseCategory.entries, category, { category = it })
                        ChoiceRow(ExpenseNecessity.entries, necessity, { necessity = it })
                        ChoiceRow(TransactionStatus.entries, transactionStatus, { transactionStatus = it })
                        OutlinedTextField(dateText, { dateText = it }, label = { Text("Дата: ГГГГ-ММ-ДД") })
                        OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") })
                        SourceChoices(state, sourceId) { sourceId = it }
                    }
                    "Стратегия" -> {
                        ChoiceRow(StrategyType.entries, strategy, { strategy = it })
                        OutlinedTextField(extra, { extra = it.filter(Char::isDigit) }, label = { Text("Минимальный резерв, ₽") })
                        OutlinedTextField(secondExtra, { secondExtra = it.filter(Char::isDigit) }, label = { Text("Комфортный бюджет, ₽") })
                        OutlinedTextField(lateFee, { lateFee = it.filter(Char::isDigit) }, label = { Text("Желаемый резерв непредвиденных расходов, ₽") })
                        OutlinedTextField(reservePercent, { reservePercent = it.filter(Char::isDigit) }, label = { Text("Или процент дохода, %") })
                        Row { Checkbox(reserveFromHistory, { reserveFromHistory = it }); Text("Учитывать историю расходов") }
                        Row { Checkbox(preserveGrace, { preserveGrace = it }); Text("Сохранять льготный период") }
                    }
                    "Корректировка" -> {
                        SourceChoices(state, sourceId) { sourceId = it }
                        OutlinedTextField(name, { name = it }, label = { Text("Причина") })
                        Row { Checkbox(decreaseBalance, { decreaseBalance = it }); Text("Уменьшить баланс") }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val cents = rub(amount)
                val parsedDate = runCatching { LocalDate.parse(dateText) }.getOrNull()
                val date = parsedDate ?: LocalDate.now()
                when (kind) {
                    "Счета" -> viewModel.saveAccount(name.ifBlank { "Счёт" }, accountType, cents, liquid, liquid, rub(lateFee).takeIf { it > 0 }, date.takeIf { accountType == AssetAccountType.LOCKED_DEPOSIT })
                    "Кредитки" -> {
                        val nonGrace = rub(nonGraceDebt)
                        val cash = rub(cashDebt)
                        val installment = rub(installmentDebt)
                        val grace = (rub(extra) - nonGrace - cash - installment).coerceAtLeast(0)
                        viewModel.saveCreditCard(name.ifBlank { "Кредитка" }, cents, grace, nonGrace, cash, installment, statementDayText.toIntOrNull(), parsedDate, rub(nextPaymentAmount).takeIf { it > 0 }, rub(secondExtra), apr.toIntOrNull()?.times(100), cashApr.toIntOrNull()?.times(100), rub(lateFee).takeIf { it > 0 }, rub(cashFee).takeIf { it > 0 }, graceEnabled)
                    }
                    "Платежи по кредиткам" -> viewModel.saveCardScheduleItem(sourceId, date, cents, isFee, name)
                    "Долги" -> viewModel.saveDebt(name.ifBlank { "Долг" }, debtType, cents, cashApr.toIntOrNull()?.times(100), (0 until (count.toIntOrNull() ?: 1)).map { date.plusMonths(it.toLong()) to rub(extra) }, rub(lateFee).takeIf { it > 0 }, earlyRepaymentAllowed, rub(cashFee).takeIf { it > 0 })
                    "Доходы" -> viewModel.saveIncome(name.ifBlank { "Доход" }, cents, date, confidence, if (recurring) RecurrenceRule(RecurrenceFrequency.MONTHLY) else null)
                    "Платежи" -> viewModel.saveRequiredPayment(name.ifBlank { "Платёж" }, cents, date, RequiredPaymentCategory.OTHER, PaymentPriority.NORMAL, if (recurring) RecurrenceRule(RecurrenceFrequency.MONTHLY) else null, canBeDelayed, rub(lateFee).takeIf { it > 0 }, if (restrictSource) setOf(sourceId) else emptySet(), cashOnly)
                    "Подписки" -> viewModel.saveSubscription(name.ifBlank { "Подписка" }, cents, date, RecurrenceRule(if (recurring) RecurrenceFrequency.MONTHLY else RecurrenceFrequency.YEARLY), sourceId.ifBlank { null })
                    "Расходы" -> viewModel.addExpense(cents, category, sourceId, comment, date, necessity, transactionStatus)
                    "Стратегия" -> viewModel.saveStrategy(strategy, parsedDate, rub(extra).takeIf { it > 0 }, rub(secondExtra).takeIf { it > 0 }, cents.takeIf { it > 0 }, null, preserveGrace, rub(lateFee).takeIf { it > 0 }, reservePercent.toIntOrNull()?.times(100), reserveFromHistory)
                    "Корректировка" -> viewModel.addCorrection(sourceId, if (decreaseBalance) -cents else cents, name.ifBlank { "Ручная сверка" })
                }
                dismiss()
            }, enabled = amount.toLongOrNull() != null) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } },
    )
}

@Composable
private fun <T> ChoiceRow(values: List<T>, selected: T, choose: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEach { FilterChip(it == selected, { choose(it) }, label = { Text(uiLabel(it)) }) }
    }
}

@Composable
private fun SourceChoices(state: AppUiState, selected: String, choose: (String) -> Unit) {
    (state.accounts.map { it.id to it.name } + state.cards.map { it.id to it.name }).forEach {
        Row { RadioButton(selected == it.first, { choose(it.first) }); Text(it.second) }
    }
}

@Composable
private fun CardSourceChoices(state: AppUiState, selected: String, choose: (String) -> Unit) {
    state.cards.forEach { Row { RadioButton(selected == it.id, { choose(it.id) }); Text(it.name) } }
}

private fun rub(value: String): Long = (value.toLongOrNull() ?: 0) * 100
private fun amountLabel(kind: String) = when (kind) {
    "Счета" -> "Баланс, ₽"
    "Кредитки" -> "Кредитный лимит, ₽"
    "Долги" -> "Остаток долга, ₽"
    "Стратегия" -> "Желаемый остаток, ₽"
    "Корректировка" -> "Разница баланса, ₽"
    else -> "Сумма, ₽"
}
