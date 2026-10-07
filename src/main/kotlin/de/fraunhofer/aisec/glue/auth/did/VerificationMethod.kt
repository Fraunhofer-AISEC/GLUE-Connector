package de.fraunhofer.aisec.glue.auth.did

import com.nimbusds.jose.jwk.JWK

data class VerificationMethod(
    val id: String,
    val type: String,
    val publicKeyJwk: JWK? = null,
    val publicKeyMultibase: String? = null
)
