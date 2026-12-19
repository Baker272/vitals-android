package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.data.repository.sync.SyncRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [DataEraser] that empties every Room table and the settings store. Queued sync work is cancelled and a running sync is
 * waited for first, so nothing writes the cache again while it is being cleared.
 */
class RoomDataEraser(
    private val database: VitalsDatabase,
    private val settings: SettingsStore,
    private val scheduler: SyncScheduler,
    private val runner: SyncRunner
) : DataEraser {
    override suspend fun eraseAll() {
        scheduler.cancelAndAwait()
        runner.exclusive {
            // Room refuses to clear tables on the main thread.
            withContext(Dispatchers.IO) { database.clearAllTables() }
            settings.clear()
        }
    }
}
