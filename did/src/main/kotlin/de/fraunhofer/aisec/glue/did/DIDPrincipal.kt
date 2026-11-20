package de.fraunhofer.aisec.glue.did

data class DIDPrincipal(
    val did: String,
    val subject: String?,
    val claims: Map<String, Any>,
)
