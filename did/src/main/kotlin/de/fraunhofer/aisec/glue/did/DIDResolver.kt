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

import com.nimbusds.jose.jwk.JWK
import com.nimbusds.jose.jwk.OctetKeyPair
import io.github.novacrypto.base58.Base58
import io.ktor.client.*
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import kotlinx.serialization.json.*

object DIDResolver {
    // TODO: caching, static overwrites, request authentication

    private const val MAX_DOCUMENT_SIZE = 64 * 1024L
    private val hostLabel = Regex("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?", RegexOption.IGNORE_CASE)
    private val pathSegment = Regex("[A-Za-z0-9._-]+")

    /**
     * Resolves [did]; did:web documents are only fetched from [webHosts], see [JWTConfig.didWebHosts].
     */
    suspend fun resolve(
        did: String,
        httpClient: HttpClient,
        webHosts: Set<String> = emptySet(),
    ): DIDDocument =
        when {
            did.startsWith("did:key:") -> resolveDidKey(did)
            did.startsWith("did:web:") -> resolveDidWeb(did, httpClient, webHosts)
            else -> throw UnsupportedOperationException("Unsupported DID method: $did")
        }

    private fun resolveDidKey(did: String): DIDDocument {
        val multibaseKey = did.removePrefix("did:key:")
        require(multibaseKey.startsWith("z")) { "Only base58btc (z prefix) supported" }

        val decoded = Base58.base58Decode(multibaseKey.drop(1)) // drop 'z'

        // Multicodec prefixes
        val (alg, keyBytes) =
            when {
                decoded[0] == 0xed.toByte() && decoded[1] == 0x01.toByte() -> {
                    "Ed25519" to decoded.drop(2).toByteArray()
                }

                decoded[0] == 0x80.toByte() && decoded[1] == 0x24.toByte() -> {
                    "P-256" to decoded.drop(2).toByteArray()
                }

                else -> {
                    throw IllegalArgumentException("Unsupported key type in did:key")
                }
            }

        val jwk =
            when (alg) {
                "Ed25519" -> buildEd25519Jwk(keyBytes, did)
                else -> throw UnsupportedOperationException("Key type $alg not yet handled")
            }

        val method =
            VerificationMethod(
                id = "$did#$multibaseKey",
                type = "Ed25519VerificationKey2020",
                publicKeyJwk = jwk,
            )
        return DIDDocument(id = did, verificationMethods = listOf(method), authentication = listOf(method.id))
    }

    private fun buildEd25519Jwk(
        rawBytes: ByteArray,
        did: String,
    ): JWK {
        // Nimbus OctetKeyPair for Ed25519
        val x =
            java.util.Base64
                .getUrlEncoder()
                .withoutPadding()
                .encodeToString(rawBytes)
        return OctetKeyPair
            .Builder(
                com.nimbusds.jose.jwk.Curve.Ed25519,
                com.nimbusds.jose.util
                    .Base64URL(x),
            ).keyID(did)
            .build()
    }

    private suspend fun resolveDidWeb(
        did: String,
        httpClient: HttpClient,
        webHosts: Set<String>,
    ): DIDDocument {
        val url = didWebUrl(did)
        require(webHosts.any { isAllowed(it, url) }) { "did:web host ${url.host}:${url.port} is not allowed" }

        val body =
            httpClient
                .prepareGet(url) { expectSuccess = true }
                .execute { it.bodyAsChannel().readBuffer(MAX_DOCUMENT_SIZE + 1).readByteArray() }
        require(body.size <= MAX_DOCUMENT_SIZE) { "DID document at $url exceeds $MAX_DOCUMENT_SIZE bytes" }

        val json = Json.parseToJsonElement(body.decodeToString())
        val document = parseDidDocument(json.jsonObject)
        require(document.id == did) { "DID document at $url belongs to ${document.id}, not $did" }
        return document
    }

    /**
     * An allow-list entry is `host` or `host:port`; without a port it only matches the default HTTPS port.
     */
    private fun isAllowed(
        entry: String,
        url: Url,
    ): Boolean {
        val port = if (':' in entry) entry.substringAfter(':').toIntOrNull() else URLProtocol.HTTPS.defaultPort
        return entry.substringBefore(':').equals(url.host, ignoreCase = true) && port == url.port
    }

    /**
     * Maps a did:web DID to its document URL as the did:web spec defines it. Rejects IP addresses
     * and anything that could change the URL beyond host, port and plain path segments.
     */
    private fun didWebUrl(did: String): Url {
        val parts = did.removePrefix("did:web:").split(":")
        val authority = parts.first().split("%3A", ignoreCase = true)
        val host = authority.first()
        val port = authority.getOrNull(1)?.let { it.toIntOrNull() ?: -1 }
        require(port == null || port in 1..65535) { "Invalid did:web port: ${authority[1]}" }
        val segments = parts.drop(1)

        val labels = host.split(".")
        require(
            authority.size <= 2 && labels.all(hostLabel::matches) && !labels.last().all(Char::isDigit),
        ) { "Invalid did:web domain: $host" }
        require(segments.all { pathSegment.matches(it) && it != "." && it != ".." }) { "Invalid did:web path: $did" }

        return URLBuilder()
            .apply {
                protocol = URLProtocol.HTTPS
                this.host = host
                port?.let { this.port = it }
                appendPathSegments(segments.ifEmpty { listOf(".well-known") } + "did.json")
            }.build()
    }

    private fun parseDidDocument(json: JsonObject): DIDDocument {
        val id = json["id"]!!.jsonPrimitive.content

        fun absolute(ref: String) = if (ref.startsWith("#")) id + ref else ref

        fun method(vm: JsonObject) =
            VerificationMethod(
                id = absolute(vm["id"]!!.jsonPrimitive.content),
                type = vm["type"]!!.jsonPrimitive.content,
                publicKeyJwk = vm["publicKeyJwk"]?.jsonObject?.let { JWK.parse(it.toString()) },
            )

        val embedded = mutableListOf<VerificationMethod>()
        val authentication =
            json["authentication"]?.jsonArray.orEmpty().map {
                if (it is JsonObject) method(it).also(embedded::add).id else absolute(it.jsonPrimitive.content)
            }
        val vms = json["verificationMethod"]?.jsonArray.orEmpty().map { method(it.jsonObject) } + embedded

        return DIDDocument(id, vms, authentication)
    }
}
