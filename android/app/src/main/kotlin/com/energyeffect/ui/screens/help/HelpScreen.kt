package com.energyeffect.ui.screens.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.repository.AssistantRepository
import com.energyeffect.data.prefs.SessionStore
import com.energyeffect.shared.dto.AssistantResponse
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoPrimaryButton
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Свободный вопрос разбирает сервер; карточки ниже работают и без сети. */
@Composable
fun HelpScreen(
    onOpenMenu: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenQuiz: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenReference: () -> Unit,
    onOpenNotifications: () -> Unit,
    onLogin: () -> Unit,
    viewModel: HelpViewModel = hiltViewModel(),
) {
    val focusManager = LocalFocusManager.current
    val topics = listOf(
        HelpTopic(
            "Как начать аудит комнаты?",
            "На экране «Дом» тапните по комнате в макете, затем нажмите «Проверить». " +
                "Внутри выбирайте меры — расход комнаты будет падать.",
            "Открыть дом" to onOpenMenu,
        ),
        HelpTopic(
            "Что значит «3 198 Br в год»?",
            "Это примерный счёт за электричество всего дома за год: 12 394 кВт·ч " +
                "умножены на тариф 0,2581 Br/кВт·ч (Минскэнерго). Валюта — белорусские рубли.",
        ),
        HelpTopic(
            "Что такое бюджет и комфорт?",
            "Бюджет — сколько денег можно потратить на меры в комнате. Комфорт — " +
                "сколько неудобств вы готовы терпеть. Если кнопка не нажимается, значит " +
                "закончился бюджет или комфорт.",
            "Открыть аудит" to onOpenSimulator,
        ),
        HelpTopic(
            "Где мои монеты, XP и уровень?",
            "На экране «Дом» под макетом есть три плашки: XP, монеты и джокеры. " +
                "Подробная статистика и достижения — в разделе «Профиль».",
            "Открыть профиль" to onOpenProfile,
        ),
        HelpTopic(
            "Как отвечать на вопросы?",
            "Вкладка «Играть» → выберите тему и сложность → 10 вопросов. " +
                "Правильные ответы дают XP и монеты.",
            "Открыть викторину" to onOpenQuiz,
        ),
        HelpTopic(
            "Что такое «Повторение ошибок»?",
            "Вопросы, где вы ошиблись, возвращаются через некоторое время — так они " +
                "запоминаются надёжнее. Повторение тоже даёт XP.",
            "Открыть повторение" to onOpenReview,
        ),
        HelpTopic(
            "Зачем джокеры?",
            "Джокер помогает в викторине: убрать два неверных ответа или взять подсказку. " +
                "Покупаются за монеты в магазине джокеров на экране «Дом».",
        ),
        HelpTopic(
            "Что такое серия дней?",
            "Если заходить и выполнять ежедневный вызов каждый день, растёт серия. " +
                "Пропустили день — серия начинается заново.",
        ),
        HelpTopic(
            "Как найти тему, прибор или меру?",
            "Вкладка «Поиск»: фильтры по теме, типу и сложности плюс ключевые слова.",
            "Открыть поиск" to onOpenSearch,
        ),
        HelpTopic(
            "Что такое класс энергоэффективности?",
            "Маркировка от A+++ до G: чем больше плюсов, тем меньше прибор тратит " +
                "электричества при той же работе. Расшифровка — в справочнике.",
            "Открыть справочник" to onOpenReference,
        ),
        HelpTopic(
            "Откуда берутся цифры расхода?",
            "Из мощности прибора и среднего времени работы в сутки, с учётом " +
                "режима ожидания. Это оценка, а не показания вашего счётчика.",
        ),
        HelpTopic(
            "Как выйти из аккаунта?",
            "Раздел «Профиль» → кнопка «Выйти из аккаунта» в самом низу.",
            "Открыть профиль" to onOpenProfile,
        ),
    )

    val response = viewModel.response
    val openScreen: (() -> Unit)? = when (response?.action) {
        "simulator" -> onOpenSimulator
        "quiz" -> onOpenQuiz
        "review" -> onOpenReview
        "profile" -> onOpenProfile
        "search" -> onOpenSearch
        "reference" -> onOpenReference
        "notifications" -> onOpenNotifications
        else -> null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Спросите своими словами или выберите готовый вопрос ниже.",
                style = MaterialTheme.typography.bodyMedium,
                color = EcoColors.TextSecondary,
            )
        }

        item {
            EcoCard {
                if (viewModel.isGuest) {
                    Text(
                        "Помощник доступен после входа",
                        style = MaterialTheme.typography.titleMedium,
                        color = EcoColors.TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Гостевой режим только показывает приложение. " +
                            "Войдите или зарегистрируйтесь, чтобы задать вопрос помощнику.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    EcoPrimaryButton(
                        text = "Войти",
                        onClick = { viewModel.leaveGuest(onLogin) },
                    )
                } else {
                    Text(
                        "Спросить помощника",
                        style = MaterialTheme.typography.titleMedium,
                        color = EcoColors.TextPrimary,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = viewModel.question,
                        onValueChange = { viewModel.updateQuestion(it) },
                        placeholder = { Text("Например: где мои монеты?") },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EcoColors.Accent,
                            unfocusedBorderColor = EcoColors.Stroke,
                            focusedContainerColor = EcoColors.SurfaceRaised,
                            unfocusedContainerColor = EcoColors.SurfaceRaised,
                            focusedTextColor = EcoColors.TextPrimary,
                            unfocusedTextColor = EcoColors.TextPrimary,
                            focusedPlaceholderColor = EcoColors.TextMuted,
                            unfocusedPlaceholderColor = EcoColors.TextMuted,
                            cursorColor = EcoColors.Accent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    EcoPrimaryButton(
                        text = if (viewModel.loading) "Думаю…" else "Спросить",
                        enabled = !viewModel.loading && viewModel.question.isNotBlank(),
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.ask()
                        },
                    )
                    viewModel.error?.let { error ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        if (response != null) {
            item {
                EcoCard(glow = EcoColors.Emerald) {
                    Text(
                        "Ответ помощника",
                        style = MaterialTheme.typography.titleMedium,
                        color = EcoColors.TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        response.answer ?: if (response.sources.isNotEmpty()) {
                            "Модель сейчас недоступна. Вот что нашлось в базе знаний:"
                        } else {
                            "Не нашёл ответа. Спросите про энергию или выберите готовый вопрос ниже."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = EcoColors.TextPrimary,
                    )
                    if (openScreen != null) {
                        TextButton(
                            onClick = openScreen,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                        ) {
                            Text(actionLabel(response.action), color = EcoColors.Accent)
                        }
                    }
                    if (response.sources.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Источники",
                            style = MaterialTheme.typography.labelLarge,
                            color = EcoColors.TextMuted,
                        )
                        response.sources.take(3).forEach { source ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "• ${source.topicTitle ?: "База знаний"}: ${source.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EcoColors.TextSecondary,
                            )
                            if (response.answer == null) {
                                source.explanation?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EcoColors.TextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        items(topics) { topic ->
            EcoCard {
                Text(
                    topic.question,
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    topic.answer,
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
                topic.action?.let { (label, onClick) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onClick,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                        ) {
                            Text(label, color = EcoColors.Accent)
                        }
                    }
                }
            }
        }
    }
}

private fun actionLabel(action: String?): String = when (action) {
    "simulator" -> "Открыть аудит"
    "quiz" -> "Открыть викторину"
    "review" -> "Открыть повторение"
    "profile" -> "Открыть профиль"
    "search" -> "Открыть поиск"
    "reference" -> "Открыть справочник"
    "notifications" -> "Открыть уведомления"
    else -> "Открыть"
}

@HiltViewModel
class HelpViewModel @Inject constructor(
    private val assistant: AssistantRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    val isGuest: Boolean = sessionStore.isGuest()

    fun leaveGuest(onDone: () -> Unit) {
        viewModelScope.launch {
            sessionStore.clear()
            onDone()
        }
    }

    var question by mutableStateOf("")
        private set

    var response by mutableStateOf<AssistantResponse?>(null)
        private set

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    fun updateQuestion(value: String) {
        question = value
        error = null
    }

    fun ask() {
        val text = question.trim()
        if (text.length < 2 || loading) return
        viewModelScope.launch {
            loading = true
            error = null
            runCatching { assistant.ask(text) }
                .onSuccess { response = it }
                .onFailure { error = it.friendlyMessage() }
            loading = false
        }
    }
}

private data class HelpTopic(
    val question: String,
    val answer: String,
    val action: Pair<String, () -> Unit>? = null,
)
