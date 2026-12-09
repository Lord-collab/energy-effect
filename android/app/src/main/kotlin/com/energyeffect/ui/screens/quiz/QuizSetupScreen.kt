package com.energyeffect.ui.screens.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.local.CategoryEntity
import com.energyeffect.data.repository.CatalogRepository
import com.energyeffect.data.repository.QuizRepository
import com.energyeffect.shared.dto.DifficultyRefDto
import com.energyeffect.ui.collectAsStateWithLifecycleCompat
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoChip
import com.energyeffect.ui.components.EcoPrimaryButton
import com.energyeffect.ui.components.SectionHeader
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@Composable
fun QuizSetupScreen(
    onStart: () -> Unit,
    viewModel: QuizSetupViewModel = hiltViewModel(),
) {
    val categories by viewModel.categories.collectAsStateWithLifecycleCompat(emptyList())
    val difficulties = viewModel.difficulties

    LaunchedEffect(Unit) { viewModel.refresh() }

    var selectedCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var selectedDifficulty by remember { mutableStateOf<DifficultyRefDto?>(null) }
    var questionCount by remember { mutableIntStateOf(10) }
    val starting = viewModel.starting

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                "Соберите свою викторину: категория определит набор вопросов, " +
                    "сложность — сколько очков принесёт верный ответ.",
                style = MaterialTheme.typography.bodyMedium,
                color = EcoColors.TextSecondary,
            )
        }

        item {
            SectionHeader("Категория")
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    EcoChip(
                        label = "Все темы",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                    )
                }
                items(categories, key = { it.id }) { category ->
                    EcoChip(
                        label = category.title,
                        selected = selectedCategory?.id == category.id,
                        onClick = {
                            selectedCategory =
                                if (selectedCategory?.id == category.id) null else category
                        },
                    )
                }
            }
        }

        item {
            SectionHeader("Сложность")
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    EcoChip(
                        label = "Любая",
                        selected = selectedDifficulty == null,
                        onClick = { selectedDifficulty = null },
                    )
                }
                items(difficulties, key = { it.id }) { level ->
                    EcoChip(
                        label = "${level.levelNo} — ${level.title}",
                        selected = selectedDifficulty?.id == level.id,
                        onClick = {
                            selectedDifficulty =
                                if (selectedDifficulty?.id == level.id) null else level
                        },
                    )
                }
            }
        }

        item {
            EcoCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Число вопросов",
                        style = MaterialTheme.typography.titleMedium,
                        color = EcoColors.TextPrimary,
                    )
                    Text(
                        "$questionCount",
                        style = MaterialTheme.typography.headlineSmall,
                        color = EcoColors.Accent,
                    )
                }
                Slider(
                    value = questionCount.toFloat(),
                    onValueChange = { questionCount = it.roundToInt() },
                    valueRange = 5f..20f,
                    steps = 14,
                    colors = SliderDefaults.colors(
                        thumbColor = EcoColors.Accent,
                        activeTrackColor = EcoColors.Accent,
                        inactiveTrackColor = EcoColors.SurfaceRaised,
                    ),
                )
                Text(
                    "За верный ответ начисляются очки и XP: чем выше сложность, " +
                        "тем больше награда.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }

        item {
            EcoPrimaryButton(
                text = if (starting) "Готовим вопросы…" else "Начать викторину",
                enabled = !starting && categories.isNotEmpty(),
                onClick = {
                    viewModel.start(
                        categoryId = selectedCategory?.id,
                        difficultyId = selectedDifficulty?.id,
                        questionCount = questionCount,
                        onStarted = onStart,
                    )
                },
            )
        }

        viewModel.error?.let { message ->
            item {
                Text(message, color = EcoColors.Danger)
            }
        }
    }
}

@HiltViewModel
class QuizSetupViewModel @Inject constructor(
    private val quizRepository: QuizRepository,
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    val categories = catalogRepository.categories

    var difficulties by mutableStateOf<List<DifficultyRefDto>>(emptyList())
        private set

    var starting by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    fun refresh() {
        viewModelScope.launch {
            runCatching { catalogRepository.refresh() }
            runCatching { difficulties = quizRepository.difficulties() }
                .onFailure { error = it.friendlyMessage() }
        }
    }

    fun start(categoryId: Int?, difficultyId: Int?, questionCount: Int, onStarted: () -> Unit) {
        if (starting) return
        starting = true
        error = null
        viewModelScope.launch {
            try {
                quizRepository.startSession(categoryId, difficultyId, questionCount)
                onStarted()
            } catch (e: Exception) {
                error = e.friendlyMessage()
            } finally {
                starting = false
            }
        }
    }
}
