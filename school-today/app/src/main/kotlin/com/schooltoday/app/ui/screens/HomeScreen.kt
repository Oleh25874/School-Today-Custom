package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.model.NewsItem
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.SectionHeader
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.HomeViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val NewsDateFormat =
    DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("uk"))

@Composable
fun HomeScreen(
    onOpenNews: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenOutages: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenNastyaSchedule: () -> Unit,
    onOpenChat: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        // Картка привітання закріплена зверху екрана.
        CompactInfoCard(state = state)

        Spacer(modifier = Modifier.height(AppSpacing.md))

        // Основний контент: скроллюваний блок, що займає весь вільний простір
        // між карткою привітання й нижнім NavigationBar.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = Spacing.screenHorizontal)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            if (!state.isSignedIn) {
                ConnectAccountCard(onSignIn = onSignIn)
            }

            // Блок «Швидкий доступ» із 8 тайлами у сітці 2×4.
            // Якщо контент не вміщується — він скроллиться.
            SectionHeader(title = stringResource(R.string.home_section_quick))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                // Рядок 1: Новини, Розклад
                HomeTileRow(
                    leftTile = HomeTileData(
                        icon = Icons.Outlined.School,
                        title = stringResource(R.string.home_tab_news),
                        subtitle = stringResource(R.string.home_news_subtitle),
                        onClick = onOpenNews,
                    ),
                    rightTile = HomeTileData(
                        icon = Icons.Outlined.CalendarMonth,
                        title = stringResource(R.string.home_quick_schedule),
                        subtitle = stringResource(R.string.home_quick_schedule_sub),
                        onClick = onOpenSchedule,
                    ),
                )

                // Рядок 2: Щоденник, Оцінки
                HomeTileRow(
                    leftTile = HomeTileData(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        title = stringResource(R.string.home_quick_diary),
                        subtitle = stringResource(R.string.home_quick_diary_sub),
                        onClick = onOpenDiary,
                    ),
                    rightTile = HomeTileData(
                        icon = Icons.Outlined.Insights,
                        title = stringResource(R.string.home_quick_marks),
                        subtitle = stringResource(R.string.home_quick_marks_sub),
                        onClick = onOpenProgress,
                    ),
                )

                // Рядок 3: Відключення світла, Табелі й свідоцтва
                HomeTileRow(
                    leftTile = HomeTileData(
                        icon = Icons.Outlined.Bolt,
                        title = stringResource(R.string.home_quick_outages),
                        subtitle = stringResource(R.string.home_quick_outages_sub),
                        onClick = onOpenOutages,
                    ),
                    rightTile = HomeTileData(
                        icon = Icons.Outlined.WorkspacePremium,
                        title = stringResource(R.string.home_quick_reports),
                        subtitle = stringResource(R.string.home_quick_reports_sub),
                        onClick = onOpenReports,
                    ),
                )

                // Рядок 4: Додатковий розклад (опційно) + Чат (або Чат на всю ширину)
                if (state.showSecondSchedule) {
                    HomeTileRow(
                        leftTile = HomeTileData(
                            icon = Icons.AutoMirrored.Outlined.EventNote,
                            title = state.secondScheduleTitle,
                            subtitle = stringResource(R.string.home_quick_nastya_sub),
                            onClick = onOpenNastyaSchedule,
                        ),
                        rightTile = HomeTileData(
                            icon = Icons.AutoMirrored.Outlined.Chat,
                            title = stringResource(R.string.home_quick_chat),
                            subtitle = stringResource(R.string.home_quick_chat_sub),
                            onClick = onOpenChat,
                        ),
                    )
                } else {
                    HomeTile(
                        tile = HomeTileData(
                            icon = Icons.AutoMirrored.Outlined.Chat,
                            title = stringResource(R.string.home_quick_chat),
                            subtitle = stringResource(R.string.home_quick_chat_sub),
                            onClick = onOpenChat,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppSpacing.xl))
        }
    }
}

data class HomeTileData(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
)

@Composable
private fun HomeTileRow(
    leftTile: HomeTileData,
    rightTile: HomeTileData,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        HomeTile(tile = leftTile, modifier = Modifier.weight(1f))
        HomeTile(tile = rightTile, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun HomeTile(
    tile: HomeTileData,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = tile.onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = tile.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tile.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Неінтерактивна картка привітання у верхній частині екрана. */
@Composable
private fun CompactInfoCard(state: com.schooltoday.app.ui.viewmodel.HomeUiState) {
    val greeting = if (state.name.isBlank()) {
        stringResource(R.string.home_greeting)
    } else {
        stringResource(R.string.home_greeting_name, state.name)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenHorizontal)
            .padding(top = AppSpacing.xs),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!state.isSignedIn) {
                Text(
                    text = stringResource(R.string.home_connect_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Призначити обліковий запис для тих, хто ще не ввійшов. */
@Composable
private fun ConnectAccountCard(onSignIn: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            androidx.compose.material3.Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Outlined.School,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(AppSpacing.sm)
                        .size(24.dp),
                )
            }
            Text(
                text = stringResource(R.string.home_connect_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.home_connect_body),
                style = MaterialTheme.typography.bodyMedium,
            )
            androidx.compose.material3.Button(onClick = onSignIn) {
                Text(stringResource(R.string.action_sign_in))
            }
        }
    }
}