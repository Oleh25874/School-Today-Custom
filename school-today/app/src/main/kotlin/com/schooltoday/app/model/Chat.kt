package com.schooltoday.app.model

import androidx.compose.runtime.Immutable
import java.time.LocalDateTime

/** Діалог у чаті: з учителем або з групою. */
@Immutable
data class ChatSummary(
    val id: Int,
    val name: String,
    /** Останнє повідомлення — короткий підпис у списку. */
    val lastMessage: String = "",
    val created: LocalDateTime? = null,
    val unreadCount: Int = 0,
    val isGroup: Boolean = false,
    val participants: Int = 1,
)

/** Школа для вибору перед вхідом. */
@Immutable
data class School(
    val id: Int,
    val name: String,
    val region: String,
)

/** Повідомлення в чаті. */
@Immutable
data class ChatMessage(
    val id: Int,
    val author: String = "",
    val text: String = "",
    val created: LocalDateTime? = null,
    /** Повідомлення доставлено (прочитано) співрозмовнику. */
    val isReceived: Boolean = true,
    val isRemoved: Boolean = false,
    val isPinned: Boolean = false,
    /** Кількість вкладених файлів. */
    val attachments: Int = 0,
    val isVoice: Boolean = false,
    /** Текст повідомлення, на яке відповіли. */
    val replyText: String? = null,
    val replyAuthor: String? = null,
)
