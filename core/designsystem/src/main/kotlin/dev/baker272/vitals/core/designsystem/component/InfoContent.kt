package dev.baker272.vitals.core.designsystem.component

import androidx.compose.runtime.Immutable

/** Text behind a number's "?" bubble: what it is, where it came from and how it was calculated. */
@Immutable
data class InfoContent(val title: String, val what: String, val source: String, val how: String)
