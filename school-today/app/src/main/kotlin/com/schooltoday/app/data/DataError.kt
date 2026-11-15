package com.schooltoday.app.data

/**
 * Причина невдалого завантаження. UI сам перекладає її у текст,
 * тому шар даних не залежить від ресурсів Android.
 */
sealed interface DataError {
    /** Немає мережі, таймаут, сервер недоступний. */
    data object Network : DataError

    /** Сесія прострочена або користувач не має прав. */
    data object Unauthorized : DataError

    /** Усе інше: несподівана відповідь, помилка розбору. */
    data class Unknown(val detail: String? = null) : DataError
}

/** Помилка шару даних, яку репозиторії кидають назовні. */
class DataException(
    val error: DataError,
    cause: Throwable? = null,
) : Exception(cause)

/** Перетворює будь-який виняток у зрозумілу причину для UI. */
fun Throwable.toDataError(): DataError = when (this) {
    is DataException -> error
    else -> DataError.Unknown(message)
}
