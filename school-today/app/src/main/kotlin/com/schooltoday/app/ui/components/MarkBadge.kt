package com.schooltoday.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.schooltoday.app.ui.theme.AppDesignStyle
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.LocalSuccessColor
import com.schooltoday.app.ui.theme.LocalWarningColor

/** Тон оцінки: відмінно, добре, задовільно, низько, пропуск. */
enum class MarkTone { Excellent, Good, Fair, Low, Missing }

/** Визначає тон за числовою оцінкою 1–12; усе інше — пропуск. */
fun markToneOf(value: String): MarkTone = when (value.trim().toIntOrNull()) {
    null -> MarkTone.Missing
    in 10..12 -> MarkTone.Excellent
    in 7..9 -> MarkTone.Good
    in 4..6 -> MarkTone.Fair
    else -> MarkTone.Low
}

/**
 * Кругла оцінка в кольорі тону. Розмір фіксований, щоб рядок оцінок
 * не «стрибав» при різних значеннях.
 */
@Composable
fun MarkBadge(
    value: String,
    modifier: Modifier = Modifier,
    tone: MarkTone = markToneOf(value),
) {
    val content = markToneContentColor(tone)
    val spec = LocalAppDesignSpec.current
    val shape = if (spec.style == AppDesignStyle.CLASSIC) {
        CircleShape
    } else {
        RoundedCornerShape(spec.badgeRadius)
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .background(color = content.copy(alpha = 0.14f), shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = if (spec.useTabularNums) "tnum" else null,
            ),
            fontWeight = FontWeight.Bold,
            color = content,
        )
    }
}

@Composable
internal fun markToneContentColor(tone: MarkTone): Color = when (tone) {
    MarkTone.Excellent -> LocalSuccessColor.current
    MarkTone.Good -> MaterialTheme.colorScheme.primary
    MarkTone.Fair -> LocalWarningColor.current
    MarkTone.Low -> MaterialTheme.colorScheme.error
    MarkTone.Missing -> MaterialTheme.colorScheme.onSurfaceVariant
}
