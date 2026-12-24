package com.myvoice.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import com.myvoice.app.R
import kotlinx.serialization.Serializable

@Serializable
data object Today : NavKey

@Serializable
data object Library : NavKey

@Serializable
data object Settings : NavKey

@Serializable
data object Capture : NavKey

@Serializable
data class DumpDetail(val dumpId: Long) : NavKey

/** The tabs in the bottom bar, in order. [TODAY] is always the bottom of the back stack. */
enum class TopLevel(val key: NavKey, @StringRes val label: Int, @DrawableRes val icon: Int) {
    TODAY(Today, R.string.nav_today, R.drawable.ic_today),
    LIBRARY(Library, R.string.nav_library, R.drawable.ic_library),
    SETTINGS(Settings, R.string.nav_settings, R.drawable.ic_settings),
}

/** Shows a tab, so that Back from any other tab returns to Today. */
fun MutableList<NavKey>.switchTo(tab: TopLevel) {
    while (size > 1) removeAt(lastIndex)
    if (tab != TopLevel.TODAY) add(tab.key)
}

fun MutableList<NavKey>.goBack() {
    if (size > 1) removeAt(lastIndex)
}
