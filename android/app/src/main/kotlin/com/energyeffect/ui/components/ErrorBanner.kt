package com.energyeffect.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.energyeffect.data.remote.ApiException

/** Плашка нужна, чтобы «пустой экран» и «сервер недоступен» не выглядели одинаково. */
@Composable
fun ErrorBanner(
    error: String?,
    onRetry: (() -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (error.isNullOrBlank()) return
    val sessionExpired = error.startsWith("Сессия истекла")

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    "Не удалось загрузить данные",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            if (onRetry != null || (sessionExpired && onLogout != null)) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onRetry != null) {
                        Button(onClick = onRetry) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Повторить")
                        }
                    }
                    if (sessionExpired && onLogout != null) {
                        OutlinedButton(onClick = onLogout) {
                            Text("Выйти")
                        }
                    }
                }
            }
        }
    }
}

fun Throwable.friendlyMessage(): String {
    val raw = message ?: "Неизвестная ошибка"
    val status = (this as? ApiException)?.status
    return when {
        status == 401 || raw.contains("Токен недействителен") ->
            "Сессия истекла. Войдите заново."
        status == 403 || raw.contains("Недостаточно прав") ->
            "Недостаточно прав для этого раздела."
        raw.contains("503") || raw.contains("База данных временно недоступна") ->
            "Сервер не может получить данные из базы. Проверьте, что база данных запущена."
        raw.contains("Failed to connect", true) ||
            raw.contains("ConnectException", true) ||
            raw.contains("timeout", true) ->
            "Нет связи с сервером. Он должен быть запущен на компьютере: " +
                "pwsh -File .\\start-all.ps1"
        raw.length > 160 -> raw.take(157) + "…"
        else -> raw
    }
}
