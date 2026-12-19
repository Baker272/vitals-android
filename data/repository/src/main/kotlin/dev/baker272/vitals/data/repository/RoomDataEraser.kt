package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.datastore.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** [DataEraser] that empties every Room table and the settings store. */
class RoomDataEraser(private val database: VitalsDatabase, private val settings: SettingsStore) : DataEraser {
    override suspend fun eraseAll() {
        // Room refuses to clear tables on the main thread.
        withContext(Dispatchers.IO) { database.clearAllTables() }
        settings.clear()
    }
}
