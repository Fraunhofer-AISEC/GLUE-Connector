package de.fraunhofer.aisec.glue.auth.waltid

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class PresentCredentialRequest(
    val requestUrl: String,
    val keyId: String,
    val did: String,
    val runPolicies: Boolean = true,
)
