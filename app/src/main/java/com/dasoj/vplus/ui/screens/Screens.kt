package com.dasoj.vplus.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build
import com.dasoj.vplus.data.local.TaskEntity
import com.dasoj.vplus.domain.model.ExpenseCategory
import com.dasoj.vplus.domain.model.*
import com.dasoj.vplus.ui.VPlusViewModel
import com.dasoj.vplus.ui.uiLabel
import com.dasoj.vplus.ui.navigation.AppDestination
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private val rub = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("ru-RU"))
private fun money(value: Long?): String = value?.let { rub.format(it / 100.0) } ?: "недостаточно данных"

@Composable
private fun Screen(title: String, content: @Composable ColumnScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item { Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content) }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun InfoCard(title: String, value: String, details: String? = null) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            details?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun HeroCard(title: String, value: String, details: String) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(value, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(details, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ManageInfoCard(title: String, value: String, details: String? = null, delete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                details?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            TextButton(onClick = delete) { Text("Удалить") }
        }
    }
}

@Composable
fun DashboardScreen(viewModel: VPlusViewModel, navigate: (AppDestination) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val eveningPlans by viewModel.eveningPlans.collectAsStateWithLifecycle()
    val projection = state.projection
    val plan = state.strategyProgress
    var showExpense by remember { mutableStateOf(false) }
    var showStrategy by remember { mutableStateOf(false) }
    val upcoming = projection?.dailyProjections
        ?.flatMap { day -> day.events.filter { it.mandatory }.map { day.date to it } }
        ?.firstOrNull()
    Screen("Плюс") {
        Text("Что хотите сделать?", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { showExpense = true }, modifier = Modifier.weight(1f)) { Text("Записать расход") }
            Button(onClick = { navigate(AppDestination.PURCHASE) }, modifier = Modifier.weight(1f)) { Text("Проверить покупку") }
        }
        OutlinedButton(onClick = { showStrategy = true }, modifier = Modifier.fillMaxWidth()) { Text("Изменить мой план") }
        if (plan != null) {
            HeroCard(
                "Можно потратить сегодня",
                money(plan.remainingPerDay.coerceAtLeast(0)),
                if (plan.remainingForMonth >= 0) {
                    "Средняя сумма по вашему плану на оставшиеся дни месяца. Всего осталось ${money(plan.remainingForMonth)}." +
                        if (state.strategy == null) " Пройдите настройку «Моего плана», чтобы уточнить сумму." else ""
                } else {
                    "Месячный бюджет превышен на ${money(-plan.remainingForMonth)}. Новые необязательные траты отдалят цель."
                },
            )
            InfoCard(
                if (plan.netPosition < 0) "Сейчас вы в минусе" else "Сейчас вы в плюсе",
                money(kotlin.math.abs(plan.netPosition)),
                "Долги: ${money(plan.totalDebt)} · доступные деньги: ${money(plan.availableMoney)}",
            )
            InfoCard(
                "Цель по долгам",
                when {
                    plan.targetDebtFreeDate == null -> plan.estimatedDebtFreeDate?.let { "Можно выйти из долгов к $it" } ?: "Пока не сходится"
                    plan.targetFeasible == true && plan.spendingReductionNeeded > 0 -> "Чтобы успеть к ${plan.targetDebtFreeDate}, держите бюджет ${money(plan.plannedMonthlySpending)}"
                    plan.targetFeasible == true -> "План позволяет успеть к ${plan.targetDebtFreeDate}"
                    plan.requiredMonthlySpendingForTarget != null -> "К ${plan.targetDebtFreeDate} можно успеть только с нереалистично низкими тратами"
                    else -> "К ${plan.targetDebtFreeDate} не хватит доходов даже без новых трат"
                },
                when {
                    plan.targetFeasible == false && plan.requiredMonthlySpendingForTarget != null ->
                        "Чтобы попасть в срок, пришлось бы тратить не больше ${money(plan.requiredMonthlySpendingForTarget)} в месяц. Это на ${money(plan.minimumSpendingGapForTarget)} ниже вашего необходимого минимума."
                    plan.targetFeasible == false ->
                        "До этой даты гарантированных доходов недостаточно. При вашем необходимом минимуме реалистичный ориентир: ${plan.minimumBudgetDebtFreeDate ?: "пока не рассчитывается"}."
                    plan.spendingReductionNeeded > 0 -> "Желаемый бюджет ${money(plan.preferredMonthlySpending)} временно отложен. Нужно тратить на ${money(plan.spendingReductionNeeded)} меньше в месяц."
                    else -> "В этом месяце на долги можно направить около ${money(plan.expectedDebtPaymentThisMonth)}."
                },
            )
            if (plan.targetFeasible == false && plan.minimumBudgetDebtFreeDate != null) {
                Button(onClick = { viewModel.moveDebtFreeTargetTo(plan.minimumBudgetDebtFreeDate) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Перенести цель на ${plan.minimumBudgetDebtFreeDate}")
                }
                OutlinedButton(onClick = { showStrategy = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Проверить необходимый минимум")
                }
            } else if (plan.spendingReductionNeeded > 0 && plan.preferredBudgetDebtFreeDate != null) {
                OutlinedButton(onClick = { viewModel.moveDebtFreeTargetTo(plan.preferredBudgetDebtFreeDate) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Оставить желаемые траты и перенести цель на ${plan.preferredBudgetDebtFreeDate}")
                }
            }
            InfoCard(
                "Расходы этого месяца",
                "${money(plan.spentThisMonth)} из ${money(plan.plannedMonthlySpending)}",
                "Осталось ${money(plan.remainingForMonth)} · примерно ${money(plan.remainingPerDay)} в день",
            )
            InfoCard(
                "Ближайшие 30 дней",
                if (plan.mandatoryPaymentsCovered) "Обязательные платежи покрываются" else "На обязательные платежи не хватает",
                "Доходы: ${money(plan.guaranteedIncomeNext30Days)} · обязательное: ${money(plan.mandatoryPaymentsNext30Days)}",
            )
        } else {
            InfoCard("Как дела с деньгами", projection?.primaryState?.let(::uiLabel) ?: "Собираем данные")
        }
        if (upcoming != null) {
            InfoCard("Ближайший важный платёж", "${upcoming.first}: ${money(-upcoming.second.amount)}", upcoming.second.title)
        } else {
            InfoCard("Ближайшие платежи", "Всё спокойно", "На горизонте нет обязательных платежей.")
        }
        val nextAction = when {
            plan?.targetFeasible == false && plan.requiredMonthlySpendingForTarget != null ->
                FinancialRecommendation(
                    "Выберите, чем пожертвовать ради срока",
                    "Расчёт требует бюджета ${money(plan.requiredMonthlySpendingForTarget)}, но ваш необходимый минимум — ${money(plan.minimumMonthlySpending)}. Уменьшите минимум только если он действительно завышен, иначе перенесите дату.",
                )
            plan?.targetFeasible == false ->
                FinancialRecommendation(
                    "Перенесите дату или добавьте доход",
                    "Даже при нулевых новых тратах известных доходов до выбранной даты недостаточно.",
                )
            plan?.spendingReductionNeeded?.let { it > 0 } == true ->
                FinancialRecommendation(
                    "Держитесь временного бюджета",
                    "До выхода из долгов тратьте не больше ${money(plan.plannedMonthlySpending)} в месяц. Это сохраняет выбранную дату.",
                )
            else -> projection?.recommendations?.firstOrNull()
        }
            ?: projection?.riskFlags?.firstOrNull()?.let { FinancialRecommendation("Обратите внимание", uiLabel(it)) }
        nextAction?.let { InfoCard("Что сделать дальше", it.title, it.details) }
        eveningPlans.firstOrNull { it.date == LocalDate.now() }?.let {
            InfoCard("Вечерний план", if (it.primaryDone) "День спасён" else it.minimumAction, "Бюджет вечера: ${money(it.eveningBudget)}")
        }
        TextButton(onClick = { navigate(AppDestination.REPORTS) }) { Text("Посмотреть подробный прогноз") }
    }
    if (showExpense) FinancialItemDialog("Расходы", state, viewModel) { showExpense = false }
    if (showStrategy) StrategyDialog(state, viewModel) { showStrategy = false }
}

@Composable
fun MoneyScreen(viewModel: VPlusViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf("Мой план") }
    var showAdd by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var balanceAccount by remember { mutableStateOf<com.dasoj.vplus.data.local.AssetAccountEntity?>(null) }
    val basicSections = listOf("Мой план", "Счета", "Кредитки", "Доходы", "Платежи", "Расходы")
    val advancedSections = listOf("Другие долги", "Подписки", "Сверить расчёт", "Платежи по кредиткам")
    val sections = basicSections + if (showAdvanced) advancedSections else emptyList()
    Screen("Деньги") {
        Text("Добавляйте только то, что знаете. Остальное можно заполнить позже.", style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            sections.forEach { FilterChip(selected == it, onClick = { selected = it }, label = { Text(it) }) }
            FilterChip(showAdvanced, onClick = { showAdvanced = !showAdvanced }, label = { Text(if (showAdvanced) "Скрыть редкое" else "Ещё") })
        }
        Button(onClick = { showAdd = true }) { Text(if (selected == "Мой план") "Настроить мой план" else "Добавить: $selected") }
        when (selected) {
            "Мой план" -> state.strategyProgress?.let { plan ->
                InfoCard(if (plan.netPosition < 0) "Общий минус" else "Общий плюс", money(kotlin.math.abs(plan.netPosition)), "Долги ${money(plan.totalDebt)} · доступные деньги ${money(plan.availableMoney)}")
                InfoCard("Ваш бюджет на месяц", money(plan.plannedMonthlySpending), "Минимум на жизнь ${money(plan.minimumMonthlySpending)} · после долгов ${money(plan.comfortableAfterDebtSpending)}")
                InfoCard("Оценка выхода из долгов", plan.estimatedDebtFreeDate?.toString() ?: "Нужны доходы или меньший бюджет", plan.targetDebtFreeDate?.let { "Желаемая дата: $it · ${if (plan.targetFeasible == true) "план реалистичен" else "нужно изменить темп"}" })
            }
            "Счета" -> state.accounts.forEach { account ->
                Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(account.name, fontWeight = FontWeight.Bold); Text(money(account.balance)); Text("${uiLabel(enumValueOf<AssetAccountType>(account.type))} · обновлено ${account.updatedAt}") }
                    TextButton(onClick = { balanceAccount = account }) { Text("Сверить") }
                    TextButton(onClick = { viewModel.deleteFinanceItem("Счета", account.id) }) { Text("Удалить") }
                } }
            }
            "Кредитки" -> state.cards.forEach { ManageInfoCard(it.name, "Долг ${money(it.currentDebt)}", "Доступно ${money(it.availableLimit)} · выписка ${it.statementDay ?: "?"} · платёж ${it.nextDueDate ?: "не задан"}") { viewModel.deleteFinanceItem("Кредитки", it.id) } }
            "Платежи по кредиткам" -> state.cards.forEach { card ->
                val manual = state.cardPayments.filter { it.cardId == card.id }
                InfoCard(card.name, "${manual.size} ручных платежей", manual.take(3).joinToString { "${it.date}: ${money(it.amount)}" }.ifBlank { "Добавьте ручной платёж или комиссию" })
            }
            "Другие долги" -> state.debts.forEach { ManageInfoCard(it.name, money(it.remainingPrincipal), uiLabel(enumValueOf<DebtInstrumentType>(it.type))) { viewModel.deleteFinanceItem("Долги", it.id) } }
            "Доходы" -> state.incomes.forEach { income ->
                Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(income.sourceName, fontWeight = FontWeight.Bold); Text("${money(income.amount)} · ${income.date} · ${uiLabel(enumValueOf<IncomeConfidence>(income.confidence))}") }
                    if (!income.isReceived) TextButton(onClick = { viewModel.markIncomeReceived(income) }) { Text("Получен") }
                    TextButton(onClick = { viewModel.deleteFinanceItem("Доходы", income.id) }) { Text("Удалить") }
                } }
            }
            "Платежи" -> state.payments.forEach { payment ->
                Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(payment.name, fontWeight = FontWeight.Bold); Text("${money(payment.amount)} · ${payment.dueDate}") }
                    if (!payment.isPaid) TextButton(onClick = { viewModel.markPaymentPaid(payment) }) { Text("Оплачен") }
                    TextButton(onClick = { viewModel.deleteFinanceItem("Платежи", payment.id) }) { Text("Удалить") }
                } }
            }
            "Подписки" -> state.subscriptions.forEach { ManageInfoCard(it.name, money(it.amount), "Следующее списание ${it.nextChargeDate}") { viewModel.deleteFinanceItem("Подписки", it.id) } }
            "Расходы" -> state.expenses.take(20).forEach { ManageInfoCard(uiLabel(enumValueOf<ExpenseCategory>(it.category)), money(it.amount), "${it.date} · ${uiLabel(enumValueOf<ExpenseNecessity>(it.necessity))} · ${uiLabel(enumValueOf<TransactionStatus>(it.status))}") { viewModel.deleteFinanceItem("Расходы", it.id) } }
            "Сверить расчёт" -> InfoCard("Сверить расчёт", "Исправьте расхождение с фактическим балансом", "Плюс учтёт разницу в следующих расчётах.")
        }
    }
    if (showAdd && selected == "Мой план") StrategyDialog(state, viewModel) { showAdd = false }
    else if (showAdd) FinancialItemDialog(
        when (selected) {
            "Другие долги" -> "Долги"
            "Сверить расчёт" -> "Корректировка"
            "Платежи по кредиткам" -> "Платежи по кредиткам"
            else -> selected
        },
        state, viewModel,
    ) { showAdd = false }
    balanceAccount?.let { account ->
        var value by remember(account) { mutableStateOf((account.balance / 100).toString()) }
        AlertDialog(
            onDismissRequest = { balanceAccount = null },
            title = { Text("Сверить баланс: ${account.name}") },
            text = { OutlinedTextField(value, { value = it.filter { char -> char.isDigit() || char == '-' } }, label = { Text("Фактический баланс, ₽") }) },
            confirmButton = { Button(onClick = { viewModel.updateAccountBalance(account, (value.toLongOrNull() ?: 0) * 100); balanceAccount = null }) { Text("Обновить") } },
            dismissButton = { TextButton(onClick = { balanceAccount = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun StrategyDialog(state: com.dasoj.vplus.ui.AppUiState, viewModel: VPlusViewModel, dismiss: () -> Unit) {
    val current = state.strategy
    var step by remember { mutableIntStateOf(0) }
    var type by remember { mutableStateOf(current?.type?.let { runCatching { enumValueOf<StrategyType>(it) }.getOrNull() } ?: StrategyType.EXIT_DEBT_ASAP) }
    var minimum by remember { mutableStateOf(((current?.minimumLivingMonthlyBudget ?: 0) / 100).takeIf { it > 0 }?.toString().orEmpty()) }
    var payoff by remember { mutableStateOf(((current?.comfortMonthlyBudget ?: 0) / 100).takeIf { it > 0 }?.toString().orEmpty()) }
    var afterDebt by remember { mutableStateOf(((current?.postDebtComfortMonthlyBudget ?: 0) / 100).takeIf { it > 0 }?.toString().orEmpty()) }
    var targetDate by remember { mutableStateOf(current?.targetDate?.toString().orEmpty()) }
    var reserve by remember { mutableStateOf(((current?.minimumReserve ?: 0) / 100).takeIf { it > 0 }?.toString().orEmpty()) }
    var preserveGrace by remember { mutableStateOf(current?.preserveGracePeriod ?: true) }
    val minimumValue = minimum.toLongOrNull() ?: 0
    val payoffValue = payoff.toLongOrNull() ?: 0
    val afterDebtValue = afterDebt.toLongOrNull() ?: 0
    val parsedTargetDate = targetDate.takeIf(String::isNotBlank)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val steps = 6
    val canContinue = when (step) {
        0 -> true
        1 -> minimumValue > 0
        2 -> type == StrategyType.EXIT_DEBT_ASAP || payoffValue >= minimumValue
        3 -> afterDebtValue >= minimumValue
        4 -> type != StrategyType.EXIT_DEBT_BY_DATE || parsedTargetDate != null
        else -> true
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (step == steps - 1) "Проверим ваш план" else "Настройка плана · ${step + 1} из $steps") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (step) {
                    0 -> {
                        Text("Что для вас важнее сейчас?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Ответ определит, сколько денег Плюс предложит оставлять на обычную жизнь и сколько направлять на долги.")
                        listOf(
                            StrategyType.EXIT_DEBT_ASAP to "Жить на необходимом минимуме и быстрее выбраться из долгов.",
                            StrategyType.EXIT_DEBT_BY_DATE to "Выбрать дату и проверить, можно ли успеть без нереалистичной экономии.",
                            StrategyType.COMFORT_BUDGET_THEN_DEBT to "Задать посильный месячный бюджет и спокойно направлять остаток на долги.",
                        ).forEach { (option, description) ->
                            Card(onClick = { type = option }, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(type == option, { type = option })
                                    Column {
                                        Text(uiLabel(option), fontWeight = FontWeight.Bold)
                                        Text(description, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        Text("Сколько вам точно нужно на обычную жизнь в месяц?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Не включайте сюда квартиру, кредиты и другие уже добавленные обязательные платежи. Только еда, транспорт и то, без чего нельзя обойтись.")
                        OutlinedTextField(minimum, { minimum = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Необходимый минимум, ₽") })
                        Text("Это защитная граница: Плюс не будет предлагать план ниже неё.", style = MaterialTheme.typography.bodySmall)
                    }
                    2 -> {
                        Text("Сколько готовы тратить в месяц, пока закрываете долги?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (type == StrategyType.EXIT_DEBT_ASAP) {
                            InfoCard("Для быстрого выхода", money(minimumValue * 100), "Вы выбрали максимальную скорость, поэтому бюджет равен необходимому минимуму.")
                        } else {
                            Text("Сумма может быть выше необходимого минимума. Всё, что останется после неё и обязательных платежей, Плюс направит на долги.")
                            OutlinedTextField(payoff, { payoff = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Бюджет на время долгов, ₽") })
                            if (payoffValue in 1 until minimumValue) Text("Сумма не может быть меньше необходимого минимума.", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    3 -> {
                        Text("А сколько хотите тратить после выхода в плюс?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Этот бюджет начнёт действовать после закрытия долгов. Остаток можно будет направлять в накопления.")
                        OutlinedTextField(afterDebt, { afterDebt = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Комфортный бюджет после долгов, ₽") })
                        if (afterDebtValue in 1 until minimumValue) Text("Комфортный бюджет не может быть ниже необходимого минимума.", color = MaterialTheme.colorScheme.error)
                    }
                    4 -> {
                        Text("Есть желаемая дата и неприкосновенный остаток?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            targetDate, { targetDate = it }, Modifier.fillMaxWidth(),
                            label = { Text(if (type == StrategyType.EXIT_DEBT_BY_DATE) "Дата выхода из долгов" else "Желаемая дата выхода из долгов") },
                            supportingText = { Text("Формат: ГГГГ-ММ-ДД${if (type == StrategyType.EXIT_DEBT_BY_DATE) "" else " · можно оставить пустым"}") },
                        )
                        if (targetDate.isNotBlank() && parsedTargetDate == null) Text("Введите дату в формате ГГГГ-ММ-ДД.", color = MaterialTheme.colorScheme.error)
                        OutlinedTextField(reserve, { reserve = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Неприкосновенный остаток, ₽") })
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(preserveGrace, { preserveGrace = it })
                            Text("По возможности сохранять льготный период кредиток")
                        }
                    }
                    else -> {
                        Text("Вот как Плюс будет помогать вам:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        InfoCard("Цель", uiLabel(type))
                        InfoCard("Необходимый минимум", money(minimumValue * 100), "Ниже этой суммы план опускаться не будет.")
                        InfoCard("Пока есть долги", money((if (type == StrategyType.EXIT_DEBT_ASAP) minimumValue else payoffValue) * 100), "Остаток после обязательных платежей пойдёт на погашение.")
                        InfoCard("После выхода в плюс", money(afterDebtValue * 100), "Этот уровень трат станет новым ориентиром.")
                        parsedTargetDate?.let { InfoCard("Желаемая дата", it.toString(), "Плюс покажет, реалистична ли она.") }
                        Text("План можно изменить в любой момент.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            if (step == steps - 1) {
                Button(onClick = {
                    viewModel.saveStrategy(
                        type = type,
                        targetDate = parsedTargetDate,
                        minimumLivingBudget = minimumValue.takeIf { it > 0 }?.times(100),
                        payoffBudget = (if (type == StrategyType.EXIT_DEBT_ASAP) minimumValue else payoffValue).takeIf { it > 0 }?.times(100),
                        postDebtComfortBudget = afterDebtValue.takeIf { it > 0 }?.times(100),
                        minimumReserve = reserve.toLongOrNull()?.takeIf { it > 0 }?.times(100),
                        preserveGrace = preserveGrace,
                        unexpectedReserveFixed = null,
                        unexpectedReservePercentBasisPoints = null,
                        unexpectedReserveBasedOnHistory = false,
                    )
                    dismiss()
                }) { Text("Сохранить план") }
            } else {
                Button(onClick = { step++ }, enabled = canContinue) { Text("Дальше") }
            }
        },
        dismissButton = {
            if (step > 0) TextButton(onClick = { step-- }) { Text("Назад") }
            else TextButton(onClick = dismiss) { Text("Отмена") }
        },
    )
}

@Composable
fun PurchaseScreen(viewModel: VPlusViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val assessment by viewModel.assessment.collectAsStateWithLifecycle()
    var amount by remember { mutableStateOf("") }
    var source by remember(state.accounts, state.cards) { mutableStateOf((state.accounts.firstOrNull()?.id ?: state.cards.firstOrNull()?.id).orEmpty()) }
    var category by remember { mutableStateOf(ExpenseCategory.OTHER) }
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    var comment by remember { mutableStateOf("") }
    var showDetails by remember { mutableStateOf(false) }
    Screen("Проверка покупки") {
        Text("Укажите сумму и способ оплаты. Плюс проверит, останутся ли деньги на обязательные платежи.")
        OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Сумма, ₽") })
        Text("Категория: ${uiLabel(category)}")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExpenseCategory.entries.take(8).forEach { FilterChip(category == it, { category = it }, label = { Text(uiLabel(it)) }) }
        }
        Text("Источник оплаты")
        (
            state.accounts.map { it.id to "${it.name} · свои деньги: ${money(it.balance)}" } +
                state.cards.map { it.id to "${it.name} · кредитка, доступно: ${money(it.availableLimit)}" }
            ).forEach {
            Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(source == it.first, { source = it.first }); Text(it.second) }
        }
        if (state.accounts.isEmpty() && state.cards.isEmpty()) Text("Сначала добавьте счёт или кредитку в разделе «Деньги».", color = MaterialTheme.colorScheme.error)
        TextButton(onClick = { showDetails = !showDetails }) { Text(if (showDetails) "Скрыть подробности" else "Добавить дату или комментарий") }
        if (showDetails) {
            OutlinedTextField(dateText, { dateText = it }, Modifier.fillMaxWidth(), label = { Text("Дата: ГГГГ-ММ-ДД") })
            OutlinedTextField(comment, { comment = it }, Modifier.fillMaxWidth(), label = { Text("Комментарий") })
        }
        Button(onClick = { viewModel.assessPurchase((amount.toLongOrNull() ?: 0) * 100, category, source, runCatching { LocalDate.parse(dateText) }.getOrDefault(LocalDate.now()), comment) }, enabled = amount.toLongOrNull() != null && source.isNotBlank()) { Text("Проверить последствия") }
        assessment?.let {
            InfoCard(uiLabel(it.assessment), it.explanation, "К концу прогноза денег изменится на ${money(it.endBalanceImpact)} · долг изменится на ${money(it.creditDebtImpact)}")
            it.afterStrategy?.let { plan ->
                InfoCard("После покупки", "На месяц останется ${money(plan.remainingForMonth)}", "Это около ${money(plan.remainingPerDay)} в день · выход из долгов: ${plan.estimatedDebtFreeDate ?: "пока не рассчитывается"}")
                if (it.usesCreditMoney) {
                    Text(
                        if (it.assessment == PurchaseAssessment.SAFE) {
                            "Покупка будет оплачена кредиткой. Это уже учтено в плане и дневной норме."
                        } else {
                            "Вы платите кредитными деньгами: долг увеличится."
                        },
                        color = if (it.assessment == PurchaseAssessment.SAFE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
                Text(if (plan.mandatoryPaymentsCovered) "Обязательные платежи по-прежнему покрываются." else "Покупка создаёт нехватку на обязательные платежи.", color = if (plan.mandatoryPaymentsCovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
            Button(onClick = { viewModel.confirmAssessedPurchase((amount.toLongOrNull() ?: 0) * 100, category, source, runCatching { LocalDate.parse(dateText) }.getOrDefault(LocalDate.now()), comment) }) { Text("Купить осознанно") }
            OutlinedButton(onClick = { viewModel.deferPurchase((amount.toLongOrNull() ?: 0) * 100, category, source) }) { Text("Отложить / добавить в хотелки") }
            if (it.gracePeriodAtRisk) Text("Покупка создаёт риск льготного периода.", color = MaterialTheme.colorScheme.error)
        }
        if (state.wishlist.isNotEmpty()) {
            Text("Хотелки", style = MaterialTheme.typography.titleMedium)
            state.wishlist.take(5).forEach { item ->
                InfoCard(item.name, money(item.amount), runCatching { uiLabel(enumValueOf<ExpenseCategory>(item.category)) }.getOrDefault(item.category))
            }
        }
    }
}

@Composable
fun PlansScreen(viewModel: VPlusViewModel) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val eveningPlans by viewModel.eveningPlans.collectAsStateWithLifecycle()
    val warnings by viewModel.planningWarnings.collectAsStateWithLifecycle()
    val todayPlan = eveningPlans.firstOrNull { it.date == LocalDate.now() }
    var title by remember { mutableStateOf("") }
    var minimumAction by remember(todayPlan) { mutableStateOf(todayPlan?.minimumAction ?: "25 минут") }
    var eveningBudget by remember(todayPlan) { mutableStateOf(((todayPlan?.eveningBudget ?: 0) / 100).toString()) }
    var selectedEveningTask by remember(todayPlan) { mutableStateOf(todayPlan?.primaryTaskId) }
    var selectedSecondTask by remember(todayPlan) { mutableStateOf(todayPlan?.secondaryTaskId) }
    var showTaskDialog by remember { mutableStateOf(false) }
    Screen("Планы") {
        InfoCard("Будний вечер", if (todayPlan?.primaryDone == true) "День спасён" else "1–2 дела перед отдыхом", "Выберите маленькое минимальное действие. Вечерний бюджет связан с дневным лимитом.")
        tasks.filter { it.status != TaskStatus.DONE.name }.take(5).forEach {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selectedEveningTask == it.id, { selectedEveningTask = it.id }); Text(it.title, Modifier.weight(1f))
                Checkbox(selectedSecondTask == it.id, { checked -> selectedSecondTask = if (checked && it.id != selectedEveningTask) it.id else null })
            }
        }
        OutlinedTextField(minimumAction, { minimumAction = it }, Modifier.fillMaxWidth(), label = { Text("Минимальное действие") })
        OutlinedTextField(eveningBudget, { eveningBudget = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Вечерний бюджет, ₽") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.saveEveningPlan(selectedEveningTask, selectedSecondTask, minimumAction, (eveningBudget.toLongOrNull() ?: 0) * 100) }) { Text("Сохранить вечер") }
            if (todayPlan != null && !todayPlan.primaryDone) OutlinedButton(onClick = { viewModel.saveEveningPlan(todayPlan.primaryTaskId, todayPlan.secondaryTaskId, todayPlan.minimumAction, todayPlan.eveningBudget, true, todayPlan.secondaryDone) }) { Text("Минимум выполнен") }
        }
        Button(onClick = { showTaskDialog = true }) { Text("Создать задачу") }
        Text("План выходных", style = MaterialTheme.typography.titleLarge)
        warnings.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(TaskStatus.BACKLOG, TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE).forEach { status ->
                TaskColumn(status, tasks.filter { it.status == status.name }, viewModel)
            }
        }
    }
    if (showTaskDialog) TaskCreateDialog(viewModel) { showTaskDialog = false }
}

@Composable
private fun TaskCreateDialog(viewModel: VPlusViewModel, dismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var estimate by remember { mutableStateOf("30") }
    var date by remember { mutableStateOf("") }
    var done by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TaskType.OTHER) }
    var importance by remember { mutableStateOf(TaskImportance.NORMAL) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Новая задача") },
        text = { Column(Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Название") })
            OutlinedTextField(estimate, { estimate = it.filter(Char::isDigit) }, label = { Text("Оценка, минут") })
            OutlinedTextField(date, { date = it }, label = { Text("Дата или пусто: ГГГГ-ММ-ДД") })
            OutlinedTextField(done, { done = it }, label = { Text("Как понять, что задача готова") })
            Row(Modifier.horizontalScroll(rememberScrollState())) { TaskType.entries.forEach { FilterChip(type == it, { type = it }, label = { Text(uiLabel(it)) }) } }
            Row(Modifier.horizontalScroll(rememberScrollState())) { TaskImportance.entries.forEach { FilterChip(importance == it, { importance = it }, label = { Text(uiLabel(it)) }) } }
        } },
        confirmButton = { Button(onClick = { viewModel.addTask(title, type, importance, estimate.toIntOrNull(), date.takeIf(String::isNotBlank)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, done.takeIf(String::isNotBlank)); dismiss() }, enabled = title.isNotBlank()) { Text("Создать") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Отмена") } },
    )
}

@Composable
private fun TaskColumn(status: TaskStatus, tasks: List<TaskEntity>, viewModel: VPlusViewModel) {
    Card(Modifier.width(240.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(uiLabel(status), fontWeight = FontWeight.Bold)
            tasks.forEach { task ->
                ElevatedCard {
                    Column(Modifier.padding(10.dp)) {
                        Text(task.title)
                        if (task.movedCount >= 3) Text("Часто переносится", color = MaterialTheme.colorScheme.error)
                        Row {
                            if (status != TaskStatus.DONE) TextButton(onClick = { viewModel.moveTask(task, TaskStatus.DONE) }) { Text("Готово") }
                            if (status == TaskStatus.BACKLOG) TextButton(onClick = { viewModel.moveTask(task, TaskStatus.TODO) }) { Text("В план") }
                            if (status == TaskStatus.TODO) TextButton(onClick = { viewModel.moveTask(task, TaskStatus.IN_PROGRESS) }) { Text("Начать") }
                            if (status == TaskStatus.IN_PROGRESS) TextButton(onClick = { viewModel.moveTask(task, TaskStatus.MOVED) }) { Text("Перенести") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(viewModel: VPlusViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val projection = state.projection
    val weekly = viewModel.weeklyReport()
    val monthReport = viewModel.monthlyReport()
    val today = LocalDate.now()
    val nextIncomeDate = state.incomes.filter { !it.isReceived && it.date >= today && it.confidence == IncomeConfidence.GUARANTEED.name }.minOfOrNull { it.date }
    fun horizonValue(date: LocalDate?): Long? = date?.let { target -> projection?.dailyProjections?.lastOrNull { it.date <= target }?.projectedEndBalance }
    val monthly = projection?.dailyProjections?.groupBy { YearMonth.from(it.date) }?.mapValues { it.value.last() }.orEmpty()
    var scenario by remember { mutableIntStateOf(0) }
    var showCalculation by remember { mutableStateOf(false) }
    Screen("Разбор плана") {
        state.strategyProgress?.let { plan ->
            Text("Сравните варианты", style = MaterialTheme.typography.titleLarge)
            Text("Плюс пересчитывает дату выхода из долгов в зависимости от выбранного уровня трат. Это прогноз по введённым доходам и платежам, а не обещание накоплений.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(scenario == 0, { scenario = 0 }, label = { Text("Текущий план") }, modifier = Modifier.weight(1f))
                FilterChip(scenario == 1, { scenario = 1 }, label = { Text("Хочу тратить") }, modifier = Modifier.weight(1f))
                FilterChip(scenario == 2, { scenario = 2 }, label = { Text("Минимум") }, modifier = Modifier.weight(1f))
            }
            val scenarioBudget = when (scenario) {
                1 -> plan.preferredMonthlySpending
                2 -> plan.minimumMonthlySpending
                else -> plan.plannedMonthlySpending
            }
            val scenarioDate = when (scenario) {
                1 -> plan.preferredBudgetDebtFreeDate
                2 -> plan.minimumBudgetDebtFreeDate
                else -> plan.estimatedDebtFreeDate
            }
            InfoCard(
                when (scenario) {
                    1 -> "Если тратить желаемую сумму"
                    2 -> "Если временно жить на минимуме"
                    else -> "Если следовать текущему плану"
                },
                "${money(scenarioBudget)} в месяц",
                "Оценочная дата выхода из долгов: ${scenarioDate ?: "пока не рассчитывается"}",
            )
            InfoCard(
                "Что происходит сейчас",
                "${money(plan.spentThisMonth)} потрачено в этом месяце",
                "По текущему плану осталось ${money(plan.remainingForMonth)} · в среднем ${money(plan.remainingPerDay)} на день.",
            )
            if (plan.targetFeasible != false && plan.spendingReductionNeeded > 0) {
                InfoCard("Почему бюджет ниже желаемого", "Нужно временно сократить траты на ${money(plan.spendingReductionNeeded)} в месяц", "Иначе дата выхода из долгов сдвинется с ${plan.targetDebtFreeDate} на ${plan.preferredBudgetDebtFreeDate}.")
                plan.preferredBudgetDebtFreeDate?.let { date ->
                    OutlinedButton(onClick = { viewModel.moveDebtFreeTargetTo(date) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Оставить желаемый бюджет и перенести цель на $date")
                    }
                }
            }
            if (plan.targetFeasible == false && plan.minimumBudgetDebtFreeDate != null) {
                InfoCard(
                    "Текущая дата слишком ранняя",
                    plan.requiredMonthlySpendingForTarget?.let { "Для неё нужен бюджет не больше ${money(it)}" }
                        ?: "Даже без новых трат доходов не хватит",
                    plan.requiredMonthlySpendingForTarget?.let {
                        "Это на ${money(plan.minimumSpendingGapForTarget)} ниже вашего необходимого минимума. Безопаснее перенести дату на ${plan.minimumBudgetDebtFreeDate}."
                    } ?: "Ближайший реалистичный ориентир при необходимом минимуме: ${plan.minimumBudgetDebtFreeDate}.",
                )
                Button(onClick = { viewModel.moveDebtFreeTargetTo(plan.minimumBudgetDebtFreeDate) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Принять дату ${plan.minimumBudgetDebtFreeDate}")
                }
            }
            InfoCard(
                "На ближайшие 30 дней",
                if (plan.mandatoryPaymentsCovered) "Обязательные платежи покрываются" else "Не хватает на обязательные платежи",
                "Ожидаемые подтверждённые доходы ${money(plan.guaranteedIncomeNext30Days)} · обязательные платежи ${money(plan.mandatoryPaymentsNext30Days)}.",
            )
        }
        weekly?.let {
            Text("Что было на этой неделе", style = MaterialTheme.typography.titleLarge)
            InfoCard("Необязательные покупки", money(it.actualDiscretionary), "Всего записано расходов: ${money(it.totalExpenses)}")
            InfoCard("Долг по введённым событиям", "${money(it.debtStart)} → ${money(it.debtEnd)}", "Показывает изменение долга с учётом записанных покупок и платежей.")
        }
        monthReport?.overrunCategories?.takeIf { it.isNotEmpty() }?.let { categories ->
            InfoCard("Где траты выше обычного", categories.joinToString { uiLabel(it) }, "Эти категории заметно выше среднего среди ваших расходов текущего месяца.")
        }
        projection?.riskFlags?.takeIf { it.isNotEmpty() }?.let { risks ->
            InfoCard("Что стоит проверить", risks.joinToString("\n") { "• ${uiLabel(it)}" }, "После обновления данных Плюс автоматически пересчитает план.")
        }
        TextButton(onClick = { showCalculation = !showCalculation }) {
            Text(if (showCalculation) "Скрыть подробный расчёт" else "Как получился прогноз?")
        }
        if (showCalculation) {
            InfoCard(
                "Как читать цифры ниже",
                "Это расчётный остаток после уже введённых событий",
                "Он учитывает известные доходы, платежи, проценты и покупки. Новые незаписанные траты в него не входят, поэтому это не гарантированная сумма накоплений.",
            )
            InfoCard("Перед ближайшим доходом", money(horizonValue(nextIncomeDate)), nextIncomeDate?.let { "Расчёт на $it" } ?: "Гарантированный будущий доход не задан")
            InfoCard("В конце текущего месяца", money(horizonValue(YearMonth.now().atEndOfMonth())), "После всех известных событий месяца.")
            Text("Расчёт по месяцам", style = MaterialTheme.typography.titleLarge)
            monthly.forEach { (month, day) ->
                InfoCard(month.toString(), money(day.projectedEndBalance), "Расчётный общий результат · долг ${money(day.totalDebt)}")
            }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: VPlusViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val backupText by viewModel.backupText.collectAsStateWithLifecycle()
    var showBackup by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setNotifications(true)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importBackup)
    }
    Screen("Настройки") {
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Уведомления", fontWeight = FontWeight.Bold); Text("Платежи, риски, вечер и выходные") }
                Switch(settings.notificationsEnabled, { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.setNotifications(enabled)
                    }
                })
            }
        }
        InfoCard("Хранение", "Локальная база Room", "Финансовые данные не отправляются на сервер.")
        SettingSwitch("Платежи и льготный период", settings.paymentNotifications, viewModel::setPaymentNotifications)
        SettingSwitch("Финансовые риски", settings.riskNotifications, viewModel::setRiskNotifications)
        SettingSwitch("Вечер и выходные", settings.planningNotifications, viewModel::setPlanningNotifications)
        SettingSwitch("Недельные и месячные отчёты", settings.reportNotifications, viewModel::setReportNotifications)
        SettingSwitch("Учитывать ожидаемые доходы в плане", settings.expectedIncomeAllowed, viewModel::setExpectedIncomeAllowed)
        OutlinedButton(onClick = { viewModel.setOnboardingCompleted(false) }) { Text("Показать обучение ещё раз") }
        Button(onClick = { exportLauncher.launch("vplus-backup-${LocalDate.now()}.json") }) { Text("Экспорт JSON в файл") }
        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) { Text("Импорт JSON из файла") }
        TextButton(onClick = { viewModel.exportBackup(); showBackup = true }) { Text("Показать JSON вручную") }
        if (backupText.isNotBlank()) Text(backupText.take(160))
    }
    if (showBackup) AlertDialog(
        onDismissRequest = { showBackup = false },
        title = { Text("JSON импорт / экспорт") },
        text = { OutlinedTextField(importText.ifBlank { backupText }, { importText = it }, Modifier.fillMaxWidth().height(280.dp), label = { Text("Резервная копия") }) },
        confirmButton = { Button(onClick = { viewModel.importBackup(importText); showBackup = false }, enabled = importText.isNotBlank()) { Text("Импортировать") } },
        dismissButton = { TextButton(onClick = { showBackup = false }) { Text("Закрыть") } },
    )
}

@Composable
private fun SettingSwitch(title: String, checked: Boolean, change: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f))
            Switch(checked, change)
        }
    }
}
