package com.energyeffect.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.prefs.PlayerSession
import com.energyeffect.data.repository.AuthRepository
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.EcoPrimaryButton
import com.energyeffect.ui.components.EcoSecondaryButton
import com.energyeffect.ui.components.friendlyMessage
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun AuthScreen(
    onLoggedIn: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    var passwordVisible by remember { mutableStateOf(false) }

    val error = viewModel.error
    val loading = viewModel.loading

    LaunchedEffect(Unit) {
        if (viewModel.existingSession() != null) onLoggedIn()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(EcoColors.SurfaceRaised)
                .border(1.dp, EcoColors.Stroke, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = EcoColors.TextSecondary,
                modifier = Modifier.size(48.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "ЭнергоЭффект",
            style = MaterialTheme.typography.displayMedium,
            color = EcoColors.TextPrimary,
        )
        Text(
            "Игра по основам энергоэффективности",
            style = MaterialTheme.typography.bodyMedium,
            color = EcoColors.TextSecondary,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(24.dp))

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val segmentColors = SegmentedButtonDefaults.colors(
                activeContainerColor = EcoColors.Accent,
                activeContentColor = Color(0xFF0F1F12),
                activeBorderColor = EcoColors.Accent,
                inactiveContainerColor = EcoColors.SurfaceRaised,
                inactiveContentColor = EcoColors.TextSecondary,
                inactiveBorderColor = EcoColors.Stroke,
            )
            SegmentedButton(
                selected = mode == AuthMode.LOGIN,
                onClick = { mode = AuthMode.LOGIN },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = segmentColors,
            ) { Text("Вход") }
            SegmentedButton(
                selected = mode == AuthMode.REGISTER,
                onClick = { mode = AuthMode.REGISTER },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = segmentColors,
            ) { Text("Регистрация") }
        }

        Spacer(Modifier.height(16.dp))

        EcoCard {
            AuthField(
                value = viewModel.username,
                onValueChange = { viewModel.username = it },
                label = "Логин",
                keyboardType = KeyboardType.Ascii,
            )

            if (mode == AuthMode.REGISTER) {
                Spacer(Modifier.height(12.dp))
                AuthField(
                    value = viewModel.displayName,
                    onValueChange = { viewModel.displayName = it },
                    label = "Отображаемое имя",
                )
                Spacer(Modifier.height(12.dp))
                AuthField(
                    value = viewModel.email,
                    onValueChange = { viewModel.email = it },
                    label = "Email (необязательно)",
                    keyboardType = KeyboardType.Email,
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = viewModel.password,
                onValueChange = { viewModel.password = it },
                label = { Text("Пароль") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (passwordVisible) VisualTransformation.None
                else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = ecoFieldColors(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Rounded.VisibilityOff
                            else Icons.Rounded.Visibility,
                            contentDescription = "Показать пароль",
                            tint = EcoColors.TextSecondary,
                        )
                    }
                },
            )

            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error,
                    color = EcoColors.Danger,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(16.dp))
            EcoPrimaryButton(
                text = when {
                    loading -> "Подождите…"
                    mode == AuthMode.LOGIN -> "Войти"
                    else -> "Создать аккаунт"
                },
                icon = Icons.Rounded.Bolt,
                enabled = !loading,
                onClick = {
                    if (mode == AuthMode.LOGIN) viewModel.login(onLoggedIn)
                    else viewModel.register(onLoggedIn)
                },
            )
            Spacer(Modifier.height(10.dp))
            EcoSecondaryButton(
                text = "Войти как гость",
                enabled = !loading,
                onClick = { viewModel.guest(onLoggedIn) },
            )
        }

        Spacer(Modifier.height(16.dp))

        EcoCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                "Демонстрационные учётные записи",
                style = MaterialTheme.typography.titleSmall,
                color = EcoColors.TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            listOf(
                "demo / demo-demo — игрок",
                "anna / demo-anna — сильный игрок",
                "ivan / demo-ivan — начинающий",
                "teacher / demo-teacher — преподаватель",
                "admin / demo-admin — администратор",
            ).forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = EcoColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = ecoFieldColors(),
    )
}

@Composable
private fun ecoFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = EcoColors.Accent,
    unfocusedBorderColor = EcoColors.Stroke,
    focusedTextColor = EcoColors.TextPrimary,
    unfocusedTextColor = EcoColors.TextPrimary,
    focusedLabelColor = EcoColors.Accent,
    unfocusedLabelColor = EcoColors.TextSecondary,
    cursorColor = EcoColors.Accent,
)

private enum class AuthMode { LOGIN, REGISTER }

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    var username by mutableStateOf("")
    var displayName by mutableStateOf("")
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun login(onSuccess: () -> Unit) = submit(onSuccess) {
        auth.login(username, password)
    }

    suspend fun existingSession(): PlayerSession? = auth.currentSession.first()

    fun register(onSuccess: () -> Unit) = submit(onSuccess) {
        auth.register(
            username = username,
            displayName = displayName.ifBlank { username },
            password = password,
            email = email.takeIf { it.isNotBlank() },
        )
    }

    fun guest(onSuccess: () -> Unit) = submit(onSuccess) {
        auth.guest()
    }

    private fun submit(onSuccess: () -> Unit, block: suspend () -> Unit) {
        if (loading) return
        loading = true
        error = null
        viewModelScope.launch {
            try {
                block()
                onSuccess()
            } catch (e: Exception) {
                error = e.friendlyMessage()
            } finally {
                loading = false
            }
        }
    }
}
