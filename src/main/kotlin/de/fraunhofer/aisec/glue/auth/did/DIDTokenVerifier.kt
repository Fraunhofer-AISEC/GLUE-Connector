package de.fraunhofer.aisec.glue.auth.did

import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.crypto.Ed25519Verifier
import com.nimbusds.jose.jwk.ECKey
import com.nimbusds.jose.jwk.OctetKeyPair
import com.nimbusds.jwt.SignedJWT
import de.fraunhofer.aisec.glue.auth.config.JWTConfig
import io.ktor.client.HttpClient
import java.time.Instant

data class DIDTokenVerifier(
    private val resolver: DIDResolver = DIDResolver,
    private val audience: String? = null,
    private val config: JWTConfig,
) {

    suspend fun verify(token: String, httpClient: HttpClient): DIDPrincipal {
        val jwt = SignedJWT.parse(token)
        val claims = jwt.jwtClaimsSet

        val did = claims.issuer ?: throw IllegalArgumentException("JWT missing `iss` claim")
        require(did.startsWith("did:")) { "Issuer is not a DID: $did" }

        val document = resolver.resolve(did, httpClient)
        val vm = document.verificationMethods.firstOrNull { it.publicKeyJwk != null }
            ?: throw IllegalStateException("No verification method with JWK found in DID document")

        val verified = when (val jwk = vm.publicKeyJwk!!) {
            is OctetKeyPair -> jwt.verify(Ed25519Verifier(jwk))
            is ECKey -> jwt.verify(ECDSAVerifier(jwk))
            else -> throw UnsupportedOperationException("Unsupported JWK type: ${jwk.keyType}")
        }
        require(verified) { "JWT signature verification failed" }

        val now = Instant.now().epochSecond
        val exp = requireNotNull(claims.expirationTime) { "JWT missing `exp` claim" }
        val iat = requireNotNull(claims.issueTime) { "JWT missing `iat` claim" }
        val nbf = claims.notBeforeTime ?: iat

        require(exp.time / 1000 + config.clockSkewSeconds >= now) { "JWT has expired" }
        require(nbf.time / 1000 - config.clockSkewSeconds <= now) { "JWT not yet valid" }

        val duration = (exp.time - nbf.time) / 1000
        require(duration <= config.maxTokenDurationSeconds) {
            "JWT duration ($duration seconds) exceeds maximum allowed (${config.maxTokenDurationSeconds} seconds)"
        }

        require(audience == null || claims.audience.contains(audience)) {
            "JWT audience mismatch: expected $audience"
        }

        return DIDPrincipal(
            did = did,
            subject = claims.subject,
            claims = claims.claims.mapValues { it.value ?: "" }
        )
    }

}