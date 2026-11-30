package com.personal.nightwhitelist.model

import java.util.UUID

/**
 * Represents a whitelisted caller allowed to ring loudly during the configured window.
 */
data class WhitelistedContact(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phoneNumber: String
)
