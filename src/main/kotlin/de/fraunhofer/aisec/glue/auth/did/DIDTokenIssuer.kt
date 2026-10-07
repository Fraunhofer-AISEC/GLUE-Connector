package de.fraunhofer.aisec.glue.auth.did

import com.nimbusds.jose.*
import com.nimbusds.jose.crypto.Ed25519Signer
import com.nimbusds.jose.jwk.JWK
import com.nimbusds.jwt.*
import java.time.Instant
import java.util.Date
import java.util.UUID
import kotlin.collections.component1
import kotlin.collections.component2

data class DIDTokenIssuer(private val id: String, private val key: JWK) {

    private val signer = Ed25519Signer(key.toOctetKeyPair())
    private val header = JWSHeader.Builder(JWSAlgorithm.EdDSA)
        .type(JOSEObjectType.JWT).keyID(key.keyID).build()

    fun issue(
        issuer: String,
        subject: String,
        audience: List<String> = emptyList(),
        ttl: Long = 3600L,
        claims: Map<String, Any> = emptyMap(),
    ): SignedJWT {
        val now = Instant.now()

        val builder = JWTClaimsSet.Builder()
            .issuer(issuer)
            .subject(subject)
            .jwtID(UUID.randomUUID().toString())
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plusSeconds(ttl)))

        if (audience.isNotEmpty()) {
            builder.audience(audience)
        }

        claims.forEach { (k, v) ->
            builder.claim(k, v)
        }

        return SignedJWT(header, builder.build()).also {
            it.sign(signer)
        }
    }

}
