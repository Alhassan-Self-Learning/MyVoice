package com.myvoice.app.ai

import com.myvoice.app.domain.organize.OrganizeRequest
import com.myvoice.app.domain.organize.OrganizedDump
import com.myvoice.app.domain.organize.Organizer

/** Sorts with [ai] when the owner has turned it on, and with [onDevice] when that is off or fails. */
class AiFirstOrganizer(
    private val settings: AiSettings,
    private val ai: Organizer,
    private val onDevice: Organizer,
) : Organizer {
    override val id = "ai-first"

    override suspend fun organize(request: OrganizeRequest): OrganizedDump {
        if (settings.state.value.active) {
            try {
                return organizeWithAi(request)
            } catch (_: AiException) {
                // The settings now hold the reason, for the screens to show.
            }
        }
        return onDevice.organize(request).copy(organizedBy = onDevice.id)
    }

    /** Like [organize], but throws an [AiException] instead of falling back. */
    suspend fun organizeWithAi(request: OrganizeRequest): OrganizedDump =
        try {
            ai.organize(request).copy(organizedBy = ai.id).also { settings.reportResult(null) }
        } catch (e: AiException) {
            settings.reportResult(e.problem)
            throw e
        }
}
