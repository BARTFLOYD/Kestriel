package com.kestriel.data.settings

data class AppSettings(
    val theme: String = "lambo",
    /** Custom theme role hex (#RRGGBB). Used when theme == "custom". */
    val color60: String = "",
    val color30: String = "",
    val color10: String = "",
    val destination: String = "library",
    val sortKey: String = "added",
    val sortDir: String = "desc",
    val filter: String = "all",
    val volume: Float = 1f,
    val muted: Boolean = false,
    val rate: Float = 1f,
    val repeat: String = "off",
    val shuffle: Boolean = false,
    /** Newest-first page URLs, capped. */
    val browserHistory: List<String> = emptyList(),
    val browserBookmarks: List<String> = emptyList(),
)
