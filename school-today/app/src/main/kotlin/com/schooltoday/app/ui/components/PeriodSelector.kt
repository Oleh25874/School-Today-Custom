package com.schooltoday.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.schooltoday.app.model.NamedPeriod
import com.schooltoday.app.ui.theme.Spacing

/**
 * Перемикач семестрів. Одна й та сама стрічка для щоденника, успішності
 * й відвідуваності — так користувач не має згадувати, де який перемикач.
 */
@Composable
fun PeriodSelector(
    periods: List<NamedPeriod>,
    selectedId: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (periods.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        periods.forEach { period ->
            FilterChip(
                selected = period.id == selectedId,
                onClick = { onSelect(period.id) },
                label = {
                    Text(
                        text = period.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}
