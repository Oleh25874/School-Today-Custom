package com.schooltoday.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.Spacing

/** Перше завантаження екрана: анімовані Shimmer-скелетони замість порожнього спінера. */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    val spec = LocalAppDesignSpec.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_shift",
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.95f)
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift - 300f, 0f),
        end = Offset(shift, 180f),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        repeat(4) { index ->
            AppCard(
                contentPadding = PaddingValues(AppSpacing.lg),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.55f else 0.7f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(spec.badgeRadius))
                            .background(brush),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(spec.badgeRadius))
                            .background(brush),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(spec.badgeRadius))
                            .background(brush),
                    )
                }
            }
        }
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

    AppCard(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.sm),
    ) {
        Column(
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
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(top = Spacing.xs),
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onRetry) {
                Text(actionLabel)
            }
        }
    }
}
