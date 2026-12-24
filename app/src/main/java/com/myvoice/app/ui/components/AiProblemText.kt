package com.myvoice.app.ui.components

import com.myvoice.app.R
import com.myvoice.app.ai.AiProblem

val AiProblem.message: Int
    get() = when (this) {
        AiProblem.NO_KEY -> R.string.ai_no_key
        AiProblem.KEY_REJECTED -> R.string.ai_key_rejected
        AiProblem.LIMIT_REACHED -> R.string.ai_limit_reached
        AiProblem.OFFLINE -> R.string.ai_offline
        AiProblem.BLOCKED -> R.string.ai_blocked
        AiProblem.UNAVAILABLE -> R.string.ai_unavailable
        AiProblem.BAD_ANSWER -> R.string.ai_bad_answer
    }
