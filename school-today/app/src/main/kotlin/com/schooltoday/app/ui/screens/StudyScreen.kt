package com.schooltoday.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.schooltoday.app.R
import com.schooltoday.app.ui.components.QuickActionCard
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.theme.LocalAccentPalette
import com.schooltoday.app.ui.theme.Spacing

private data class StudyCard(
    @StringRes val titleRes: Int,
    val icon: ImageVector,
)

// Ті самі вісім розділів, що в сітці «Навчання» старого застосунку.
private val StudyCards = listOf(
    StudyCard(R.string.study_diary, Icons.Outlined.MenuBook),
    StudyCard(R.string.study_rewards, Icons.Outlined.EmojiEvents),
    StudyCard(R.string.study_tasks, Icons.Outlined.Assignment),
    StudyCard(R.string.study_tests, Icons.Outlined.Quiz),
    StudyCard(R.string.study_courses, Icons.Outlined.School),
    StudyCard(R.string.study_progress, Icons.Outlined.Insights),
    StudyCard(R.string.study_certificates, Icons.Outlined.WorkspacePremium),
    StudyCard(R.string.study_library, Icons.Outlined.LocalLibrary),
)

@Composable
fun StudyScreen(
    onOpenSection: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = LocalAccentPalette.current
    val subtitle = stringResource(R.string.study_subtitle)

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            top = Spacing.sm,
            bottom = Spacing.screenBottom,
        ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenHeader(
                title = stringResource(R.string.study_title),
                subtitle = subtitle,
            )
        }
        itemsIndexed(StudyCards, key = { _, card -> card.titleRes }) { index, card ->
            val title = stringResource(card.titleRes)
            QuickActionCard(
                icon = card.icon,
                title = title,
                colors = accents[index % accents.size],
                onClick = { onOpenSection(title) },
            )
        }
    }
}
