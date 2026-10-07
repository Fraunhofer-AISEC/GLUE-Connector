package de.fraunhofer.aisec.glue.auth.dcql

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class CredentialSetQuery(
    val options: List<List<String>>,
    val required: Boolean = true,
)
