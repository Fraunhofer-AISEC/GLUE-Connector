package de.fraunhofer.aisec.glue.auth.did

import com.nimbusds.jose.jwk.JWK

data class DIDEntity(val did: String, val jwk: JWK)
