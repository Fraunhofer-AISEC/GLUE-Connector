package de.fraunhofer.aisec.glue.auth.waltid

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
internal data class WaltSessionCreation(
    val sessionId: String,
    val bootstrapAuthorizationRequestUrl: String? = null,
    val fullAuthorizationRequestUrl: String? = null,
)
