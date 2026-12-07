package com.schooltoday.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.LocalWarningColor

enum class ChipTone { Neutral, Info, Success, Warning, Danger }

/**
 * Невеликий статус-чип: «виконано», «змінено», «пропуск».
 * Тон задає пару кольорів, тож компонент працює в обох темах.
 */
@Composable
fun StatusChip(
    text: String,
    modifier: Modifier = Modifier,
    tone: ChipTone = ChipTone.Neutral,
) {
    val content = chipContentColor(tone)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = content.copy(alpha = 0.13f),
        contentColor = content,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
        )
    }
}

@Composable
private fun chipContentColor(tone: ChipTone): Color = when (tone) {
    ChipTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    ChipTone.Info -> MaterialTheme.colorScheme.primary
    ChipTone.Success -> LocalSuccessColor.current
    ChipTone.Warning -> LocalWarningColor.current
    ChipTone.Danger -> MaterialTheme.colorScheme.error
}
