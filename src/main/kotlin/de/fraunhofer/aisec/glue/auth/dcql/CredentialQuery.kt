package de.fraunhofer.aisec.glue.auth.dcql

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.JsonNode

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class CredentialQuery(
    val id: String,
    val format: CredentialFormat,
    val meta: JsonNode?,
    val multiple: Boolean = false,
    @param:JsonProperty("trusted_authorities")
    val trustedAuthorities: List<TrustedAuthoritiesQuery>? = null,
    @param:JsonProperty("require_cryptographic_holder_binding")
    val requireCryptographicHolderBinding: Boolean = true,
    @param:JsonProperty("claims")
    val claims: List<ClaimsQuery>? = null,
    @param:JsonProperty("claim_sets")
    val sets: List<List<String>>? = null,
)
