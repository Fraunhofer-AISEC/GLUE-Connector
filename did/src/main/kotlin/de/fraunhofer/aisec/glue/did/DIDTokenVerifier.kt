/*
 * Copyright 2026 Fraunhofer AISEC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.fraunhofer.aisec.glue.did

import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.crypto.ECDSAVerifier
import com.nimbusds.jose.crypto.Ed25519Verifier
import com.nimbusds.jose.jwk.ECKey
import com.nimbusds.jose.jwk.OctetKeyPair
import com.nimbusds.jwt.SignedJWT
import io.ktor.client.HttpClient
import java.time.Instant

/**
 * Verifies self-signed DID bearer tokens. Tokens must name [audience] in `aud`; it is mandatory,
 * so a token meant for another service is never accepted by accident.
 */
data class DIDTokenVerifier(
    private val resolver: DIDResolver = DIDResolver,
    private val audience: String,
    private val config: JWTConfig,
) {
    init {
        require(audience.isNotBlank()) { "An audience is required to verify DID tokens" }
    }

    suspend fun verify(
        token: String,
        httpClient: HttpClient,
    ): DIDPrincipal {
        val jwt = SignedJWT.parse(token)
        val claims = jwt.jwtClaimsSet

        require(jwt.header.type == JOSEObjectType.JWT) { "JWT header `typ` must be ${JOSEObjectType.JWT}" }

        val did = claims.issuer ?: throw IllegalArgumentException("JWT missing `iss` claim")
        require(did.startsWith("did:")) { "Issuer is not a DID: $did" }

        val document = resolver.resolve(did, httpClient, config.didWebHosts)
        val kid = requireNotNull(jwt.header.keyID) { "JWT missing `kid` header" }
        val methodId = if (kid.startsWith("#")) did + kid else kid
        require(methodId.substringBefore('#') == did) { "Key $kid does not belong to $did" }
        require(methodId in document.authentication) { "Key $kid is not authorized for authentication by $did" }
        val jwk =
            document.verificationMethods.firstOrNull { it.id == methodId }?.publicKeyJwk
                ?: throw IllegalStateException("No JWK found for verification method $methodId")

        val verified =
            when (jwk) {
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
        require(duration in 0..config.maxTokenDurationSeconds) {
            // prevent underflow
            "JWT duration ($duration seconds) is outside the allowed 0 to ${config.maxTokenDurationSeconds} seconds"
        }

        require(claims.audience.contains(audience)) {
            "JWT audience mismatch: expected $audience"
        }

        return DIDPrincipal(
            did = did,
            subject = claims.subject,
            claims = claims.claims.mapValues { it.value ?: "" },
        )
    }
}
