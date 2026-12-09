package com.energyeffect.ui.screens.quiz

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.repository.AnswerResult
import com.energyeffect.data.repository.EngagementRepository
import com.energyeffect.data.repository.QuizRepository
import com.energyeffect.data.repository.StatsRepository
import com.energyeffect.shared.dto.AnswerOptionDto
import com.energyeffect.shared.dto.AnswerResultDto
import com.energyeffect.shared.dto.FinishSessionResponse
import com.energyeffect.shared.dto.QuestionDto
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoPrimaryButton
import com.energyeffect.ui.components.EcoProgressBar
import com.energyeffect.ui.components.StatPill
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun QuizScreen(
    onFinished: () -> Unit,
    viewModel: QuizViewModel = hiltViewModel(),
) {
    val state = viewModel.state

    when (state) {
        is QuizState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = EcoColors.Accent)
        }

        is QuizState.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.message, color = EcoColors.Danger)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Назад",
                    color = EcoColors.Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onFinished)
                        .padding(12.dp),
                )
            }
        }

        is QuizState.Playing -> {
            val question = state.questions.getOrNull(state.index)
            if (state.finished || question == null) {
                QuizResultView(state, viewModel, onFinished)
            } else {
                QuestionView(state, question, viewModel, onFinished)
            }
        }
    }
}

@Composable
private fun QuestionView(
    state: QuizState.Playing,
    question: QuestionDto,
    viewModel: QuizViewModel,
    onFinished: () -> Unit,
) {
    val options = remember(state.index, question.id, state.hiddenOptions) {
        question.options.filter { it.id !in state.hiddenOptions }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Вопрос ${state.index + 1} из ${state.questions.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = EcoColors.TextSecondary,
                )
                StatPill(
                    icon = Icons.Rounded.Timer,
                    value = "${state.secondsLeft} с",
                    tint = if (state.secondsLeft <= 5) EcoColors.Danger else EcoColors.Azure,
                )
            }

            Spacer(Modifier.height(8.dp))
            EcoProgressBar(progress = state.progress)

            Spacer(Modifier.height(16.dp))

            EcoCard {
                Text(
                    "${question.topicTitle} · ${question.categoryTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = EcoColors.Accent,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    question.text,
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
                if (question.questionType == "NUMERIC") {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Введите число (допуск ±${question.numericTolerance ?: 0.01})",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.numericInput,
                        onValueChange = { viewModel.setNumeric(it) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EcoColors.Accent,
                            unfocusedBorderColor = EcoColors.Stroke,
                            focusedTextColor = EcoColors.TextPrimary,
                            unfocusedTextColor = EcoColors.TextPrimary,
                            cursorColor = EcoColors.Accent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            options.forEach { option ->
                OptionCard(
                    option = option,
                    state = state,
                    onClick = { viewModel.select(option.id) },
                )
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JokerButton(
                    label = "50/50 · ${state.jokersLeft}",
                    icon = Icons.Rounded.Bolt,
                    enabled = state.jokersLeft > 0 &&
                        question.options.size > 2 &&
                        state.hiddenOptions.isEmpty() &&
                        state.result == null &&
                        !state.jokerBusy,
                    onClick = { viewModel.useFiftyFifty() },
                )
                JokerButton(
                    label = "Пропустить",
                    icon = Icons.Rounded.SkipNext,
                    enabled = state.jokersLeft > 0 && state.result == null,
                    onClick = { viewModel.skip() },
                )
            }

            state.jokerError?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = EcoColors.Danger)
            }

            state.result?.let { result ->
                Spacer(Modifier.height(14.dp))
                ResultCard(result)
            }
        }

        Spacer(Modifier.height(12.dp))

        if (state.result != null) {
            EcoPrimaryButton(
                text = when {
                    state.finishing -> "Завершаем…"
                    state.index + 1 >= state.questions.size -> "Завершить"
                    else -> "Следующий вопрос"
                },
                enabled = !state.finishing,
                onClick = { viewModel.next() },
            )
            state.finishError?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = EcoColors.Danger, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            EcoPrimaryButton(
                text = "Ответить",
                enabled = state.selectedOptionIds.isNotEmpty() ||
                    (question.questionType == "NUMERIC" && state.numericInput.isNotBlank()),
                onClick = { viewModel.confirm() },
            )
        }
    }
}

@Composable
private fun ResultCard(result: AnswerResultDto) {
    val accent = if (result.isCorrect) EcoColors.Accent else EcoColors.Danger
    EcoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (result.isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                contentDescription = null,
                tint = accent,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (result.isCorrect) "Верно! +${result.pointsAwarded} очков" else "Неверно",
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
        }
        if (!result.isCorrect) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Правильный вариант отмечен зелёным.",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
        }
        result.explanation?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(8.dp))
            Text("Разбор: $it", style = MaterialTheme.typography.bodyMedium, color = EcoColors.TextPrimary)
        }
    }
}

@Composable
private fun OptionCard(
    option: AnswerOptionDto,
    state: QuizState.Playing,
    onClick: () -> Unit,
) {
    val result = state.result
    val isSelected = option.id in state.selectedOptionIds

    val container = when {
        result == null -> EcoColors.SurfaceRaised
        option.id in result.correctOptionIds -> EcoColors.Accent.copy(alpha = 0.14f)
        isSelected -> EcoColors.Danger.copy(alpha = 0.12f)
        else -> EcoColors.Surface
    }
    val border = when {
        result == null -> if (isSelected) EcoColors.Accent else EcoColors.Stroke
        option.id in result.correctOptionIds -> EcoColors.Accent
        isSelected -> EcoColors.Danger
        else -> EcoColors.Stroke
    }
    val shape = RoundedCornerShape(12.dp)

    Box(
        Modifier
            .fillMaxWidth()
            .background(container, shape)
            .border(1.dp, border, shape)
            .clickable(enabled = result == null, onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = option.text,
                style = MaterialTheme.typography.bodyLarge,
                color = EcoColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            if (result != null && option.id in result.correctOptionIds) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Правильный ответ",
                    tint = EcoColors.Accent,
                    modifier = Modifier.size(20.dp),
                )
            } else if (result == null && isSelected) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Выбрано",
                    tint = EcoColors.Accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun JokerButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (enabled) EcoColors.Azure.copy(alpha = 0.12f) else EcoColors.Surface)
            .border(1.dp, if (enabled) EcoColors.Azure.copy(alpha = 0.5f) else EcoColors.Stroke, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) EcoColors.AzureBright else EcoColors.TextMuted,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) EcoColors.AzureBright else EcoColors.TextMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuizResultView(
    state: QuizState.Playing,
    viewModel: QuizViewModel,
    onFinished: () -> Unit,
) {
    val summary = viewModel.summary

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Викторина завершена",
            style = MaterialTheme.typography.headlineMedium,
            color = EcoColors.TextPrimary,
        )
        Spacer(Modifier.height(16.dp))

        EcoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Очки", style = MaterialTheme.typography.labelSmall, color = EcoColors.TextSecondary)
                    Text(
                        "${summary?.session?.score ?: state.sessionScore}",
                        style = MaterialTheme.typography.displayMedium,
                        color = EcoColors.Accent,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Монеты", style = MaterialTheme.typography.labelSmall, color = EcoColors.TextSecondary)
                    Text(
                        "+${summary?.session?.coinsEarned ?: 0}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = EcoColors.Amber,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Верно ${summary?.session?.correctCount ?: 0} из ${state.questions.size}",
                style = MaterialTheme.typography.bodyMedium,
                color = EcoColors.TextSecondary,
            )
            summary?.player?.let { player ->
                Spacer(Modifier.height(4.dp))
                Text(
                    "Всего ${player.xp} XP · уровень ${player.levelNo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }

        val unlocked = viewModel.unlockedAchievements
        if (unlocked.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Новые достижения", style = MaterialTheme.typography.titleMedium, color = EcoColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            unlocked.forEach {
                Text("• ${it.title}", style = MaterialTheme.typography.bodyMedium, color = EcoColors.Amber)
            }
        }

        Spacer(Modifier.height(20.dp))
        EcoPrimaryButton(text = "Готово", onClick = onFinished)
    }
}

sealed interface QuizState {
    data object Loading : QuizState
    data class Failed(val message: String) : QuizState

    data class Playing(
        val sessionId: Long,
        val questions: List<QuestionDto>,
        val index: Int,
        val selectedOptionIds: List<Long>,
        val numericInput: String,
        val secondsLeft: Int,
        val hiddenOptions: Set<Long>,
        val jokersLeft: Int,
        val result: AnswerResultDto?,
        val sessionScore: Int,
        val finished: Boolean = false,
        val finishing: Boolean = false,
        val finishError: String? = null,
        val jokerBusy: Boolean = false,
        val jokerError: String? = null,
    ) : QuizState {
        val progress: Float
            get() = if (questions.isEmpty()) 0f else (index + 1f) / questions.size
    }
}

@HiltViewModel
class QuizViewModel @Inject constructor(
    private val quizRepository: QuizRepository,
    private val engagementRepository: EngagementRepository,
    private val statsRepository: StatsRepository,
) : ViewModel() {

    var state by mutableStateOf<QuizState>(QuizState.Loading)
        private set

    var summary by mutableStateOf<FinishSessionResponse?>(null)
        private set

    var unlockedAchievements by mutableStateOf<List<com.energyeffect.shared.dto.AchievementDto>>(emptyList())
        private set

    private var questionStartedAt: Long = System.currentTimeMillis()
    private var timerJob: kotlinx.coroutines.Job? = null

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            try {
                val response = quizRepository.activeSession()
                val jokers = runCatching { statsRepository.stats().jokers }.getOrDefault(0)
                state = QuizState.Playing(
                    sessionId = response.session.id,
                    questions = response.questions,
                    index = 0,
                    selectedOptionIds = emptyList(),
                    numericInput = "",
                    secondsLeft = response.questions.firstOrNull()?.timeLimitSec ?: 30,
                    hiddenOptions = emptySet(),
                    jokersLeft = jokers,
                    result = null,
                    sessionScore = 0,
                )
                questionStartedAt = System.currentTimeMillis()
                startTimer()
            } catch (e: Exception) {
                state = QuizState.Failed(e.friendlyMessage())
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val current = state as? QuizState.Playing ?: return@launch
                if (current.result != null) return@launch
                val left = current.secondsLeft - 1
                state = current.copy(secondsLeft = left)
                if (left <= 0) {
                    confirm()
                    return@launch
                }
            }
        }
    }

    fun select(optionId: Long) {
        val current = state as? QuizState.Playing ?: return
        if (current.result != null) return
        val multi = current.questions.getOrNull(current.index)?.questionType == "MULTI_CHOICE"
        val selected = when {
            !multi -> listOf(optionId)
            optionId in current.selectedOptionIds -> current.selectedOptionIds - optionId
            else -> current.selectedOptionIds + optionId
        }
        state = current.copy(
            selectedOptionIds = selected,
            jokerError = null,
        )
    }

    fun setNumeric(value: String) {
        val current = state as? QuizState.Playing ?: return
        state = current.copy(numericInput = value)
    }

    fun useFiftyFifty() {
        val current = state as? QuizState.Playing ?: return
        if (current.jokersLeft <= 0 || current.hiddenOptions.isNotEmpty() ||
            current.result != null || current.jokerBusy
        ) {
            return
        }
        val question = current.questions.getOrNull(current.index) ?: return
        state = current.copy(jokerBusy = true, jokerError = null)
        viewModelScope.launch {
            runCatching { engagementRepository.fiftyFifty(question.id) }
                .onSuccess { result ->
                    val playing = state as? QuizState.Playing ?: return@onSuccess
                    val hidden = result.hiddenOptionIds.toSet()
                    state = playing.copy(
                        hiddenOptions = hidden,
                        jokersLeft = result.jokers,
                        jokerBusy = false,
                        selectedOptionIds = playing.selectedOptionIds.filter { it !in hidden },
                    )
                }
                .onFailure { e ->
                    val playing = state as? QuizState.Playing ?: return@onFailure
                    state = playing.copy(jokerBusy = false, jokerError = e.friendlyMessage())
                }
        }
    }

    fun skip() {
        val current = state as? QuizState.Playing ?: return
        if (current.jokersLeft <= 0 || current.result != null || current.jokerBusy) return
        state = current.copy(jokerBusy = true, jokerError = null)
        viewModelScope.launch {
            runCatching { engagementRepository.useJoker() }
                .onSuccess { result ->
                    val playing = state as? QuizState.Playing ?: return@onSuccess
                    state = playing.copy(
                        jokersLeft = result.jokers,
                        selectedOptionIds = emptyList(),
                        jokerBusy = false,
                    )
                    confirm()
                }
                .onFailure { e ->
                    val playing = state as? QuizState.Playing ?: return@onFailure
                    state = playing.copy(jokerBusy = false, jokerError = e.friendlyMessage())
                }
        }
    }

    fun confirm() {
        val current = state as? QuizState.Playing ?: return
        if (current.result != null) return
        val question = current.questions.getOrNull(current.index) ?: return

        viewModelScope.launch {
            val responseMs = (System.currentTimeMillis() - questionStartedAt).toInt().coerceAtLeast(0)
            try {
                val result = quizRepository.answer(
                    sessionId = current.sessionId,
                    questionId = question.id,
                    selectedOptionIds = current.selectedOptionIds,
                    numericGiven = current.numericInput.toDoubleOrNull(),
                    responseMs = responseMs,
                )
                state = when (result) {
                    is AnswerResult.Verified ->
                        current.copy(
                            result = result.result,
                            sessionScore = current.sessionScore + result.result.pointsAwarded,
                        )
                    AnswerResult.Queued ->
                        current.copy(
                            result = AnswerResultDto(
                                isCorrect = false,
                                explanation = "Ответ сохранён и будет проверен при синхронизации",
                            ),
                        )
                }
            } catch (e: Exception) {
                state = current.copy(
                    result = AnswerResultDto(
                        isCorrect = false,
                        explanation = e.friendlyMessage(),
                    ),
                )
            }
        }
    }

    fun next() {
        val current = state as? QuizState.Playing ?: return
        if (current.index + 1 < current.questions.size) {
            val nextQuestion = current.questions[current.index + 1]
            state = current.copy(
                index = current.index + 1,
                selectedOptionIds = emptyList(),
                numericInput = "",
                secondsLeft = nextQuestion.timeLimitSec,
                hiddenOptions = emptySet(),
                result = null,
                jokerError = null,
            )
            questionStartedAt = System.currentTimeMillis()
            startTimer()
        } else {
            finish(current.sessionId)
        }
    }

    private fun finish(sessionId: Long) {
        val current = state as? QuizState.Playing ?: return
        if (current.finishing || current.finished) return
        timerJob?.cancel()
        state = current.copy(finishing = true, finishError = null)
        viewModelScope.launch {
            runCatching { quizRepository.finish(sessionId) }
                .onSuccess {
                    summary = it
                    unlockedAchievements = it.unlockedAchievements
                    val playing = state as? QuizState.Playing
                    if (playing != null) {
                        state = playing.copy(finished = true, finishing = false)
                    }
                }
                .onFailure { e ->
                    val playing = state as? QuizState.Playing
                    if (playing != null) {
                        state = playing.copy(
                            finishing = false,
                            finishError = e.friendlyMessage(),
                        )
                    }
                }
        }
    }
}
