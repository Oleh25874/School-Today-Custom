package com.schooltoday.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltoday.app.R
import com.schooltoday.app.data.DataError
import com.schooltoday.app.model.ChatMessage
import com.schooltoday.app.ui.AppViewModelProvider
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadErrorCard
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.theme.Spacing
import com.schooltoday.app.ui.viewmodel.ChatThreadViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MessageTimeFormat = DateTimeFormatter.ofPattern("d MMMM, HH:mm", Locale.forLanguageTag("uk"))

/**
 * Стрічка чату з учителем або класом. Повідомлення надсилаються на сервер,
 * відповідь показується одразу після підтвердження.
 */
@Composable
fun ChatThreadScreen(
    chatId: Int,
    chatName: String,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val factory = remember(chatId) { AppViewModelProvider.chatThread(chatId) }
    val viewModel: ChatThreadViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = state.error

    var draft by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        DetailTopBar(
            title = chatName,
            onBack = onBack,
        )

        when {
            state.isInitialLoading -> LoadingState()

            error == DataError.Unauthorized -> LoadErrorCard(
                error = error,
                onRetry = onSignIn,
                actionLabel = stringResource(R.string.action_sign_in),
                modifier = Modifier
                    .padding(horizontal = Spacing.screenHorizontal)
                    .padding(top = Spacing.md),
            )

            error != null && state.messages.isEmpty() -> LoadErrorCard(
                error = error,
                onRetry = viewModel::load,
                modifier = Modifier
                    .padding(horizontal = Spacing.screenHorizontal)
                    .padding(top = Spacing.md),
            )

            else -> {
                val listState = rememberLazyListState()
                LaunchedEffect(state.messages) {
                    // Після перезавантаження стрічки (в тому числі після надсилання)
                    // прокручую список до останнього повідомлення.
                    if (state.messages.isNotEmpty()) {
                        listState.scrollToItem(0)
                    }
                }
                // Найновіше — внизу: список реверсний, тому перший елемент у кінці.
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = Spacing.screenHorizontal,
                        end = Spacing.screenHorizontal,
                        top = Spacing.sm,
                        bottom = Spacing.sm,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    reverseLayout = true,
                ) {
                    items(
                        state.messages.sortedByDescending { it.created },
                        key = { it.id },
                        contentType = { "message" },
                    ) { message ->
                        MessageBubble(message)
                    }
                }

                MessageInput(
                    value = draft,
                    onValueChange = { draft = it },
                    isSending = state.isSending,
                    onSend = {
                        viewModel.send(draft)
                        draft = ""
                    },
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val own = !message.isReceived
    val container = if (own) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = if (own) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = container,
            contentColor = content,
            modifier = Modifier.fillMaxWidth(0.88f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (!own && message.author.isNotBlank()) {
                    Text(
                        text = message.author,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!message.replyText.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = listOfNotNull(
                                message.replyAuthor?.takeIf { it.isNotBlank() },
                                message.replyText,
                            ).joinToString(": "),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(Spacing.sm),
                        )
                    }
                }

                if (message.isRemoved) {
                    Text(
                        text = stringResource(R.string.chat_message_removed),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = Spacing.xs),
                    )
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                if (message.attachments > 0) {
                    Text(
                        text = LocalContext.current.resources.getQuantityString(
                            R.plurals.chat_file_count,
                            message.attachments,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                message.created?.let {
                    Text(
                        text = it.format(MessageTimeFormat),
                        style = MaterialTheme.typography.labelSmall,
                        color = content.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageInput(
    value: String,
    onValueChange: (String) -> Unit,
    isSending: Boolean,
    onSend: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                maxLines = 4,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onSend,
                enabled = value.isNotBlank() && !isSending,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.chat_send),
                    tint = if (value.isNotBlank()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}
