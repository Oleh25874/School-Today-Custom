package com.schooltoday.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.schooltoday.app.R
import com.schooltoday.app.ui.components.QuickActionCard
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.navigation.Routes
import com.schooltoday.app.ui.theme.LocalAccentPalette
import com.schooltoday.app.ui.theme.Spacing

/**
 * Вісім розділів сітки «Навчання» — та сама структура, що у старому застосунку.
 * [route] = null означає, що розділ ще не реалізований.
 */
enum class StudySection(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val route: String?,
) {
    Diary(R.string.study_diary, Icons.AutoMirrored.Outlined.MenuBook, Routes.Diary),
    Rewards(R.string.study_rewards, Icons.Outlined.EmojiEvents, Routes.Rewards),
    Tasks(R.string.study_tasks, Icons.AutoMirrored.Outlined.Assignment, Routes.Homework),
    Tests(R.string.study_tests, Icons.Outlined.Quiz, null),
    Courses(R.string.study_courses, Icons.Outlined.School, null),
    Progress(R.string.study_progress, Icons.Outlined.Insights, Routes.Progress),
    Certificates(R.string.study_certificates, Icons.Outlined.WorkspacePremium, Routes.Reports),
    Library(R.string.study_library, Icons.Outlined.LocalLibrary, null),
}

@Composable
fun StudyScreen(
    onOpenSection: (StudySection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = LocalAccentPalette.current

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
                subtitle = stringResource(R.string.study_subtitle),
            )
        }
        items(StudySection.entries, key = { it.name }) { section ->
            QuickActionCard(
                icon = section.icon,
                title = stringResource(section.labelRes),
                colors = accents[section.ordinal % accents.size],
                onClick = { onOpenSection(section) },
            )
        }
    }
}
