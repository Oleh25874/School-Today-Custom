package com.schooltoday.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.model.ClassMessage
import com.schooltoday.app.model.ClassReaction
import com.schooltoday.app.model.ClassTeacher
import com.schooltoday.app.model.Classmate
import com.schooltoday.app.model.formatBirthday
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.RemoteImage
import com.schooltoday.app.ui.components.ScreenHeader
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.util.ukPlural
import com.schooltoday.app.ui.viewmodel.ClassUiState
import com.schooltoday.app.ui.viewmodel.ClassViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MessageDateFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("uk"))

private enum class ClassSection { Wall, Pupils, Teachers }

/**
 * «Клас»: стіна повідомлень класного керівника, список однокласників та вчителі.
 */
@Composable
fun ClassScreen(
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error
    var section by rememberSaveable { mutableStateOf(ClassSection.Wall) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                top = Spacing.sm,
            ),
        ) {
            ScreenHeader(
                title = stringResource(R.string.tab_class),
                subtitle = state.className.ifBlank {
                    stringResource(
                        when (section) {
                            ClassSection.Wall -> R.string.class_wall_subtitle
                            ClassSection.Pupils -> R.string.class_subtitle
                            ClassSection.Teachers -> R.string.class_teachers_subtitle
                        },
                    )
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(
                    selected = section == ClassSection.Wall,
                    onClick = { section = ClassSection.Wall },
                    label = { Text(stringResource(R.string.class_section_wall)) },
                )
                FilterChip(
                    selected = section == ClassSection.Pupils,
                    onClick = { section = ClassSection.Pupils },
                    label = { Text(stringResource(R.string.class_section_pupils)) },
                )
                FilterChip(
                    selected = section == ClassSection.Teachers,
                    onClick = { section = ClassSection.Teachers },
                    label = { Text(stringResource(R.string.class_section_teachers)) },
                )
            }
        }

        Spacer(Modifier.height(Spacing.md))

        when {
            state.isInitialLoading -> LoadingState()

            error == DataError.Unauthorized -> LoadErrorCard(
                error = error,
                onRetry = onSignIn,
                actionLabel = stringResource(R.string.action_sign_in),
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
            )

            error != null && state.pupils.isEmpty() && state.teachers.isEmpty() && state.messages.isEmpty() ->
                LoadErrorCard(
                    error = error,
                    onRetry = viewModel::load,
                    modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
                )

            section == ClassSection.Wall -> WallSection(
                state = state,
                onRetry = viewModel::load,
            )

            section == ClassSection.Pupils -> PupilsSection(state = state)

            else -> TeachersSection(state = state)
        }
    }
}

@Composable
private fun WallSection(
    state: ClassUiState,
    onRetry: () -> Unit,
) {
    val messagesError = state.messagesError
    when {
        messagesError == DataError.Unauthorized -> LoadErrorCard(
            error = messagesError,
            onRetry = onRetry,
            modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
        )

        messagesError != null && state.messages.isEmpty() -> LoadErrorCard(
            error = messagesError,
            onRetry = onRetry,
            modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
        )

        state.messages.isEmpty() -> EmptyWall()

        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                bottom = Spacing.screenBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(
                state.messages,
                key = { "message-${it.id}" },
                contentType = { "class-message" },
            ) { message ->
                ClassMessageCard(
                    message = message,
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun PupilsSection(state: ClassUiState) {
    if (state.pupils.isEmpty()) {
        Text(
            text = stringResource(R.string.class_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            bottom = Spacing.screenBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "class-summary", contentType = "class-summary") {
            ClassSummary(
                className = state.className,
                pupilsCount = state.pupils.size,
            )
        }
        items(
            state.pupils,
            key = { it.id },
            contentType = { "classmate" },
        ) { classmate ->
            ClassmateRow(
                classmate = classmate,
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun TeachersSection(state: ClassUiState) {
    if (state.teachers.isEmpty()) {
        Text(
            text = stringResource(R.string.class_teachers_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            bottom = Spacing.screenBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "teachers-summary", contentType = "teachers-summary") {
            val countText = stringResource(
                R.string.class_teachers_count,
                state.teachers.size,
                ukPlural(
                    state.teachers.size,
                    stringResource(R.string.class_teachers_one),
                    stringResource(R.string.class_teachers_few),
                    stringResource(R.string.class_teachers_many),
                ),
            )
            ClassSummary(
                className = state.className,
                subtitle = countText,
            )
        }
        items(
            state.teachers,
            key = { "${it.id}-${it.name}" },
            contentType = { "teacher" },
        ) { teacher ->
            TeacherRow(
                teacher = teacher,
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun EmptyWall() {
    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenHorizontal),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(
                imageVector = Icons.Outlined.Forum,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.class_wall_empty_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.class_wall_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ClassMessageCard(
    message: ClassMessage,
    modifier: Modifier = Modifier,
) {
    val sender = message.sender.ifBlank { stringResource(R.string.class_message_author_unknown) }
    val date = message.created?.format(MessageDateFormat)

    AppCard(
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initialsOf(sender),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sender,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (date != null) {
                        Text(
                            text = date,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (message.isLesson) {
                    StatusChip(
                        text = stringResource(R.string.class_message_lesson),
                        tone = ChipTone.Info,
                    )
                }
            }

            if (message.header.isNotBlank()) {
                Text(
                    text = message.header,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
            Text(
                text = message.message,
                style = MaterialTheme.typography.bodyMedium,
            )

            if (message.reactions.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    message.reactions.take(4).forEach { reaction ->
                        ReactionChip(reaction)
                    }
                }
            }

            if (message.attachments > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = Spacing.xs),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AttachFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(
                            R.string.class_message_files,
                            message.attachments,
                            ukPlural(
                                message.attachments,
                                stringResource(R.string.class_file_one),
                                stringResource(R.string.class_file_few),
                                stringResource(R.string.class_file_many),
                            ),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReactionChip(reaction: ClassReaction) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = if (reaction.count > 0) {
                "${reaction.name} ${reaction.count}"
            } else {
                reaction.name
            },
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
        )
    }
}

@Composable
private fun ClassSummary(
    className: String,
    pupilsCount: Int = 0,
    subtitle: String? = null,
) {
    val countLabel = subtitle ?: stringResource(
        R.string.class_count,
        pupilsCount,
        ukPlural(
            pupilsCount,
            stringResource(R.string.class_pupils_one),
            stringResource(R.string.class_pupils_few),
            stringResource(R.string.class_pupils_many),
        ),
    )
    AppCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentPadding = PaddingValues(AppSpacing.lg),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = className.ifBlank { stringResource(R.string.tab_class) },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun ClassmateRow(
    classmate: Classmate,
    modifier: Modifier = Modifier,
) {
    AppCard(
        containerColor = if (classmate.isMine) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            null
        },
        contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            PersonAvatar(
                name = classmate.name,
                avatarUrl = classmate.avatarUrl,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = classmate.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (classmate.isMine) {
                        Text(
                            text = stringResource(R.string.label_me),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                val birthday = formatBirthday(classmate.birthday)
                if (birthday != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = birthday,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherRow(
    teacher: ClassTeacher,
    modifier: Modifier = Modifier,
) {
    AppCard(
        contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            PersonAvatar(
                name = teacher.name,
                avatarUrl = teacher.avatarUrl,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = teacher.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (teacher.role.isNotBlank()) {
                    Text(
                        text = teacher.role,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonAvatar(
    name: String,
    avatarUrl: String?,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initialsOf(name),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        if (!avatarUrl.isNullOrBlank()) {
            RemoteImage(
                url = avatarUrl,
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** «Максим Мельник» → «ММ». Одна літера, якщо в імені лише одне слово. */
private fun initialsOf(name: String): String = name
    .trim()
    .split(Regex("\\s+"))
    .filter { it.isNotEmpty() }
    .take(2)
    .map { it.first().uppercaseChar() }
    .joinToString("")
