package com.schooltoday.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.ui.theme.Spacing

/** Перше завантаження екрана: порожній простір із індикатором по центру. */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp,
        )
    }
}

/**
 * Помилка завантаження з кнопкою «Повторити». Текст залежить від причини,
 * щоб користувач розумів, чи варто перевіряти інтернет.
 */
@Composable
fun LoadErrorCard(
    error: DataError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String = stringResource(R.string.action_retry),
) {
    val icon: ImageVector
    val title: String
    val body: String
    when (error) {
        DataError.Network -> {
            icon = Icons.Outlined.CloudOff
            title = stringResource(R.string.error_network_title)
            body = stringResource(R.string.error_network_body)
        }

        DataError.Unauthorized -> {
            icon = Icons.Outlined.Lock
            title = stringResource(R.string.error_session_title)
            body = stringResource(R.string.error_session_body)
        }

        is DataError.Unknown -> {
            icon = Icons.Outlined.ErrorOutline
            title = stringResource(R.string.error_unknown_title)
            // Текст сервера/винятку не показуємо: він не локалізований і може
            // містити технічні деталі. Показуємо зрозумілий загальний текст.
            body = stringResource(R.string.error_unknown_body)
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = Spacing.xs),
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onRetry) {
                Text(actionLabel)
            }
        }
    }
}
