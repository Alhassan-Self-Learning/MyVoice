package com.myvoice.app.ai

/** Why an AI provider could not do its work, in terms the owner can act on. */
enum class AiProblem { NO_KEY, KEY_REJECTED, LIMIT_REACHED, OFFLINE, BLOCKED, UNAVAILABLE, BAD_ANSWER }

/** Carries no text from the provider, because its messages could repeat the owner's words. */
class AiException(val problem: AiProblem) : Exception(problem.name)
