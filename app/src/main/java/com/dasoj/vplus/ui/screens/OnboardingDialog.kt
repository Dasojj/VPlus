package com.dasoj.vplus.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingDialog(finish: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    val pages = listOf(
        Triple(
            "Начнём с простого",
            "Чтобы получить первый прогноз, добавьте счёт или наличные, ближайший доход и обязательные платежи.",
            "Необязательные поля можно оставить пустыми. Точность прогноза будет расти по мере заполнения."
        ),
        Triple(
            "Кредитка без банковского языка",
            "Обычно достаточно указать лимит, текущий долг, день выписки и дату ближайшего платежа.",
            "Сумма ближайшего платежа и минимальный платёж появляются после выписки. Добавляйте их только когда банк уже сообщил значения."
        ),
        Triple(
            "Что смотреть каждый день",
            "Сначала настройте «Мой план»: необходимый минимум, бюджет на время погашения долгов и желаемую дату выхода в плюс.",
            "На главной видно общий минус, остаток бюджета и реалистичную дату. Перед заметной тратой нажмите «Проверить покупку»."
        ),
    )
    val current = pages[page]
    AlertDialog(
        onDismissRequest = finish,
        title = { Text(current.first) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(current.second, style = MaterialTheme.typography.bodyLarge)
                Card(Modifier.fillMaxWidth()) {
                    Text(current.third, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                }
                Text("${page + 1} из ${pages.size}", style = MaterialTheme.typography.labelMedium)
            }
        },
        confirmButton = {
            Button(onClick = { if (page == pages.lastIndex) finish() else page++ }) {
                Text(if (page == pages.lastIndex) "Начать" else "Дальше")
            }
        },
        dismissButton = { TextButton(onClick = finish) { Text("Пропустить") } },
    )
}
