package com.energyeffect.ui.screens.simulator

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.local.RoomEntity
import com.energyeffect.data.repository.SimulatorRepository
import com.energyeffect.shared.dto.RoomApplianceDto
import com.energyeffect.shared.dto.RoomEnergyDto
import com.energyeffect.shared.dto.SavingActionDto
import com.energyeffect.shared.dto.SimulationResultDto
import com.energyeffect.shared.dto.SimulationStateDto
import com.energyeffect.shared.dto.SimulationStepDto
import com.energyeffect.ui.collectAsStateWithLifecycleCompat
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoChip
import com.energyeffect.ui.components.EcoPrimaryButton
import com.energyeffect.ui.components.EcoProgressBar
import com.energyeffect.ui.components.ErrorBanner
import com.energyeffect.ui.components.IconAvatar
import com.energyeffect.ui.components.MetricBlock
import com.energyeffect.ui.components.applianceWord
import com.energyeffect.ui.components.formatNumber
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.components.roomPhoto
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun SimulatorScreen(
    initialRoomCode: String? = null,
    viewModel: SimulatorViewModel = hiltViewModel(),
) {
    val rooms by viewModel.rooms.collectAsStateWithLifecycleCompat(emptyList())
    val energy = viewModel.energy
    val appliances = viewModel.appliances
    val actions = viewModel.actions
    val sim = viewModel.simulation
    val result = viewModel.result
    val selectedRoom = viewModel.selectedRoom
    val loading = viewModel.loading

    LaunchedEffect(Unit) { viewModel.refresh() }
    LaunchedEffect(initialRoomCode) { viewModel.requestRoom(initialRoomCode) }

    if (result != null) {
        SimulationResultView(result, onFinished = viewModel::closeResult)
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ErrorBanner(
                error = viewModel.error,
                onRetry = { viewModel.selectedRoom?.let { viewModel.selectRoom(it) } },
            )
        }

        item {
            val room = selectedRoom
            val photo = room?.let { roomPhoto(it.code) }
            if (room != null && photo != null) {
                RoomPhotoHeader(
                    photo = photo,
                    title = room.title,
                    costRub = energy?.costPerYearRub,
                    applianceCount = appliances.size,
                )
            }
        }

        item {
            val chipState = rememberLazyListState()
            LaunchedEffect(selectedRoom?.id, rooms.size) {
                val index = rooms.indexOfFirst { it.id == selectedRoom?.id }
                if (index >= 0) chipState.animateScrollToItem(index)
            }
            LazyRow(
                state = chipState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(rooms, key = { it.id }) { room ->
                    EcoChip(
                        label = "${room.levelNo}. ${room.title}",
                        selected = selectedRoom?.id == room.id,
                        onClick = { viewModel.selectRoom(room) },
                    )
                }
            }
        }

        val current = energy
        if (current != null && sim != null) {
            item { TaskCard(current, sim) }

            item { BudgetCard(sim) }

            if (sim.steps.isNotEmpty()) {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Применённые меры",
                            style = MaterialTheme.typography.titleMedium,
                            color = EcoColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "+${formatNumber(sim.savingRubPerYear)} Br/год",
                            style = MaterialTheme.typography.labelMedium,
                            color = EcoColors.EmeraldBright,
                        )
                    }
                }
                items(sim.steps, key = { "step-${it.stepNo}" }) { step ->
                    AppliedMeasureCard(step) { viewModel.undoStep(step.stepNo) }
                }
            }

            item {
                Text(
                    "Приборы комнаты",
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
            }

            if (appliances.isEmpty() && !loading) {
                item {
                    Text(
                        "В этой комнате пока нет приборов.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EcoColors.TextSecondary,
                    )
                }
            }

            items(appliances, key = { "appliance-${it.applianceId}" }) { appliance ->
                val applicable = actions.filter {
                    it.applianceId == appliance.applianceId && it.gainKwhPerYear > 0.0
                }
                ApplianceCard(
                    appliance = appliance,
                    actions = applicable,
                    appliedActionIds = sim.steps.map { it.savingActionId }.toSet(),
                    budgetLeft = sim.budgetRub - sim.spentRub,
                    comfortLeft = sim.comfortLimit - sim.comfortPoints,
                ) { actionId ->
                    viewModel.applyStep(appliance.applianceId, actionId)
                }
            }

            item {
                EcoPrimaryButton(
                    text = "Завершить аудит комнаты",
                    enabled = !loading && sim.steps.isNotEmpty(),
                    onClick = { viewModel.finish() },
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
                        "Считаем энергопрофиль комнаты…",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskCard(energy: RoomEnergyDto, sim: SimulationStateDto) {
    EcoCard {
        Text(
            "Цель комнаты — минус ${formatNumber(sim.targetSavingPct, 1)} % расхода",
            style = MaterialTheme.typography.titleMedium,
            color = EcoColors.TextPrimary,
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            MetricBlock(
                value = formatNumber(energy.kwhPerDay, 1),
                label = "кВт·ч в сутки",
                unit = null,
                modifier = Modifier.weight(1f),
            )
            MetricBlock(
                value = formatNumber(sim.savingPct, 1),
                label = "сэкономлено, %",
                modifier = Modifier.weight(1f),
                tint = EcoColors.Amber,
            )
            MetricBlock(
                value = formatNumber(sim.savingRubPerYear),
                label = "Br в год",
                modifier = Modifier.weight(1f),
                tint = EcoColors.AzureBright,
            )
        }
        Spacer(Modifier.height(12.dp))
        EcoProgressBar(
            progress = (sim.savingPct / sim.targetSavingPct.coerceAtLeast(0.001))
                .coerceIn(0.0, 1.0).toFloat(),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (sim.reached) {
                "Цель достигнута — можно завершать прохождение."
            } else {
                "Осталось ${formatNumber((sim.targetSavingPct - sim.savingPct).coerceAtLeast(0.0), 1)} %"
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (sim.reached) EcoColors.EmeraldBright else EcoColors.TextSecondary,
        )
    }
}

@Composable
private fun BudgetCard(sim: SimulationStateDto) {
    EcoCard {
        Text(
            "Ресурсы уровня",
            style = MaterialTheme.typography.titleMedium,
            color = EcoColors.TextPrimary,
        )
        Spacer(Modifier.height(10.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Бюджет",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
            Text(
                "${formatNumber(sim.spentRub)} из ${formatNumber(sim.budgetRub)} Br",
                style = MaterialTheme.typography.labelMedium,
                color = EcoColors.Amber,
            )
        }
        Spacer(Modifier.height(6.dp))
        EcoProgressBar(
            progress = if (sim.budgetRub > 0) {
                (sim.spentRub / sim.budgetRub).coerceIn(0.0, 1.0).toFloat()
            } else {
                0f
            },
            color = EcoColors.Amber,
        )

        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Комфорт",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
            Text(
                "${sim.comfortPoints} из ${sim.comfortLimit}",
                style = MaterialTheme.typography.labelMedium,
                color = if (sim.comfortPoints >= sim.comfortLimit) EcoColors.Danger
                else EcoColors.AzureBright,
            )
        }
        Spacer(Modifier.height(6.dp))
        EcoProgressBar(
            progress = if (sim.comfortLimit > 0) {
                (sim.comfortPoints.toFloat() / sim.comfortLimit.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            },
            color = if (sim.comfortPoints >= sim.comfortLimit) EcoColors.Danger
            else EcoColors.Azure,
        )
    }
}

@Composable
private fun AppliedMeasureCard(
    step: SimulationStepDto,
    onUndo: () -> Unit,
) {
    EcoCard(contentPadding = PaddingValues(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    step.savingActionTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    "${step.applianceTitle} · ${formatNumber(step.savingKwh * 365)} кВт·ч/год",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
                Text(
                    buildString {
                        if (step.costRub > 0) append("цена ${formatNumber(step.costRub)} Br")
                        if (step.comfortCost > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("−${step.comfortCost} комфорт")
                        }
                        if (isEmpty()) append("бесплатно")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = EcoColors.EmeraldBright,
                )
            }
            TextButton(
                onClick = onUndo,
                colors = ButtonDefaults.textButtonColors(contentColor = EcoColors.TextSecondary),
            ) {
                Icon(Icons.Rounded.Undo, contentDescription = null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Отменить", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ApplianceCard(
    appliance: RoomApplianceDto,
    actions: List<SavingActionDto>,
    appliedActionIds: Set<Int>,
    budgetLeft: Double,
    comfortLeft: Int,
    onApply: (Int) -> Unit,
) {
    EcoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAvatar(Icons.Rounded.Home, EcoColors.Accent, size = 36)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    appliance.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    "${formatNumber(appliance.powerWatts, 0)} Вт · " +
                        "${formatNumber(appliance.dailyHours, 1)} ч/сут · " +
                        "ожидание ${formatNumber(appliance.standbyWatts, 0)} Вт",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }

        if (actions.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Мер с экономией для этого прибора нет — он и так потребляет минимум.",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextMuted,
            )
        }

        actions.forEach { action ->
            val applied = action.id in appliedActionIds
            val tooExpensive = !applied && action.costRub > budgetLeft
            val tooUncomfortable = !applied && action.comfortCost > comfortLeft
            val enabled = !applied && !tooExpensive && !tooUncomfortable

            Spacer(Modifier.height(10.dp))
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        if (applied) EcoColors.Accent.copy(alpha = 0.12f)
                        else EcoColors.SurfaceRaised,
                    )
                    .clickable(enabled = enabled) { onApply(action.id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        action.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (applied) EcoColors.TextMuted else EcoColors.TextPrimary,
                    )
                    Text(
                        when {
                            applied -> "Уже применено"
                            tooExpensive ->
                                "Не хватает ${formatNumber(action.costRub - budgetLeft)} Br бюджета"
                            tooUncomfortable -> "Не хватает запаса комфорта"
                            else -> "−${formatNumber(action.savingRubPerYear)} Br/год · " +
                                if (action.costRub > 0) "${formatNumber(action.costRub)} Br"
                                else "бесплатно"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            applied -> EcoColors.Accent
                            enabled -> EcoColors.Accent
                            else -> EcoColors.Danger
                        },
                    )
                }
                if (enabled) {
                    Icon(
                        Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = EcoColors.Accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SimulationResultView(
    result: SimulationResultDto,
    onFinished: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (result.targetReached) "Цель достигнута!" else "Аудит завершён",
            style = MaterialTheme.typography.headlineMedium,
            color = EcoColors.TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Оценка: ${result.grade} · ${result.roomTitle}",
            style = MaterialTheme.typography.titleMedium,
            color = EcoColors.Accent,
        )

        Spacer(Modifier.height(16.dp))

        EcoCard {
            Row(Modifier.fillMaxWidth()) {
                MetricBlock(
                    value = formatNumber(result.savingPct, 1),
                    label = "экономия, %",
                    modifier = Modifier.weight(1f),
                )
                MetricBlock(
                    value = formatNumber(result.savingKwhPerYear),
                    label = "кВт·ч/год",
                    modifier = Modifier.weight(1f),
                    tint = EcoColors.AzureBright,
                )
                MetricBlock(
                    value = formatNumber(result.savingRubPerYear),
                    label = "Br/год",
                    modifier = Modifier.weight(1f),
                    tint = EcoColors.Amber,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Цель ${formatNumber(result.targetSavingPct, 1)} % — " +
                    if (result.targetReached) "достигнута" else "не достигнута",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
            Text(
                "Потрачено ${formatNumber(result.spentRub)} из " +
                    "${formatNumber(result.budgetRub)} Br · комфорт ${result.comfortPoints} " +
                    "из ${result.comfortLimit}",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
        }

        Spacer(Modifier.height(12.dp))

        EcoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Награда",
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "+${result.xpEarned} XP",
                    style = MaterialTheme.typography.titleLarge,
                    color = EcoColors.Accent,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "+${result.coinsEarned} монет",
                    style = MaterialTheme.typography.titleLarge,
                    color = EcoColors.Amber,
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        EcoPrimaryButton(text = "Готово", onClick = onFinished)
    }
}

@Composable
private fun RoomPhotoHeader(
    @DrawableRes photo: Int,
    title: String,
    costRub: Double?,
    applianceCount: Int,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(16.dp)),
    ) {
        Image(
            painter = painterResource(photo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0.5f to Color.Transparent,
                        1f to EcoColors.Canvas.copy(alpha = 0.85f),
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = EcoColors.TextPrimary,
            )
            if (costRub != null) {
                Text(
                    "${formatNumber(costRub)} Br/год · ${applianceWord(applianceCount)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = EcoColors.Accent,
                )
            }
        }
    }
}

@HiltViewModel
class SimulatorViewModel @Inject constructor(
    private val simulatorRepository: SimulatorRepository,
    private val catalogRepository: com.energyeffect.data.repository.CatalogRepository,
) : ViewModel() {

    val rooms = catalogRepository.rooms

    var energy by mutableStateOf<RoomEnergyDto?>(null)
        private set

    var appliances by mutableStateOf<List<RoomApplianceDto>>(emptyList())
        private set

    var actions by mutableStateOf<List<SavingActionDto>>(emptyList())
        private set

    var simulation by mutableStateOf<SimulationStateDto?>(null)
        private set

    var result by mutableStateOf<SimulationResultDto?>(null)
        private set

    var selectedRoom by mutableStateOf<RoomEntity?>(null)
        private set

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    private var pendingCode: String? = null

    fun requestRoom(code: String?) {
        pendingCode = code
        if (code == null) return
        viewModelScope.launch {
            val room = rooms.first().firstOrNull { it.code == code } ?: return@launch
            if (selectedRoom?.code != room.code) selectRoom(room)
        }
    }

    fun refresh() {
        viewModelScope.launch { runCatching { catalogRepository.refresh() } }
    }

    init {
        viewModelScope.launch {
            rooms.collect { list ->
                if (selectedRoom == null && list.isNotEmpty()) {
                    selectRoom(list.firstOrNull { it.code == pendingCode } ?: list.first())
                }
            }
        }
    }

    fun selectRoom(room: RoomEntity) {
        selectedRoom = room
        simulation = null
        result = null
        viewModelScope.launch {
            loading = true
            error = null
            try {
                energy = simulatorRepository.energy(room.id)
                appliances = simulatorRepository.appliances(room.id)
                actions = simulatorRepository.actions(room.id)
                simulation = simulatorRepository.start(room.id)
            } catch (e: Exception) {
                error = e.friendlyMessage()
            } finally {
                loading = false
            }
        }
    }

    fun applyStep(applianceId: Int, savingActionId: Int) {
        val session = simulation?.session?.id ?: return
        viewModelScope.launch {
            loading = true
            error = null
            runCatching {
                simulatorRepository.applyStep(session, applianceId, savingActionId)
            }.onSuccess {
                simulation = it
            }.onFailure {
                error = it.friendlyMessage()
            }
            loading = false
        }
    }

    fun undoStep(stepNo: Int) {
        val session = simulation?.session?.id ?: return
        viewModelScope.launch {
            loading = true
            error = null
            runCatching {
                simulatorRepository.deleteStep(session, stepNo)
            }.onSuccess {
                simulation = it
            }.onFailure {
                error = it.friendlyMessage()
            }
            loading = false
        }
    }

    fun finish() {
        val session = simulation?.session?.id ?: return
        viewModelScope.launch {
            loading = true
            error = null
            runCatching {
                simulatorRepository.finish(session)
            }.onSuccess {
                result = it
            }.onFailure {
                error = it.friendlyMessage()
            }
            loading = false
        }
    }

    fun closeResult() {
        result = null
        simulation = null
        selectedRoom?.let { selectRoom(it) }
    }
}
