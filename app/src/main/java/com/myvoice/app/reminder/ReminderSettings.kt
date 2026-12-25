package com.myvoice.app.reminder

import android.content.SharedPreferences
import androidx.core.content.edit
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** @property time when the daily review comes, also while it is off. */
data class ReviewChoice(val enabled: Boolean, val time: LocalTime)

class ReminderSettings(private val preferences: SharedPreferences) {
    private val _review = MutableStateFlow(
        ReviewChoice(
            enabled = preferences.getBoolean(REVIEW_ON, false),
            time = LocalTime.ofSecondOfDay(preferences.getInt(REVIEW_TIME, DEFAULT_TIME.toSecondOfDay()).toLong()),
        ),
    )
    val review = _review.asStateFlow()

    fun setReview(choice: ReviewChoice) {
        preferences.edit {
            putBoolean(REVIEW_ON, choice.enabled)
            putInt(REVIEW_TIME, choice.time.toSecondOfDay())
        }
        _review.value = choice
    }

    /** Everything due up to this moment has been shown. Null before the first check. */
    var checkedUntil: Long?
        get() = preferences.getLong(CHECKED_UNTIL, 0).takeIf { it > 0 }
        set(value) = preferences.edit { putLong(CHECKED_UNTIL, value ?: 0) }

    private companion object {
        val DEFAULT_TIME: LocalTime = LocalTime.of(21, 0)
        const val REVIEW_ON = "review_on"
        const val REVIEW_TIME = "review_time"
        const val CHECKED_UNTIL = "checked_until"
    }
}
