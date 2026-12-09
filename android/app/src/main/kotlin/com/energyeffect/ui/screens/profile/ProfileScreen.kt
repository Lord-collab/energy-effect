package com.energyeffect.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.repository.CatalogRepository
import com.energyeffect.data.repository.StatsRepository
import com.energyeffect.shared.dto.AchievementDto
import com.energyeffect.shared.dto.CategoryMasteryDto
import com.energyeffect.shared.dto.LeaderboardEntryDto
import com.energyeffect.shared.dto.PlayerStatsDto
import com.energyeffect.shared.dto.ProgressDayDto
import com.energyeffect.ui.collectAsStateWithLifecycleCompat
import com.energyeffect.ui.components.DonutChart
import com.energyeffect.ui.components.DonutSlice
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoProgressBar
import com.energyeffect.ui.components.EcoSecondaryButton
import com.energyeffect.ui.components.ErrorBanner
import com.energyeffect.ui.components.IconAvatar
import com.energyeffect.ui.components.LineChart
import com.energyeffect.ui.components.MasteryBars
import com.energyeffect.ui.components.MetricBlock
import com.energyeffect.ui.components.SectionHeader
import com.energyeffect.ui.components.StatPill
import com.energyeffect.ui.components.energyClassColor
import com.energyeffect.ui.components.formatNumber
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.components.toChartPoints
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val ACHIEVEMENTS_PREVIEW = 3
private const val LEADERBOARD_PREVIEW = 5

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val stats = viewModel.stats
    val mastery = viewModel.mastery
    val days = viewModel.progressDays
    val achievements = viewModel.achievements
    val leaderboard = viewModel.leaderboard
    val classes by viewModel.energyClasses.collectAsStateWithLifecycleCompat(emptyList())
    val loading = viewModel.loading

    // Списки длинные: сначала показываем первые карточки, остальное — по кнопке.
    var achievementsExpanded by rememberSaveable { mutableStateOf(false) }
    var leaderboardExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ErrorBanner(
                error = viewModel.error,
                onRetry = { viewModel.refresh() },
            )
        }

        item { ProfileHeader(stats) }

        item {
            // Одинаковая высота: её задаёт самая высокая карточка в ряду.
            Row(
                modifier = Modifier.height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    value = "${stats?.accuracyPct?.toInt() ?: 0} %",
                    label = "точность",
                    hint = "${stats?.correctAnswers ?: 0} из ${stats?.totalAnswers ?: 0}",
                )
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    value = formatNumber(stats?.kwhSaved ?: 0.0, 1),
                    label = "кВт·ч сохранено",
                    hint = "по симулятору",
                    tint = EcoColors.AzureBright,
                )
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    value = "${stats?.achievementsUnlocked ?: 0}",
                    label = "достижений",
                    hint = "открыто",
                    tint = EcoColors.Amber,
                )
            }
        }

        item {
            ChartCard("XP по дням") {
                LineChart(
                    points = days.toChartPoints { it.xpEarned.toDouble() },
                    valueFormatter = { "${it.toInt()} XP" },
                )
            }
        }

        item {
            ChartCard("Ответов по дням") {
                LineChart(
                    points = days.toChartPoints { it.answers.toDouble() },
                    lineColor = EcoColors.Azure,
                    fillColor = EcoColors.Azure.copy(alpha = 0.15f),
                    valueFormatter = { "${it.toInt()}" },
                )
            }
        }

        item {
            ChartCard("Освоение категорий тем") {
                MasteryBars(mastery)
            }
        }

        item {
            ChartCard("Приборы по классам энергоэффективности") {
                DonutChart(
                    slices = classes.map { energyClass ->
                        DonutSlice(
                            label = energyClass.code,
                            value = energyClass.applianceCount,
                            color = energyClassColor(energyClass.colorHex, EcoColors.Emerald),
                        )
                    },
                    centerLabel = "${classes.sumOf { it.applianceCount }} приборов",
                )
            }
        }

        item { SectionHeader("Достижения") }

        items(
            if (achievementsExpanded) achievements else achievements.take(ACHIEVEMENTS_PREVIEW),
            key = { it.id },
        ) { achievement ->
            AchievementCard(achievement)
        }

        if (achievements.size > ACHIEVEMENTS_PREVIEW) {
            item {
                EcoSecondaryButton(
                    text = if (achievementsExpanded) {
                        "Свернуть"
                    } else {
                        "Показать все (${achievements.size})"
                    },
                    onClick = { achievementsExpanded = !achievementsExpanded },
                )
            }
        }

        item { SectionHeader("Таблица рекордов") }

        items(
            if (leaderboardExpanded) leaderboard else leaderboard.take(LEADERBOARD_PREVIEW),
            key = { it.playerId },
        ) { entry ->
            LeaderboardRow(entry)
        }

        if (leaderboard.size > LEADERBOARD_PREVIEW) {
            item {
                EcoSecondaryButton(
                    text = if (leaderboardExpanded) {
                        "Свернуть"
                    } else {
                        "Показать все (${leaderboard.size})"
                    },
                    onClick = { leaderboardExpanded = !leaderboardExpanded },
                )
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
                        "Собираем статистику…",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(stats: PlayerStatsDto?) {
    EcoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAvatar(Icons.Rounded.Person, EcoColors.Accent, size = 52)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stats?.displayName ?: "Игрок",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    "@${stats?.username ?: "…"} · уровень ${stats?.levelNo ?: 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
            StatPill(
                icon = Icons.Rounded.LocalFireDepartment,
                value = "${stats?.streakDays ?: 0}",
                label = "дн.",
                tint = EcoColors.Amber,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            MetricBlock(
                value = formatNumber((stats?.xp ?: 0).toDouble()),
                label = "XP",
                modifier = Modifier.weight(1f),
            )
            MetricBlock(
                value = formatNumber((stats?.coins ?: 0).toDouble()),
                label = "монеты",
                modifier = Modifier.weight(1f),
                tint = EcoColors.Amber,
            )
            MetricBlock(
                value = "${stats?.jokers ?: 0}",
                label = "джокеры",
                modifier = Modifier.weight(1f),
                tint = EcoColors.AzureBright,
            )
        }
        Spacer(Modifier.height(10.dp))
        EcoProgressBar(
            progress = if (stats == null) 0f else {
                val level = stats.levelNo
                val xp = stats.xp
                if (level >= 50) 1f else {
                    val current = ((level - 1) * (level - 1) * 100).toDouble()
                    val next = (level * level * 100).toDouble()
                    ((xp - current) / (next - current)).coerceIn(0.0, 1.0).toFloat()
                }
            },
        )
    }
}

@Composable
private fun MetricCard(
    value: String,
    label: String,
    hint: String,
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color = EcoColors.Accent,
) {
    EcoCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        MetricBlock(value = value, label = label, tint = tint)
        Text(
            hint,
            style = MaterialTheme.typography.labelSmall,
            color = EcoColors.TextMuted,
        )
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable () -> Unit) {
    EcoCard {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = EcoColors.TextPrimary,
        )
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun AchievementCard(achievement: AchievementDto) {
    EcoCard(
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = if (achievement.unlocked) EcoColors.Amber else EcoColors.TextMuted,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                achievement.title,
                style = MaterialTheme.typography.titleMedium,
                color = EcoColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (achievement.unlocked) {
                Text(
                    "Получено",
                    style = MaterialTheme.typography.labelSmall,
                    color = EcoColors.Amber,
                )
            }
        }
        achievement.description?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
        }
        if (!achievement.unlocked) {
            Spacer(Modifier.height(8.dp))
            val progress = if (achievement.threshold > 0) {
                (achievement.progressValue.toFloat() / achievement.threshold).coerceIn(0f, 1f)
            } else {
                0f
            }
            EcoProgressBar(progress = progress)
            Spacer(Modifier.height(4.dp))
            Text(
                "${achievement.progressValue} из ${achievement.threshold}",
                style = MaterialTheme.typography.labelSmall,
                color = EcoColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun LeaderboardRow(entry: LeaderboardEntryDto) {
    EcoCard(contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${entry.rank}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (entry.rank <= 3) EcoColors.Amber else EcoColors.TextSecondary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    "Уровень ${entry.levelNo} · ${entry.xp} XP · ${entry.accuracyText()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EcoColors.TextSecondary,
                )
            }
            Icon(
                Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = if (entry.rank <= 3) EcoColors.Amber else EcoColors.TextMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun LeaderboardEntryDto.accuracyText(): String =
    if (totalAnswers == 0) "нет ответов"
    else "${(correctAnswers * 100.0 / totalAnswers).toInt()} % верных"

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val statsRepository: StatsRepository,
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    var stats by mutableStateOf<PlayerStatsDto?>(null)
        private set

    var mastery by mutableStateOf<List<CategoryMasteryDto>>(emptyList())
        private set

    var progressDays by mutableStateOf<List<ProgressDayDto>>(emptyList())
        private set

    var achievements by mutableStateOf<List<AchievementDto>>(emptyList())
        private set

    var leaderboard by mutableStateOf<List<LeaderboardEntryDto>>(emptyList())
        private set

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    val energyClasses = catalogRepository.energyClasses

    fun refresh() {
        viewModelScope.launch {
            loading = true
            error = null
            val failures = mutableListOf<String>()
            runCatching { statsRepository.stats() }
                .onSuccess { stats = it }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { statsRepository.mastery() }
                .onSuccess { mastery = it }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { statsRepository.progressDays(30) }
                .onSuccess { progressDays = it }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { statsRepository.achievements() }
                .onSuccess { achievements = it }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { statsRepository.leaderboard(10) }
                .onSuccess { leaderboard = it }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { catalogRepository.refresh() }
            if (failures.isNotEmpty()) error = failures.distinct().joinToString("\n")
            loading = false
        }
    }
}
