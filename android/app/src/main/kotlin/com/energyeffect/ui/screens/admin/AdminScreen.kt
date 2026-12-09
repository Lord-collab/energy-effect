package com.energyeffect.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.repository.AdminRepository
import com.energyeffect.data.prefs.SessionStore
import com.energyeffect.shared.dto.AdminQuestionDto
import com.energyeffect.shared.dto.ApplianceRefDto
import com.energyeffect.shared.dto.TeacherReportDto
import com.energyeffect.shared.dto.TeacherStudentDto
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoSecondaryButton
import com.energyeffect.ui.components.IconAvatar
import com.energyeffect.ui.components.MetricBlock
import com.energyeffect.ui.components.SectionHeader
import com.energyeffect.ui.components.StatPill
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import com.energyeffect.ui.components.friendlyMessage
import javax.inject.Inject

private const val STUDENTS_PREVIEW = 3

@Composable
fun AdminScreen(
    viewModel: AdminViewModel = hiltViewModel(),
) {
    val report = viewModel.report
    val students = viewModel.students
    val questions = viewModel.questions
    val appliances = viewModel.appliances
    val loading = viewModel.loading
    val canEdit = viewModel.canEdit
    val error = viewModel.error
    val context = LocalContext.current
    var studentsExpanded by rememberSaveable { mutableStateOf(false) }
    var questionsExpanded by rememberSaveable { mutableStateOf(false) }
    var appliancesExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingQuestionDelete by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingApplianceDelete by rememberSaveable { mutableStateOf<Int?>(null) }

    // Импорт из файла: спрашиваем документ у системы и отдаём его текст на сервер.
    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text.isNullOrBlank()) viewModel.showError("Не удалось прочитать файл") else viewModel.importQuestionsJson(text)
    }
    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text.isNullOrBlank()) viewModel.showError("Не удалось прочитать файл") else viewModel.importAppliancesCsv(text)
    }

    LaunchedEffect(Unit) { viewModel.refresh() }

    // Результат импорта показываем диалогом: сообщение вверху списка
    // оставалось вне экрана, и казалось, что ничего не произошло.
    viewModel.dialogMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissDialog() },
            title = { Text("Импорт данных") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissDialog() }) {
                    Text("Понятно", color = EcoColors.Accent)
                }
            },
        )
    }

    pendingQuestionDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingQuestionDelete = null },
            title = { Text("Удалить вопрос?") },
            text = { Text("Вопрос #$id будет удалён из банка заданий безвозвратно.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingQuestionDelete = null
                        viewModel.deleteQuestion(id)
                    },
                ) {
                    Text("Удалить", color = EcoColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingQuestionDelete = null }) {
                    Text("Отмена", color = EcoColors.TextSecondary)
                }
            },
        )
    }

    pendingApplianceDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingApplianceDelete = null },
            title = { Text("Удалить прибор?") },
            text = { Text("Прибор #$id исчезнет из справочника и фильтров поиска.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingApplianceDelete = null
                        viewModel.deleteAppliance(id)
                    },
                ) {
                    Text("Удалить", color = EcoColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingApplianceDelete = null }) {
                    Text("Отмена", color = EcoColors.TextSecondary)
                }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    "Админ-панель",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    "Роль: ${if (canEdit) "Администратор" else "Преподаватель"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }

        error?.let {
            item {
                EcoCard(glow = EcoColors.Danger) {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.Danger,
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
                        "Загрузка данных…",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                }
            }
        }

        item {
            SectionHeader("Отчёт преподавателя")
        }
        item {
            EcoCard {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricBlock(
                        value = report.totalStudents.toString(),
                        label = "учащихся",
                        tint = EcoColors.Azure,
                    )
                    MetricBlock(
                        value = "${report.avgAccuracyPct.toInt()} %",
                        label = "средняя точность",
                        tint = EcoColors.Emerald,
                    )
                    MetricBlock(
                        value = report.totalSessions.toString(),
                        label = "сессий",
                        tint = EcoColors.Amber,
                    )
                    MetricBlock(
                        value = report.weakStudents.toString(),
                        label = "сложных случаев",
                        tint = EcoColors.Danger,
                    )
                }
            }
        }

        item {
            SectionHeader("Обучающиеся")
        }
        item {
            Text(
                "Прогресс всех учеников: точность ответов, сессии и слабые темы. " +
                    "По этим данным преподаватель видит, кому нужна помощь.",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
        }

        if (students.isEmpty()) {
            item {
                Text(
                    "Данных об учащихся нет.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EcoColors.TextSecondary,
                )
            }
        } else {
            items(
                if (studentsExpanded) students else students.take(STUDENTS_PREVIEW),
                key = { it.playerId },
            ) { student ->
                StudentCard(student)
            }
            if (students.size > STUDENTS_PREVIEW) {
                item {
                    EcoSecondaryButton(
                        text = if (studentsExpanded) "Свернуть" else "Показать ещё (${students.size})",
                        onClick = { studentsExpanded = !studentsExpanded },
                    )
                }
            }
        }

        item {
            AccordionHeader(
                title = "Банк заданий",
                count = questions.size,
                expanded = questionsExpanded,
                onToggle = { questionsExpanded = !questionsExpanded },
            )
        }

        if (questionsExpanded) {
            item {
                Text(
                    "Все вопросы викторины, из которых приложение составляет задания. " +
                        "Преподаватель их просматривает, администратор удаляет устаревшие.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }

            if (questions.isEmpty()) {
                item {
                    Text(
                        "Вопросы не найдены.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EcoColors.TextSecondary,
                    )
                }
            } else {
                items(questions, key = { it.id }) { question ->
                    QuestionCard(
                        question = question,
                        onDelete = if (canEdit) {
                            { pendingQuestionDelete = question.id }
                        } else {
                            null
                        },
                    )
                }
            }

            if (!canEdit) {
                item {
                    Text(
                        "Режим просмотра: создание, изменение и удаление доступны только администратору.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                }
            }
        }

        item {
            AccordionHeader(
                title = "Приборы",
                count = appliances.size,
                expanded = appliancesExpanded,
                onToggle = { appliancesExpanded = !appliancesExpanded },
            )
        }

        if (appliancesExpanded) {
            item {
                Text(
                    "Справочник приборов и фильтры поиска. Импортированные из CSV приборы " +
                        "появляются здесь; администратор может удалить лишние.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }

            if (appliances.isEmpty()) {
                item {
                    Text(
                        "Приборы не найдены.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EcoColors.TextSecondary,
                    )
                }
            } else {
                items(appliances, key = { it.id }) { appliance ->
                    ApplianceCard(
                        appliance = appliance,
                        onDelete = if (canEdit) {
                            { pendingApplianceDelete = appliance.id }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        if (canEdit) {
            item {
                SectionHeader("Импорт данных")
            }
            item {
                EcoCard {
                    Column {
                        Text(
                            "Массовая загрузка из файла: вопросы — JSON, приборы — CSV. " +
                                "Так банк заданий и справочник приборов пополняются без ручного ввода.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EcoColors.TextSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EcoSecondaryButton(
                                text = if (loading) "Загрузка…" else "Выбрать JSON с вопросами",
                                enabled = !loading,
                                onClick = { jsonPicker.launch(arrayOf("*/*")) },
                            )
                            EcoSecondaryButton(
                                text = if (loading) "Загрузка…" else "Выбрать CSV с приборами",
                                enabled = !loading,
                                onClick = { csvPicker.launch(arrayOf("*/*")) },
                            )
                        }
                    }
                }
            }
        }

        if (loading && students.isEmpty()) {
            item {
                CircularProgressIndicator(
                    Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = EcoColors.Accent,
                )
            }
        }
    }
}

/** Раскрывающаяся секция: длинные списки не растягивают экран. */
@Composable
private fun AccordionHeader(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    EcoCard(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onToggle,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = EcoColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                "$count",
                style = MaterialTheme.typography.bodySmall,
                color = EcoColors.TextSecondary,
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Свернуть" else "Развернуть",
                tint = EcoColors.Accent,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentCard(student: TeacherStudentDto) {
    EcoCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconAvatar(Icons.Rounded.Person, EcoColors.Accent, size = 36)
                Spacer(modifier = Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        student.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = EcoColors.TextPrimary,
                    )
                    Text(
                        "@${student.username} · уровень ${student.levelNo} · ${student.xp} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = EcoColors.TextSecondary,
                    )
                }
                Text(
                    "${student.accuracyPct.toInt()} %",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EcoColors.Accent,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatPill(
                    icon = Icons.Rounded.Quiz,
                    value = "${student.totalAnswers}",
                    label = "ответов",
                    tint = EcoColors.Azure,
                )
                StatPill(
                    icon = Icons.Rounded.Quiz,
                    value = "${student.finishedSessions}",
                    label = "сессий",
                )
                StatPill(
                    icon = Icons.Rounded.EmojiEvents,
                    value = "${student.achievementsUnlocked}",
                    label = "достижений",
                    tint = EcoColors.Amber,
                )
            }

            student.weakestCategory?.let { weak ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "Слабое место: $weak (${student.weakestCategoryPct?.toInt() ?: 0} %)",
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.Danger,
                )
                student.recommendedTopic?.let {
                    Text(
                        "Рекомендуемая тема: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.Accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestionCard(
    question: AdminQuestionDto,
    onDelete: (() -> Unit)?,
) {
    EcoCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "#${question.id} · ${question.topicTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EcoColors.Accent,
                )
                Text(
                    question.questionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = EcoColors.TextPrimary,
                    maxLines = 2,
                )
            }
            onDelete?.let {
                IconButton(onClick = it) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Удалить вопрос",
                        tint = EcoColors.Danger,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            question.options.forEach { option ->
                Text(
                    "• ${option.optionText}" + if (option.isCorrect) "  ✓" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (option.isCorrect) EcoColors.Emerald else EcoColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ApplianceCard(
    appliance: ApplianceRefDto,
    onDelete: (() -> Unit)?,
) {
    EcoCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    appliance.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = EcoColors.TextPrimary,
                )
                Text(
                    listOfNotNull(appliance.code, appliance.categoryTitle).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = EcoColors.TextSecondary,
                )
            }
            onDelete?.let {
                IconButton(onClick = it) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Удалить прибор",
                        tint = EcoColors.Danger,
                    )
                }
            }
        }
    }
}

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val adminRepository: AdminRepository,
    sessionStore: SessionStore,
) : ViewModel() {

    val canEdit: Boolean = sessionStore.role() == "ADMIN"

    var report by mutableStateOf(TeacherReportDto())
        private set

    var students by mutableStateOf<List<TeacherStudentDto>>(emptyList())
        private set

    var questions by mutableStateOf<List<AdminQuestionDto>>(emptyList())
        private set

    var appliances by mutableStateOf<List<ApplianceRefDto>>(emptyList())
        private set

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var dialogMessage by mutableStateOf<String?>(null)
        private set

    fun refresh() {
        viewModelScope.launch {
            loading = true
            error = null
            runCatching { adminRepository.teacherReport() }
                .onSuccess { report = it }
                .onFailure { error = it.friendlyMessage() }
            runCatching { adminRepository.students() }
                .onSuccess { students = it }
                .onFailure { error = it.friendlyMessage() }
            // Весь банк заданий: иначе импортированный вопрос дальше 20-го не найти.
            runCatching { adminRepository.questions(limit = 500) }
                .onSuccess { questions = it }
                .onFailure { error = it.friendlyMessage() }
            runCatching { adminRepository.appliances() }
                .onSuccess { appliances = it }
                .onFailure { error = it.friendlyMessage() }
            loading = false
        }
    }

    fun deleteQuestion(id: Int) {
        viewModelScope.launch {
            runCatching { adminRepository.deleteQuestion(id) }
                .onSuccess { questions = questions.filterNot { it.id == id } }
                .onFailure { error = it.friendlyMessage() }
        }
    }

    fun deleteAppliance(id: Int) {
        viewModelScope.launch {
            runCatching { adminRepository.deleteAppliance(id) }
                .onSuccess { appliances = appliances.filterNot { it.id == id } }
                .onFailure { error = it.friendlyMessage() }
        }
    }

    fun dismissDialog() {
        dialogMessage = null
    }

    fun showError(message: String) {
        error = message
    }

    fun importQuestionsJson(json: String) {
        viewModelScope.launch {
            loading = true
            dialogMessage = null
            error = null
            runCatching { adminRepository.importQuestions(json) }
                .onSuccess { result ->
                    dialogMessage = "Импортировано вопросов: ${result.questions}, вариантов: ${result.options}" +
                        (if (result.errors.isEmpty()) "" else ". Ошибки: ${result.errors.joinToString("; ")}")
                }
                .onFailure { dialogMessage = it.friendlyMessage() }
            refresh()
            loading = false
        }
    }

    fun importAppliancesCsv(csv: String) {
        viewModelScope.launch {
            loading = true
            dialogMessage = null
            error = null
            runCatching { adminRepository.importAppliancesCsv(csv) }
                .onSuccess { result ->
                    dialogMessage = "Импортировано приборов: ${result.appliances}" +
                        (if (result.errors.isEmpty()) "" else ". Ошибки: ${result.errors.joinToString("; ")}")
                }
                .onFailure { dialogMessage = it.friendlyMessage() }
            refresh()
            loading = false
        }
    }
}
