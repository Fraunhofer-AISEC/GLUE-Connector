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

import com.nimbusds.jose.*
import com.nimbusds.jose.crypto.Ed25519Signer
import com.nimbusds.jose.jwk.JWK
import com.nimbusds.jwt.*
import java.time.Instant
import java.util.Date
import java.util.UUID
import kotlin.collections.component1
import kotlin.collections.component2

data class DIDTokenIssuer(
    private val id: String,
    private val key: JWK,
) {
    private val signer = Ed25519Signer(key.toOctetKeyPair())
    private val header =
        JWSHeader
            .Builder(JWSAlgorithm.EdDSA)
            .type(JOSEObjectType.JWT)
            .keyID("$id#${requireNotNull(key.keyID) { "JWK needs a key ID naming its verification method" }}")
            .build()

    fun issue(
        issuer: String,
        subject: String,
        audience: List<String> = emptyList(),
        ttl: Long = 3600L,
        claims: Map<String, Any> = emptyMap(),
    ): SignedJWT {
        val now = Instant.now()

        val builder =
            JWTClaimsSet
                .Builder()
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

    // Leaves out the private key.
    override fun toString() = "DIDTokenIssuer(id=$id)"
}
