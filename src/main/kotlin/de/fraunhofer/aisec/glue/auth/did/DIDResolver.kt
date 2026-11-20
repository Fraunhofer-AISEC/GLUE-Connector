package de.fraunhofer.aisec.glue.auth.did

import com.nimbusds.jose.jwk.OctetKeyPair
import com.nimbusds.jose.jwk.JWK
import io.ktor.client.*
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.serialization.json.*
import io.github.novacrypto.base58.Base58

object DIDResolver {

    // TODO: caching, static overwrites, request authentication

    suspend fun resolve(did: String, httpClient: HttpClient): DIDDocument {
        return when {
            did.startsWith("did:key:") -> resolveDidKey(did)
            did.startsWith("did:web:") -> resolveDidWeb(did, httpClient)
            else -> throw UnsupportedOperationException("Unsupported DID method: $did")
        }
    }

    private fun resolveDidKey(did: String): DIDDocument {
        val multibaseKey = did.removePrefix("did:key:")
        require(multibaseKey.startsWith("z")) { "Only base58btc (z prefix) supported" }

        val decoded = Base58.base58Decode(multibaseKey.drop(1)) // drop 'z'

        // Multicodec prefixes
        val (alg, keyBytes) = when {
            decoded[0] == 0xed.toByte() && decoded[1] == 0x01.toByte() ->
                "Ed25519" to decoded.drop(2).toByteArray()

            decoded[0] == 0x80.toByte() && decoded[1] == 0x24.toByte() ->
                "P-256" to decoded.drop(2).toByteArray()

            else -> throw IllegalArgumentException("Unsupported key type in did:key")
        }

        val jwk = when (alg) {
            "Ed25519" -> buildEd25519Jwk(keyBytes, did)
            else -> throw UnsupportedOperationException("Key type $alg not yet handled")
        }

        return DIDDocument(
            id = did,
            verificationMethods = listOf(
                VerificationMethod(
                    id = "$did#${multibaseKey}",
                    type = "Ed25519VerificationKey2020",
                    publicKeyJwk = jwk
                )
            )
        )
    }

    private fun buildEd25519Jwk(rawBytes: ByteArray, did: String): JWK {
        // Nimbus OctetKeyPair for Ed25519
        val x = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(rawBytes)
        return OctetKeyPair.Builder(com.nimbusds.jose.jwk.Curve.Ed25519,
            com.nimbusds.jose.util.Base64URL(x))
            .keyID(did)
            .build()
    }

    private suspend fun resolveDidWeb(did: String, httpClient: HttpClient): DIDDocument {
        val path = did.removePrefix("did:web:").replace(":", "/")
        val url = if (path.contains("/")) {
            "https://$path/did.json"
        } else {
            "https://$path/.well-known/did.json"
        }

        val json = Json.parseToJsonElement(httpClient.get(url) { expectSuccess = true }.bodyAsText())
        val document = parseDidDocument(json.jsonObject)
        require(document.id == did) { "DID document at $url belongs to ${document.id}, not $did" }
        return document
    }

    private fun parseDidDocument(json: JsonObject): DIDDocument {
        val id = json["id"]!!.jsonPrimitive.content
        val vms = json["verificationMethod"]?.jsonArray?.map { vmJson ->
            val vm = vmJson.jsonObject
            val jwkJson = vm["publicKeyJwk"]?.jsonObject
            VerificationMethod(
                id = vm["id"]!!.jsonPrimitive.content,
                type = vm["type"]!!.jsonPrimitive.content,
                publicKeyJwk = jwkJson?.let { JWK.parse(it.toString()) }
            )
        } ?: emptyList()

        return DIDDocument(id, vms)
    }

}