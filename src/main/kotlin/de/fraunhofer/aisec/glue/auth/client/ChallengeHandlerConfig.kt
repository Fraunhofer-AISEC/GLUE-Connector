package de.fraunhofer.aisec.glue.auth.client

import de.fraunhofer.aisec.glue.auth.config.WaltConfig
import io.ktor.client.HttpClient

data class ChallengeHandlerConfig(
    var client: HttpClient? = null,
    var walt: WaltConfig? = null,
    var maxAttempts: UInt = 1U,
)