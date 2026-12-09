package com.energyeffect.ui.screens.search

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.repository.SearchRepository
import com.energyeffect.shared.dto.SearchFacetsDto
import com.energyeffect.shared.dto.SearchResultDto
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoChip
import com.energyeffect.ui.components.ErrorBanner
import com.energyeffect.ui.components.StatPill
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun SearchScreen(
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val facets = viewModel.facets
    val results = viewModel.results
    val total = viewModel.total
    val loading = viewModel.loading
    val query = viewModel.query
    val error = viewModel.error

    LaunchedEffect(Unit) { viewModel.loadFacets() }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.updateQuery(it) },
            placeholder = { Text("Ключевые слова: лампа, утепление…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.updateQuery("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Очистить")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = EcoColors.Accent,
                unfocusedBorderColor = EcoColors.Stroke,
                focusedContainerColor = EcoColors.Surface,
                unfocusedContainerColor = EcoColors.Surface,
                focusedTextColor = EcoColors.TextPrimary,
                unfocusedTextColor = EcoColors.TextPrimary,
                focusedPlaceholderColor = EcoColors.TextMuted,
                unfocusedPlaceholderColor = EcoColors.TextMuted,
                focusedLeadingIconColor = EcoColors.Accent,
                unfocusedLeadingIconColor = EcoColors.TextMuted,
                focusedTrailingIconColor = EcoColors.TextSecondary,
                unfocusedTrailingIconColor = EcoColors.TextSecondary,
                cursorColor = EcoColors.Accent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )

        val current = facets
        if (current != null) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    EcoChip(
                        label = "Любой тип",
                        selected = viewModel.questionType == null,
                        onClick = { viewModel.updateQuestionType(null) },
                    )
                }
                items(current.questionTypes) { type ->
                    EcoChip(
                        label = type.shortType(),
                        selected = viewModel.questionType == type,
                        onClick = {
                            viewModel.updateQuestionType(
                                if (viewModel.questionType == type) null else type,
                            )
                        },
                    )
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    EcoChip(
                        label = "Любая сложность",
                        selected = viewModel.difficultyId == null,
                        onClick = { viewModel.updateDifficulty(null) },
                    )
                }
                items(current.difficulties) { level ->
                    EcoChip(
                        label = "${level.levelNo} — ${level.title}",
                        selected = viewModel.difficultyId == level.id,
                        onClick = {
                            viewModel.updateDifficulty(
                                if (viewModel.difficultyId == level.id) null else level.id,
                            )
                        },
                    )
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    EcoChip(
                        label = "Любой прибор",
                        selected = viewModel.applianceId == null,
                        onClick = { viewModel.updateAppliance(null) },
                    )
                }
                items(current.appliances.take(12)) { appliance ->
                    EcoChip(
                        label = appliance.title.take(22),
                        selected = viewModel.applianceId == appliance.id,
                        onClick = {
                            viewModel.updateAppliance(
                                if (viewModel.applianceId == appliance.id) null else appliance.id,
                            )
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                when {
                    error != null -> "Ошибка загрузки"
                    total > 0 -> "Найдено: $total"
                    else -> "Ничего не найдено"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (error != null) EcoColors.Danger else EcoColors.TextPrimary,
            )
            if (loading) {
                CircularProgressIndicator(
                    Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = EcoColors.Accent,
                )
            }
        }

        if (error != null) {
            ErrorBanner(
                error = error,
                onRetry = { viewModel.retry() },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // Догружаем следующую страницу, когда до конца списка осталось две карточки.
        val listState = rememberLazyListState()
        val lastVisible by remember {
            derivedStateOf { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
        }
        LaunchedEffect(lastVisible, results.size) {
            if (viewModel.hasMore && lastVisible >= results.lastIndex - 2) viewModel.loadMore()
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(results, key = { it.questionId }) { item -> SearchResultCard(item) }

            if (viewModel.loadingMore) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = EcoColors.Accent,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchResultCard(item: SearchResultDto) {
    EcoCard(contentPadding = PaddingValues(14.dp)) {
        Text(
            "${item.topicTitle} · ${item.categoryTitle}",
            style = MaterialTheme.typography.labelSmall,
            color = EcoColors.Accent,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            item.text,
            style = MaterialTheme.typography.bodyLarge,
            color = EcoColors.TextPrimary,
        )
        item.explanation?.takeIf { it.isNotBlank() }?.let { explanation ->
            Spacer(Modifier.height(6.dp))
            Text(
                explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = EcoColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StatPill(
                icon = Icons.Rounded.FilterList,
                value = item.questionType.shortType(),
                tint = EcoColors.Azure,
            )
            StatPill(
                icon = Icons.Rounded.FilterList,
                value = "сложность ${item.difficultyLevel}",
                tint = EcoColors.Amber,
            )
            StatPill(
                icon = Icons.Rounded.FilterList,
                value = "${item.basePoints} очков",
                tint = EcoColors.Accent,
            )
        }
    }
}

private fun String.shortType(): String = when (this) {
    "ONE_CHOICE" -> "Один вариант"
    "MULTI_CHOICE" -> "Несколько вариантов"
    "TRUE_FALSE" -> "Верно / неверно"
    "NUMERIC" -> "Числовой"
    else -> this
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
) : ViewModel() {

    private val PAGE_SIZE = 50

    var query by mutableStateOf("")
        private set

    var questionType by mutableStateOf<String?>(null)
        private set

    var difficultyId by mutableStateOf<Int?>(null)
        private set

    var applianceId by mutableStateOf<Int?>(null)
        private set

    var results by mutableStateOf<List<SearchResultDto>>(emptyList())
        private set

    var total by mutableStateOf(0)
        private set

    var loading by mutableStateOf(false)
        private set

    var loadingMore by mutableStateOf(false)
        private set

    var hasMore by mutableStateOf(false)
        private set

    private var offset = 0

    var error by mutableStateOf<String?>(null)
        private set

    var facets by mutableStateOf<SearchFacetsDto?>(null)
        private set

    private var searchJob: kotlinx.coroutines.Job? = null

    init {
        search()
    }

    fun loadFacets() {
        viewModelScope.launch {
            runCatching { searchRepository.facets() }.onSuccess { facets = it }
        }
    }

    fun retry() {
        search()
    }

    fun updateQuery(value: String) {
        query = value
        scheduleSearch()
    }

    fun updateQuestionType(value: String?) {
        questionType = value
        search()
    }

    fun updateDifficulty(value: Int?) {
        difficultyId = value
        search()
    }

    fun updateAppliance(value: Int?) {
        applianceId = value
        search()
    }

    private fun scheduleSearch() {
        searchJob?.cancel()
        // Пока идёт задержка ввода, старую страницу не догружаем.
        hasMore = false
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            search()
        }
    }

    private suspend fun fetch(offset: Int) = searchRepository.search(
        query = query,
        questionType = questionType,
        difficultyId = difficultyId,
        applianceId = applianceId,
        limit = PAGE_SIZE,
        offset = offset,
    )

    fun loadMore() {
        if (loading || loadingMore || !hasMore) return
        viewModelScope.launch {
            loadingMore = true
            val start = offset
            runCatching { fetch(start) }.onSuccess {
                results = results + it.items
                offset = start + it.items.size
                hasMore = it.items.isNotEmpty() && offset < it.total
            }.onFailure {
                // Не повторяем запрос на каждом кадре прокрутки: сеть уже не отвечает.
                hasMore = false
            }
            loadingMore = false
        }
    }

    private fun search() {
        viewModelScope.launch {
            loading = true
            error = null
            runCatching { fetch(0) }.onSuccess {
                results = it.items
                total = it.total
                offset = it.items.size
                hasMore = offset < it.total
            }.onFailure {
                results = emptyList()
                total = 0
                offset = 0
                hasMore = false
                error = it.friendlyMessage()
            }
            loading = false
        }
    }
}
