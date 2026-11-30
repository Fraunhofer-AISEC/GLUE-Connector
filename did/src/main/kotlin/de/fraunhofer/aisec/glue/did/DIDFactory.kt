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

import com.nimbusds.jose.jwk.Curve
import com.nimbusds.jose.jwk.OctetKeyPair
import com.nimbusds.jose.jwk.gen.OctetKeyPairGenerator
import io.github.novacrypto.base58.Base58

object DIDFactory {
    fun generate(): DIDEntity = entity(OctetKeyPairGenerator(Curve.Ed25519).generate())

    /**
     * Restore a DidIdentity from a previously saved JWK JSON string.
     */
    fun fromJwk(jwkJson: String): DIDEntity {
        val jwk = OctetKeyPair.parse(jwkJson)
        require(jwk.isPrivate) { "JWK must contain the private key (d parameter)" }
        return entity(jwk)
    }

    /**
     * Names the key after its did:key verification method, so tokens carry a resolvable `kid`.
     */
    private fun entity(jwk: OctetKeyPair): DIDEntity {
        val did = publicKeyToDid(jwk)
        return DIDEntity(did = did, jwk = OctetKeyPair.Builder(jwk).keyID(did.removePrefix("did:key:")).build())
    }

    private fun publicKeyToDid(jwk: OctetKeyPair): String {
        val rawPublicKey = jwk.decodedX // 32 bytes for Ed25519

        // Multicodec prefix for Ed25519 public key = 0xed 0x01
        val multicodec = byteArrayOf(0xed.toByte(), 0x01.toByte()) + rawPublicKey

        // Multibase: 'z' prefix = base58btc
        val encoded = "z" + Base58.base58Encode(multicodec)

        return "did:key:$encoded"
    }
}
