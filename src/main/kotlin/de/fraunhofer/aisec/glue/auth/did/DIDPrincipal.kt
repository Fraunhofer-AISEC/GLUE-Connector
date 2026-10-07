package de.fraunhofer.aisec.glue.auth.did

data class DIDPrincipal(
    val did: String,
    val subject: String?,
    val claims: Map<String, Any>,
)
