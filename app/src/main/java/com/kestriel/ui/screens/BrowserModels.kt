package com.kestriel.ui.screens

data class BrowserTab(
    val id: Int,
    val title: String = "New tab",
    val url: String = "about:blank",
    val progress: Int = 0,
)

