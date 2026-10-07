package de.fraunhofer.aisec.glue.auth.dcql

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.JsonNode

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class ClaimsQuery(
    val id: String? = null,
    val path: List<JsonNode>,
    val values: List<JsonNode>? = null,
    @param:JsonProperty("intent_to_retain") val intentToRetain: Boolean? = null,
)