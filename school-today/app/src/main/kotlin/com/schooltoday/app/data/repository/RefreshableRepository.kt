package com.schooltoday.app.data.repository

/**
 * Репозиторій, який тримає додатковий in-memory кеш і вміє його скинути.
 *
 * Потрібно для `RemoteSchoolRepository`: при старті застосунку ми хочемо
 * гарантовано отримати свіжі дані, а не 10-хвилинну копію з пам'яті.
 */
interface RefreshableRepository {
    fun clearMemoryCache()
}
