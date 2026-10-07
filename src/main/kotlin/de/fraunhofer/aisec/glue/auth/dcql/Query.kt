package de.fraunhofer.aisec.glue.auth.dcql

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class Query(
    @param:JsonProperty("credentials")
    val credentials: List<CredentialQuery>,
    @param:JsonProperty("credential_sets")
    val sets: List<CredentialSetQuery>? = null,
)