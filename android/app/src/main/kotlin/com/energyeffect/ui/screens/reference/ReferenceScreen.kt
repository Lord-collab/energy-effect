package com.energyeffect.ui.screens.reference

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.local.ApplianceEntity
import com.energyeffect.data.local.EnergyClassEntity
import com.energyeffect.data.local.SavingActionEntity
import com.energyeffect.data.repository.CatalogRepository
import com.energyeffect.ui.collectAsStateWithLifecycleCompat
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoChip
import com.energyeffect.ui.components.EcoProgressBar
import com.energyeffect.ui.components.EnergyClassBadge
import com.energyeffect.ui.components.applianceWord
import com.energyeffect.ui.components.formatNumber
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun ReferenceScreen(
    viewModel: ReferenceViewModel = hiltViewModel(),
) {
    val classes by viewModel.energyClasses.collectAsStateWithLifecycleCompat(emptyList())
    val appliances by viewModel.appliances.collectAsStateWithLifecycleCompat(emptyList())
    val actions by viewModel.savingActions.collectAsStateWithLifecycleCompat(emptyList())

    var tab by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                EcoChip("Классы", tab == 0) { tab = 0 }
            }
            item {
                EcoChip("Приборы", tab == 1) { tab = 1 }
            }
            item {
                EcoChip("Меры", tab == 2) { tab = 2 }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (tab) {
                0 -> {
                    item {
                        Text(
                            "Класс показывает, сколько энергии прибор потребляет " +
                                "по сравнению с эталоном того же типа.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EcoColors.TextSecondary,
                        )
                    }
                    items(classes, key = { it.id }) { item -> EnergyClassCard(item) }
                }

                1 -> {
                    item {
                        Text(
                            "Мощность, режим работы и годовой расход. Нажмите " +
                                "«Калькулятор», чтобы посчитать стоимость под свои условия.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EcoColors.TextSecondary,
                        )
                    }
                    items(appliances, key = { it.id }) { item -> ApplianceCard(item) }
                }

                else -> {
                    item {
                        Text(
                            "Меры энергосбережения: цена, потеря комфорта и окупаемость. " +
                                "Проверить их в деле можно в симуляторе дома.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EcoColors.TextSecondary,
                        )
                    }
                    items(actions, key = { it.id }) { item -> SavingActionCard(item) }
                }
            }
        }
    }
}

@Composable
private fun EnergyClassCard(item: EnergyClassEntity) {
    EcoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                EnergyClassBadge(item.code, Modifier)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.description ?: item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = EcoColors.TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Расход относительно эталона: ${formatNumber(item.refRatio, 2)} · " +
                        applianceWord(item.applianceCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ApplianceCard(item: ApplianceEntity) {
    var expanded by remember { mutableStateOf(false) }
    var hours by remember { mutableStateOf(item.dailyHours.toFloat()) }
    var tariff by remember { mutableStateOf(0.2581f) }

    EcoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    item.categoryTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
            item.energyClassCode?.let { EnergyClassBadge(it) }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${formatNumber(item.powerWatts, 0)} Вт · " +
                "${formatNumber(item.dailyHours, 1)} ч/сут · " +
                "ожидание ${formatNumber(item.standbyWatts, 0)} Вт",
            style = MaterialTheme.typography.bodySmall,
            color = EcoColors.TextSecondary,
        )
        Text(
            "Расход за год: ${formatNumber(item.kwhPerYear, 1)} кВт·ч",
            style = MaterialTheme.typography.labelMedium,
            color = EcoColors.AzureBright,
        )

        Spacer(Modifier.height(8.dp))
        EcoChip(
            label = if (expanded) "Скрыть калькулятор" else "Калькулятор затрат",
            selected = expanded,
            onClick = { expanded = !expanded },
        )

        if (expanded) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = EcoColors.Amber,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "Работа в сутки: ${formatNumber(hours.toDouble(), 1)} ч",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextPrimary,
                )
            }
            Slider(
                value = hours,
                onValueChange = { hours = it },
                valueRange = 0f..24f,
                steps = 23,
                colors = SliderDefaults.colors(
                    thumbColor = EcoColors.Accent,
                    activeTrackColor = EcoColors.Accent,
                    inactiveTrackColor = EcoColors.SurfaceRaised,
                ),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    0.2581f to "Электроплита",
                    0.3037f to "Газ",
                    0.3265f to "Полный",
                ).forEach { (price, label) ->
                    EcoChip(
                        label = label,
                        selected = tariff == price,
                        onClick = { tariff = price },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                when (tariff) {
                    0.3037f -> "Газ — обычный тариф для домов с газовой плитой: 0,3037 Br/кВт·ч."
                    0.3265f -> "Полный — если льготный тариф не положен: 0,3265 Br/кВт·ч."
                    else -> "Электроплита — льготный тариф для домов с электрической плитой: 0,2581 Br/кВт·ч."
                } + " Тарифы Минскэнерго с 01.03.2026.",
                style = MaterialTheme.typography.labelSmall,
                color = EcoColors.TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            val kwhPerYear = item.powerWatts / 1000.0 * hours * 365
            val rubPerYear = kwhPerYear * tariff
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Calculate,
                    contentDescription = null,
                    tint = EcoColors.Accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        "${formatNumber(kwhPerYear, 0)} кВт·ч и " +
                            "${formatNumber(rubPerYear, 2)} Br в год",
                        style = MaterialTheme.typography.titleSmall,
                        color = EcoColors.TextPrimary,
                    )
                    Text(
                        "${formatNumber(rubPerYear / 12, 2)} Br в месяц по тарифу " +
                            "${formatNumber(tariff.toDouble(), 4)} Br/кВт·ч",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingActionCard(item: SavingActionEntity) {
    EcoCard {
        Text(
            item.title,
            style = MaterialTheme.typography.titleMedium,
            color = EcoColors.TextPrimary,
        )
        Text(
            "${applianceWord(item.applianceCount)} · ${item.actionKind.label()}",
            style = MaterialTheme.typography.labelSmall,
            color = EcoColors.Accent,
        )
        item.description?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EcoColors.TextSecondary)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.MonetizationOn,
                contentDescription = null,
                tint = EcoColors.Amber,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                (if (item.costRub == 0.0) "Бесплатно"
                 else "Затраты ${formatNumber(item.costRub)} Br") +
                    " · потеря комфорта ${item.comfortCost} из 3",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextPrimary,
            )
        }
        Spacer(Modifier.height(6.dp))
        EcoProgressBar(
            progress = item.comfortCost / 3f,
            color = if (item.comfortCost >= 2) EcoColors.Danger else EcoColors.Amber,
        )
        item.paybackNote?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = EcoColors.TextSecondary,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}

private fun String.label(): String = when (this) {
    "REPLACE" -> "замена"
    "DISABLE" -> "отключение"
    "REGULATE" -> "регулировка"
    "BEHAVIOR" -> "привычка"
    else -> this
}

@HiltViewModel
class ReferenceViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    val energyClasses = catalogRepository.energyClasses
    val appliances = catalogRepository.appliances
    val savingActions = catalogRepository.savingActions

    fun refresh() {
        viewModelScope.launch { runCatching { catalogRepository.refresh() } }
    }
}
