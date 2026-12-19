package dev.baker272.vitals.data.repository

/** Deletes everything Vitals has stored on the phone. Never touches Health Connect. */
interface DataEraser {
    /**
     * Clears the cached health data, the sync state, every setting and the welcome flag. Health Connect data is untouched, so
     * the next sync reads the last 30 days again.
     */
    suspend fun eraseAll()
}
