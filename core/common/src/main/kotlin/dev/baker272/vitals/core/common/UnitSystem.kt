package dev.baker272.vitals.core.common

/** Which units the UI shows. Stored values are always metric; conversion happens only at the UI edge. */
enum class UnitSystem {
    /** Miles, pounds. The default (decision D3). */
    US,

    /** Kilometers, kilograms. */
    METRIC
}
