package com.energyeffect.ui.screens.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.repository.QuizRepository
import com.energyeffect.shared.dto.DueReviewDto
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoPrimaryButton
import com.energyeffect.ui.components.ErrorBanner
import com.energyeffect.ui.components.IconAvatar
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun ReviewScreen(
    onStartReview: () -> Unit,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val due = viewModel.due
    val loading = viewModel.loading
    val error = viewModel.error

    LaunchedEffect(Unit) { viewModel.refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ErrorBanner(
                error = error,
                onRetry = { viewModel.refresh() },
            )
        }

        item {
            EcoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconAvatar(Icons.Rounded.Replay, EcoColors.Azure)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "К повторению: ${due.size}",
                            style = MaterialTheme.typography.titleLarge,
                            color = EcoColors.TextPrimary,
                        )
                        Text(
                            "Чем дольше правильных ответов подряд, тем реже " +
                                "вопрос возвращается.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EcoColors.TextSecondary,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                EcoPrimaryButton(
                    text = if (loading) "Начинаем…" else "Начать повторение",
                    icon = Icons.Rounded.Replay,
                    enabled = due.isNotEmpty() && !loading,
                    onClick = { viewModel.startReview(onStartReview) },
                )
            }
        }

        if (due.isEmpty() && !loading && error == null) {
            item {
                Text(
                    "Сейчас нет вопросов к повторению. Возвращайтесь позже — " +
                        "очередь формируется по вашим ответам.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EcoColors.TextSecondary,
                )
            }
        }

        items(due, key = { it.questionId }) { item ->
            EcoCard(contentPadding = PaddingValues(14.dp)) {
                Text(
                    "${item.categoryTitle} · повторов: ${item.repetitions} · " +
                        "ошибок: ${item.wrongCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EcoColors.AzureBright,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    item.questionText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = EcoColors.TextPrimary,
                )
                item.nextReviewAt?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Назначен на ${it.substringBefore(' ')}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EcoColors.TextMuted,
                    )
                }
            }
        }

        if (loading) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = EcoColors.Accent,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Обновляем список…",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val quizRepository: QuizRepository,
) : ViewModel() {

    var due by mutableStateOf<List<DueReviewDto>>(emptyList())
        private set

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    fun refresh() {
        viewModelScope.launch {
            loading = true
            runCatching { quizRepository.dueForReview(30) }
                .onSuccess { due = it }
                .onFailure { error = it.friendlyMessage() }
            loading = false
        }
    }

    fun startReview(onStarted: () -> Unit) {
        viewModelScope.launch {
            loading = true
            error = null
            try {
                quizRepository.startSession(
                    categoryId = null,
                    difficultyId = null,
                    questionCount = due.size.coerceAtMost(20).coerceAtLeast(1),
                    mode = "REVIEW",
                )
                onStarted()
            } catch (e: Exception) {
                error = e.friendlyMessage()
            } finally {
                loading = false
            }
        }
    }
}
