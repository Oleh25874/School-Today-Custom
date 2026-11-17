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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.CompactActionCard
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.SectionHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.HomeViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val NewsDateFormat =
    DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("uk"))

@Composable
fun HomeScreen(
    onOpenSchedule: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenNews: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        // Картка привітання закріплена зверху екрана.
        CompactInfoCard(state = state)

        // Увесь вільний простір між карткою привітання й нижнім NavigationBar
        // віддаємо центральному контейнеру, ччий вміст центрується по вертикалі.
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SectionHeader(title = stringResource(R.string.home_section_quick))

            if (!state.isSignedIn) {
                Spacer(modifier = Modifier.height(Spacing.md))
                ConnectAccountCard(onSignIn = onSignIn)
            } else {
                // Бокз «Новини» на всю ширину зверху над сіткою 2×2.
                CompactActionCard(
                    icon = Icons.Outlined.School,
                    title = stringResource(R.string.home_tab_news),
                    subtitle = stringResource(R.string.home_news_subtitle),
                    onClick = onOpenNews,
                    modifier = Modifier.fillMaxWidth().widthIn(min = 700.dp),
                )

                Spacer(modifier = Modifier.height(Spacing.md))

                // Сітка 2×2 з основними швидкими діями: однаковий відступ по всіх
                // сторонах хреста (і між картками в рядку, і між рядками).
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(min = 700.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        CompactActionCard(
                            icon = Icons.Outlined.CalendarMonth,
                            title = stringResource(R.string.home_quick_schedule),
                            subtitle = stringResource(R.string.home_quick_schedule_sub),
                            onClick = onOpenSchedule,
                            modifier = Modifier.weight(1f),
                        )
                        CompactActionCard(
                            icon = Icons.Outlined.Insights,
                            title = stringResource(R.string.home_quick_marks),
                            subtitle = stringResource(R.string.home_quick_marks_sub),
                            onClick = onOpenProgress,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        CompactActionCard(
                            icon = Icons.AutoMirrored.Outlined.Assignment,
                            title = stringResource(R.string.home_quick_homework),
                            subtitle = stringResource(R.string.home_quick_homework_sub),
                            onClick = onOpenHomework,
                            modifier = Modifier.weight(1f),
                        )
                        CompactActionCard(
                            icon = Icons.AutoMirrored.Outlined.Chat,
                            title = stringResource(R.string.home_quick_chat),
                            subtitle = stringResource(R.string.home_quick_chat_sub),
                            onClick = onOpenChat,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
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
            .height(100.dp),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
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
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Outlined.School,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(26.dp),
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
