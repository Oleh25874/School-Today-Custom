package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Button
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
import androidx.compose.runtime.saveable.rememberSaveable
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

private val NewsDateFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("uk"))

@Composable
fun HomeScreen(
    onOpenSchedule: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenHomework: () -> Unit,
    onOpenChat: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val today = remember {
        val formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("uk"))
        LocalDate.now().format(formatter).replaceFirstChar { it.uppercase() }
    }

    val scheduleLabel = stringResource(R.string.home_quick_schedule)
    val marksLabel = stringResource(R.string.home_quick_marks)
    val homeworkLabel = stringResource(R.string.home_quick_homework)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            top = Spacing.sm,
            bottom = Spacing.screenBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            ScreenHeader(
                title = if (state.name.isBlank()) {
                    stringResource(R.string.home_greeting)
                } else {
                    stringResource(R.string.home_greeting_name, state.name)
                },
                subtitle = today,
            )
        }

        if (!state.isSignedIn) {
            item {
                ConnectAccountCard(onSignIn = onSignIn)
            }
        } else {
            item {
                DayOverviewCard(
                    lessonsCount = state.lessons.size,
                    homeworkCount = state.homeworkCount,
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SectionHeader(title = stringResource(R.string.home_section_quick))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    CompactActionCard(
                        icon = Icons.Outlined.CalendarMonth,
                        title = scheduleLabel,
                        subtitle = stringResource(R.string.home_quick_schedule_sub),
                        onClick = onOpenSchedule,
                        modifier = Modifier.weight(1f),
                    )
                    CompactActionCard(
                        icon = Icons.Outlined.Insights,
                        title = marksLabel,
                        subtitle = stringResource(R.string.home_quick_marks_sub),
                        onClick = onOpenDiary,
                        modifier = Modifier.weight(1f),
                    )
                    CompactActionCard(
                        icon = Icons.AutoMirrored.Outlined.Assignment,
                        title = homeworkLabel,
                        subtitle = stringResource(R.string.home_quick_homework_sub),
                        onClick = onOpenHomework,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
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

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionHeader(
                        title = stringResource(R.string.home_section_news),
                        modifier = Modifier.weight(1f),
                    )
                    if (!state.isSignedIn) {
                        StatusChip(
                            text = stringResource(R.string.home_soon_chip),
                            tone = ChipTone.Info,
                        )
                    }
                }
                if (state.isSignedIn && state.news.isNotEmpty()) {
                    state.news.forEach { news ->
                        NewsCard(news = news)
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(Spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                        ) {
                            Text(
                                text = stringResource(R.string.home_news_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (state.isSignedIn) {
                                    stringResource(R.string.home_news_empty_signed_in)
                                } else {
                                    stringResource(R.string.home_news_empty_body)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Короткий огляд дня для того, хто вже ввійшов. */
@Composable
private fun DayOverviewCard(lessonsCount: Int, homeworkCount: Int) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.xl),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = lessonsCount.toString(),
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = com.schooltoday.app.ui.util.ukPlural(
                        lessonsCount,
                        stringResource(R.string.lessons_one),
                        stringResource(R.string.lessons_few),
                        stringResource(R.string.lessons_many),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = homeworkCount.toString(),
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = stringResource(R.string.home_homework_left),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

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
            Button(onClick = onSignIn) {
                Text(stringResource(R.string.action_sign_in))
            }
        }
    }
}

/** Оголошення школи: title, початок тексту й «Читати далі». */
@Composable
private fun NewsCard(news: NewsItem) {
    var expanded by rememberSaveable(news.id) { mutableStateOf(false) }
    // Показуємо «Читати далі» лише тоді, коли текст справді не вліз у три
    // рядки: рахувати символи не можна — на вузькому екрані 150 символів уже
    // обрізаються, і частина оголошення лишалася б недоступною.
    var isOverflowing by rememberSaveable(news.id) { mutableStateOf(false) }
    val meta = listOfNotNull(
        news.author.takeIf { it.isNotBlank() },
        news.published?.format(NewsDateFormat),
    ).joinToString(" · ")

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = news.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (news.isNew) {
                    StatusChip(
                        text = stringResource(R.string.news_new_chip),
                        tone = ChipTone.Info,
                    )
                }
            }
            Text(
                text = news.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    // Після розгортання переповнення зникає, тому стан
                    // оновлюємо тільки для згорнутого тексту.
                    if (!expanded) isOverflowing = result.hasVisualOverflow
                },
            )
            if (isOverflowing || expanded) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (expanded) R.string.news_collapse else R.string.news_read_more,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
