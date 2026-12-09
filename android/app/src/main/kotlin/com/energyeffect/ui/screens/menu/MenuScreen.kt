package com.energyeffect.ui.screens.menu

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.repository.AuthRepository
import com.energyeffect.data.repository.CatalogRepository
import com.energyeffect.data.repository.EngagementRepository
import com.energyeffect.data.repository.NotificationRepository
import com.energyeffect.data.repository.QuizRepository
import com.energyeffect.data.repository.SimulatorRepository
import com.energyeffect.data.repository.StatsRepository
import com.energyeffect.shared.dto.DailyChallengeDto
import com.energyeffect.shared.dto.PlayerStatsDto
import com.energyeffect.ui.collectAsStateWithLifecycleCompat
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoPrimaryButton
import com.energyeffect.ui.components.EcoProgressBar
import com.energyeffect.ui.components.EcoRewardButton
import com.energyeffect.ui.components.EcoSecondaryButton
import com.energyeffect.ui.components.ErrorBanner
import com.energyeffect.ui.components.HouseRoom
import com.energyeffect.ui.components.HouseScene
import com.energyeffect.ui.components.IconAvatar
import com.energyeffect.ui.components.applianceWord
import com.energyeffect.ui.components.RoomStatus
import com.energyeffect.ui.components.SectionHeader
import com.energyeffect.ui.components.StatPill
import com.energyeffect.ui.components.formatNumber
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.components.roomPhoto
import com.energyeffect.ui.components.tint
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenuScreen(
    onOpenQuiz: () -> Unit,
    onOpenDaily: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenRoom: (String) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenReference: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: MenuViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycleCompat(null)
    val unread by viewModel.unreadCount.collectAsStateWithLifecycleCompat(0)
    val stats = viewModel.stats
    val daily = viewModel.daily

    LaunchedEffect(Unit) { viewModel.refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ErrorBanner(
                error = viewModel.error,
                onRetry = { viewModel.refresh() },
                onLogout = { viewModel.logout(onLoggedOut) },
            )
        }

        item {
            GreetingRow(
                name = session?.displayName ?: "Игрок",
                level = stats?.levelNo ?: 1,
            )
        }

        // Вместо колокольчика в шапке: новые события показываем прямо на главной.
        if (unread > 0) {
            item {
                EcoCard(onClick = onOpenNotifications) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconAvatar(Icons.Rounded.Notifications, EcoColors.Amber, size = 36)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Новых уведомлений: $unread",
                                style = MaterialTheme.typography.titleMedium,
                                color = EcoColors.TextPrimary,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Уровни, достижения и повторение",
                                style = MaterialTheme.typography.bodySmall,
                                color = EcoColors.TextSecondary,
                            )
                        }
                        Text(
                            "Открыть",
                            style = MaterialTheme.typography.labelLarge,
                            color = EcoColors.Accent,
                        )
                    }
                }
            }
        }

        item {
            HouseCard(
                rooms = viewModel.houseRooms,
                totalRub = viewModel.houseTotal,
                onOpenRoom = onOpenRoom,
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatPill(
                    icon = Icons.Rounded.Bolt,
                    value = stats?.xp?.toString() ?: "—",
                    label = "XP",
                )
                StatPill(
                    icon = Icons.Rounded.MonetizationOn,
                    value = stats?.coins?.toString() ?: "—",
                    label = "монет",
                    tint = EcoColors.Amber,
                )
                StatPill(
                    icon = Icons.Rounded.ConfirmationNumber,
                    value = stats?.jokers?.toString() ?: "—",
                    label = "джокеров",
                    tint = EcoColors.Azure,
                )
                StatPill(
                    icon = Icons.Rounded.LocalFireDepartment,
                    value = "${stats?.streakDays ?: 0}",
                    label = "дней подряд",
                    tint = EcoColors.Amber,
                )
            }
        }

        item { LevelCard(stats, viewModel) }

        item {
            DailyCard(
                daily = daily,
                starting = viewModel.startingDaily,
                onStart = {
                    viewModel.startDaily {
                        onOpenDaily()
                    }
                },
                onRetry = { viewModel.refresh() },
            )
        }

        item {
            EcoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconAvatar(Icons.Rounded.Quiz, EcoColors.Accent)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Быстрая викторина",
                            style = MaterialTheme.typography.titleMedium,
                            color = EcoColors.TextPrimary,
                        )
                        Text(
                            "10 вопросов по выбранной теме и сложности",
                            style = MaterialTheme.typography.bodySmall,
                            color = EcoColors.TextSecondary,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                EcoPrimaryButton(
                    text = "Играть",
                    icon = Icons.Rounded.Bolt,
                    onClick = onOpenQuiz,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Replay,
                    title = "Повторение",
                    subtitle = if (viewModel.dueCount > 0) {
                        "${viewModel.dueCount} вопросов ждут"
                    } else {
                        "Пока нечего повторять"
                    },
                    tint = EcoColors.Azure,
                    onClick = onOpenReview,
                )
                ModeCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Home,
                    title = "Симулятор",
                    subtitle = "Экономия без потери комфорта",
                    tint = EcoColors.EmeraldBright,
                    onClick = onOpenSimulator,
                )
            }
        }

        item {
            JokerShopCard(
                coins = stats?.coins ?: 0,
                buying = viewModel.buyingJoker,
                message = viewModel.shopMessage,
                onBuy = { viewModel.buyJoker() },
            )
        }

        item { SectionHeader("Материалы") }

        item {
            MenuRow(
                icon = Icons.Rounded.School,
                title = "Справочник",
                subtitle = "Классы энергоэффективности, приборы, меры",
                onClick = onOpenReference,
            )
        }
        item {
            MenuRow(
                icon = Icons.Rounded.Search,
                title = "Поиск по базе знаний",
                subtitle = "Темы, приборы, меры и ключевые слова",
                onClick = onOpenSearch,
            )
        }
        item {
            MenuRow(
                icon = Icons.Rounded.Notifications,
                title = "Уведомления",
                subtitle = "Уровни, достижения, повторение",
                badge = unread.takeIf { it > 0 }?.toString(),
                onClick = onOpenNotifications,
            )
        }
        item {
            MenuRow(
                icon = Icons.Rounded.Person,
                title = "Профиль и статистика",
                subtitle = "Графики прогресса и достижения",
                onClick = onOpenProfile,
            )
        }

        if (session?.isStaff == true) {
            item { SectionHeader("Преподаватель") }
            item {
                MenuRow(
                    icon = Icons.Rounded.EmojiEvents,
                    title = "Админ-раздел",
                    subtitle = "Статистика обучающихся и контент",
                    onClick = onOpenAdmin,
                )
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            EcoSecondaryButton(
                text = "Выйти из аккаунта",
                icon = Icons.Rounded.Logout,
                onClick = { viewModel.logout(onLoggedOut) },
            )
        }
    }
}

@Composable
private fun HouseCard(
    rooms: List<HouseRoom>,
    totalRub: Double?,
    onOpenRoom: (String) -> Unit,
) {
    if (rooms.isEmpty()) return
    var selected by remember(rooms) { mutableStateOf(rooms.first().code) }
    val room = rooms.firstOrNull { it.code == selected }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "ЭнергоДом",
                style = MaterialTheme.typography.titleLarge,
                color = EcoColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                "нажми на комнату",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextMuted,
            )
        }
        if (totalRub != null) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatNumber(totalRub),
                    style = MaterialTheme.typography.displayMedium,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    " Br в год",
                    style = MaterialTheme.typography.labelLarge,
                    color = EcoColors.TextSecondary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Text(
                "12 394 кВт·ч/год · тариф Минскэнерго 0,2581 Br/кВт·ч",
                style = MaterialTheme.typography.labelSmall,
                color = EcoColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(4.dp))
        HouseScene(
            rooms = rooms,
            selected = selected,
            onSelect = { selected = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp),
        )
        if (room != null) {
            Spacer(Modifier.height(6.dp))
            SelectedRoomBar(room) { onOpenRoom(room.code) }
        }
    }
}

@Composable
private fun SelectedRoomBar(room: HouseRoom, onClick: () -> Unit) {
    val tint = room.status.tint()
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(EcoColors.SurfaceRaised)
            .border(1.dp, tint.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val photo = roomPhoto(room.code)
        if (photo != null) {
            Image(
                painter = painterResource(photo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                room.title,
                style = MaterialTheme.typography.titleMedium,
                color = EcoColors.TextPrimary,
                maxLines = 1,
            )
            Text(
                room.detail,
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
                maxLines = 1,
            )
        }
        Text(
            "Проверить",
            style = MaterialTheme.typography.labelMedium,
            color = tint,
        )
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = tint,
        )
    }
}

@Composable
private fun GreetingRow(name: String, level: Int) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Привет, $name",
                style = MaterialTheme.typography.headlineMedium,
                color = EcoColors.TextPrimary,
                maxLines = 1,
            )
            Text(
                "Уровень $level · экономный хозяин",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
        }
        IconAvatar(Icons.Rounded.Person, EcoColors.Accent, size = 48)
    }
}

@Composable
private fun LevelCard(stats: PlayerStatsDto?, viewModel: MenuViewModel) {
    EcoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                IconAvatar(Icons.Rounded.Bolt, EcoColors.Accent, size = 56)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Уровень ${stats?.levelNo ?: 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    "${stats?.xp ?: 0} XP · ${stats?.correctAnswers ?: 0} верных ответов",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        EcoProgressBar(progress = viewModel.levelProgress(stats))
        Spacer(Modifier.height(8.dp))
        Text(
            text = viewModel.xpToNextLevel(stats).let {
                if (it == 0) "Максимальный уровень" else "До следующего уровня $it XP"
            },
            style = MaterialTheme.typography.bodySmall,
            color = EcoColors.TextSecondary,
        )
    }
}

@Composable
private fun DailyCard(
    daily: DailyChallengeDto?,
    starting: Boolean,
    onStart: () -> Unit,
    onRetry: () -> Unit,
) {
    EcoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAvatar(Icons.Rounded.Timer, EcoColors.Amber)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Ежедневный вызов",
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    "Пять вопросов дня — каждый день новые",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        val answered = daily?.answeredToday ?: 0
        val target = daily?.target ?: 5
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                if (daily == null) "Вызов не загрузился" else "Отвечено $answered из $target",
                style = MaterialTheme.typography.labelMedium,
                color = EcoColors.TextSecondary,
            )
            Text(
                if (daily?.completed == true) "Выполнено" else "+50 XP",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = EcoColors.Amber,
            )
        }
        Spacer(Modifier.height(8.dp))
        EcoProgressBar(
            progress = if (target == 0) 0f else answered.toFloat() / target,
            color = EcoColors.Amber,
        )
        Spacer(Modifier.height(12.dp))
        val enabled = daily != null && !daily.completed && daily.questionIds.isNotEmpty()
        if (daily?.completed == true) {
            EcoSecondaryButton(
                text = "Вызов выполнен",
                icon = Icons.Rounded.CheckCircle,
                enabled = false,
                onClick = {},
            )
        } else if (daily == null) {
            EcoSecondaryButton(
                text = "Повторить",
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
            )
        } else {
            EcoRewardButton(
                text = if (starting) "Начинаем…" else "Начать вызов",
                icon = Icons.Rounded.Bolt,
                onClick = { if (enabled && !starting) onStart() },
            )
        }
    }
}

@Composable
private fun JokerShopCard(
    coins: Int,
    buying: Boolean,
    message: String?,
    onBuy: () -> Unit,
) {
    EcoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAvatar(Icons.Rounded.ShoppingCart, EcoColors.Azure)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Магазин джокеров",
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    "«50/50» убирает два неверных варианта",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        EcoSecondaryButton(
            text = if (buying) "Покупка…" else "Купить за 200 монет (у вас $coins)",
            icon = Icons.Rounded.MonetizationOn,
            enabled = !buying,
            onClick = onBuy,
        )
        if (message != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun ModeCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    EcoCard(modifier = modifier, onClick = onClick) {
        IconAvatar(icon, tint, size = 36)
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = EcoColors.TextPrimary,
            maxLines = 1,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = EcoColors.TextSecondary,
            maxLines = 2,
        )
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    badge: String? = null,
) {
    EcoCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAvatar(icon, EcoColors.Accent, size = 38)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                    maxLines = 2,
                )
            }
            if (badge != null) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = EcoColors.Amber,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = EcoColors.TextMuted,
            )
        }
    }
}

private val SHORT_ROOM_TITLES = mapOf(
    "ROOM_BATHROOM" to "Ванная",
    "ROOM_KIDS" to "Детская",
)

private val HOUSE_ROOM_CODES = listOf(
    "ROOM_KITCHEN",
    "ROOM_KIDS",
    "ROOM_BATHROOM",
    "ROOM_UTILITY",
    "ROOM_BEDROOM",
    "ROOM_OFFICE",
    "ROOM_LIVING",
    "ROOM_HALLWAY",
)

@HiltViewModel
class MenuViewModel @Inject constructor(
    private val statsRepository: StatsRepository,
    private val catalogRepository: CatalogRepository,
    private val notificationRepository: NotificationRepository,
    private val quizRepository: QuizRepository,
    private val engagementRepository: EngagementRepository,
    private val authRepository: AuthRepository,
    private val simulatorRepository: SimulatorRepository,
) : ViewModel() {

    val session = authRepository.currentSession
    val unreadCount = notificationRepository.unreadCount

    var dueCount by mutableStateOf(0)
        private set

    var stats by mutableStateOf<PlayerStatsDto?>(null)
        private set

    var daily by mutableStateOf<DailyChallengeDto?>(null)
        private set

    var houseRooms by mutableStateOf<List<HouseRoom>>(emptyList())
        private set

    var houseTotal by mutableStateOf<Double?>(null)
        private set

    var buyingJoker by mutableStateOf(false)
        private set

    var startingDaily by mutableStateOf(false)
        private set

    var shopMessage by mutableStateOf<String?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    fun refresh() {
        viewModelScope.launch {
            error = null
            val failures = mutableListOf<String>()
            runCatching { statsRepository.stats() }
                .onSuccess { stats = it }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { engagementRepository.daily() }
                .onSuccess { daily = it }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { quizRepository.dueCount() }
                .onSuccess { dueCount = it.count }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { loadHouse() }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { catalogRepository.refresh() }
                .onFailure { failures += it.friendlyMessage() }
            runCatching { notificationRepository.refresh() }
                .onFailure { failures += it.friendlyMessage() }
            if (failures.isNotEmpty()) {
                error = failures.distinct().joinToString("\n")
            }
        }
    }

    private suspend fun loadHouse() {
        val rooms = simulatorRepository.rooms().filter { it.code in HOUSE_ROOM_CODES }
        if (rooms.isEmpty()) return
        val costs = coroutineScope {
            rooms.map { room -> async { room to simulatorRepository.energy(room.id).costPerYearRub } }
        }.map { it.await() }
        val sum = costs.sumOf { it.second }
        val total = sum.takeIf { it > 0.0 } ?: 1.0
        houseTotal = sum.takeIf { it > 0.0 }
        houseRooms = costs
            .sortedByDescending { it.second }
            .map { (room, cost) ->
                val share = cost / total
                HouseRoom(
                    code = room.code,
                    title = SHORT_ROOM_TITLES[room.code] ?: room.title,
                    value = "${formatNumber(cost)} Br/год",
                    detail = "${applianceWord(room.applianceCount)} · " +
                        "${(share * 100).roundToInt()}% счёта",
                    status = when {
                        share >= 0.25 -> RoomStatus.Hot
                        share >= 0.14 -> RoomStatus.Watch
                        else -> RoomStatus.Good
                    },
                )
            }
    }

    fun buyJoker() {
        if (buyingJoker) return
        buyingJoker = true
        shopMessage = null
        viewModelScope.launch {
            runCatching { engagementRepository.buyJoker() }
                .onSuccess { result ->
                    shopMessage = if (result.purchased) {
                        "Куплено. В запасе ${result.jokers}."
                    } else {
                        "Не хватает монет или запас заполнен."
                    }
                    refresh()
                }
                .onFailure { shopMessage = it.friendlyMessage() }
            buyingJoker = false
        }
    }

    fun startDaily(onStarted: () -> Unit) {
        val challenge = daily ?: return
        if (startingDaily) return
        startingDaily = true
        viewModelScope.launch {
            runCatching {
                quizRepository.startSession(
                    categoryId = null,
                    difficultyId = null,
                    questionCount = challenge.questionIds.size,
                    mode = "DAILY",
                    questionIds = challenge.questionIds,
                )
            }
                .onSuccess { onStarted() }
                .onFailure { error = it.friendlyMessage() }
            startingDaily = false
        }
    }

    fun levelProgress(stats: PlayerStatsDto?): Float {
        val xp = stats?.xp ?: 0
        val level = stats?.levelNo ?: 1
        if (level >= 50) return 1f
        val currentThreshold = ((level - 1) * (level - 1) * 100).toDouble()
        val nextThreshold = (level * level * 100).toDouble()
        return ((xp - currentThreshold) / (nextThreshold - currentThreshold))
            .coerceIn(0.0, 1.0).toFloat()
    }

    fun xpToNextLevel(stats: PlayerStatsDto?): Int {
        val xp = stats?.xp ?: 0
        val level = stats?.levelNo ?: 1
        if (level >= 50) return 0
        return (level * level * 100 - xp).coerceAtLeast(0)
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onDone()
        }
    }
}
