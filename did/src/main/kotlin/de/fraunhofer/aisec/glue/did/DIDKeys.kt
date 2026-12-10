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
import com.nimbusds.jose.jwk.ECKey
import com.nimbusds.jose.jwk.JWK
import com.nimbusds.jose.jwk.OctetKeyPair
import com.nimbusds.jose.util.Base64URL
import io.github.novacrypto.base58.Base58
import java.math.BigInteger
import java.security.spec.ECFieldFp

/**
 * Public keys that DID tokens can be verified with: Ed25519 and P-256. P-384 and P-521 are
 * deliberately left out: nothing here needs them, and every extra curve widens what a remote
 * DID document can make the verifier accept.
 */
internal object DIDKeys {
    private const val ED25519_LENGTH = 32
    private const val P256_COMPRESSED_LENGTH = 33
    private val p256 = Curve.P_256.toECParameterSpec().curve
    private val p = (p256.field as ECFieldFp).p

    /** Decodes a base58btc multibase string (`z...`) holding a multicodec-prefixed public key. */
    fun fromMultibase(multibase: String): JWK {
        require(multibase.startsWith("z")) { "Only base58btc (z prefix) supported" }
        val bytes = Base58.base58Decode(multibase.drop(1))
        require(bytes.size > 2) { "Key is too short" }
        val key = bytes.copyOfRange(2, bytes.size)
        return when ((bytes[0].toInt() and 0xff shl 8) or (bytes[1].toInt() and 0xff)) {
            0xed01 -> {
                require(key.size == ED25519_LENGTH) { "Ed25519 key must be $ED25519_LENGTH bytes" }
                OctetKeyPair.Builder(Curve.Ed25519, Base64URL.encode(key)).build()
            }

            0x8024 -> {
                p256Jwk(key)
            }

            else -> {
                throw IllegalArgumentException("Unsupported key type in multicodec key")
            }
        }
    }

    /** Verification method type for [jwk] in documents built from a bare key. */
    fun methodType(jwk: JWK) = if (jwk is OctetKeyPair) "Ed25519VerificationKey2020" else "JsonWebKey2020"

    /** Rejects private keys and key types the verifier cannot check. */
    fun requireVerifiable(jwk: JWK): JWK {
        require(!jwk.isPrivate) { "JWK must not contain private key material" }
        require(
            (jwk is OctetKeyPair && jwk.curve == Curve.Ed25519) || (jwk is ECKey && jwk.curve == Curve.P_256),
        ) { "Unsupported JWK: only Ed25519 and P-256 are allowed" }
        return jwk
    }

    private fun p256Jwk(compressed: ByteArray): JWK {
        require(compressed.size == P256_COMPRESSED_LENGTH) { "P-256 key must be a $P256_COMPRESSED_LENGTH byte compressed point" }
        val prefix = compressed[0].toInt()
        require(prefix == 2 || prefix == 3) { "Invalid compressed P-256 point prefix" }
        val x = BigInteger(1, compressed.copyOfRange(1, compressed.size))
        require(x < p) { "P-256 x coordinate out of range" }

        val rhs = (x.pow(3) + p256.a * x + p256.b).mod(p)
        var y = rhs.modPow((p + BigInteger.ONE).shiftRight(2), p)
        require(y.modPow(BigInteger.TWO, p) == rhs) { "Point is not on the P-256 curve" }
        if (y.testBit(0) != (prefix == 3)) y = p - y

        val size = p256.field.fieldSize
        return ECKey.Builder(Curve.P_256, ECKey.encodeCoordinate(size, x), ECKey.encodeCoordinate(size, y)).build()
    }
}
