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
package de.fraunhofer.aisec.glue.auth

import com.fasterxml.jackson.databind.JsonNode
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jose.jwk.Curve
import com.nimbusds.jose.jwk.gen.ECKeyGenerator
import com.nimbusds.jose.util.Base64URL
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import de.fraunhofer.aisec.glue.auth.dcql.Query
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.jackson.jackson
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.auth.authenticate
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.util.Date
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.DeflaterOutputStream
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation as ClientContentNegotiation

internal const val VCT = "http://issuer2:7005/credentials/security_certification_credential"
internal const val CONNECTOR_HOST = "host.docker.internal"

internal data class Wallet(
    val id: String,
    val keyId: String,
    val did: String,
)

internal class WaltStack : AutoCloseable {
    private val http =
        HttpClient(CIO) {
            expectSuccess = true
            install(ClientContentNegotiation) { jackson() }
        }

    suspend fun wallet(vararg issuerOverrides: Pair<String, Any>): Wallet {
        val id = post("$WALLET/wallet", emptyMap<String, Any>())["walletId"].asText()
        val keyId = post("$WALLET/wallet/$id/keys/generate", mapOf("backend" to "jwk", "keyType" to "secp256r1"))["keyId"].asText()
        val did = post("$WALLET/wallet/$id/dids/create", mapOf("method" to "jwk", "keyId" to keyId))["did"].asText()
        val offer =
            post(
                "$ISSUER/issuer2/credential-offers",
                mapOf("profileId" to PROFILE, "authMethod" to "PRE_AUTHORIZED", "runtimeOverrides" to issuerOverrides.toMap()),
            )
        post("$WALLET/wallet/$id/credentials/receive", mapOf("offerUrl" to offer["credentialOffer"].asText()))
        return Wallet(id, keyId, did)
    }

    suspend fun present(
        wallet: Wallet,
        requestUrl: String,
    ) = post("$WALLET/wallet/${wallet.id}/credentials/present", mapOf("requestUrl" to requestUrl, "keyId" to wallet.keyId))

    suspend fun session(id: String): JsonNode = http.get("$VERIFIER/verification-session/$id/info").body()

    private suspend fun post(
        url: String,
        body: Any,
    ): JsonNode =
        http
            .post(url) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }.body()

    override fun close() = http.close()

    private companion object {
        const val VERIFIER = "http://localhost:7004"
        const val ISSUER = "http://localhost:7005"
        const val WALLET = "http://localhost:7006"
        const val PROFILE = "securityCertificationSdJwt"
    }
}

internal class Connector(
    proxy: Boolean = true,
) : AutoCloseable {
    private val port = ServerSocket(0).use { it.localPort }
    private val protections = CopyOnWriteArrayList<Protection>()

    val statusIssuer = StatusIssuer("http://$CONNECTOR_HOST:$port/statuslist")
    val proxied = CopyOnWriteArrayList<String>()
    val config =
        TestConfig.createConfig(
            audience = "http://localhost:$port",
            walt =
                if (proxy) {
                    TestConfig.createWaltConfig(verifierUrlPrefix = "http://$CONNECTOR_HOST:$port/auth/oid4vp/session")
                } else {
                    TestConfig.createWaltConfig()
                },
        )

    // Listens on all interfaces: on Linux the containers reach the host over the Docker bridge, not over loopback.
    private val server =
        embeddedServer(Netty, port = port, host = "0.0.0.0") {
            install(ContentNegotiation) { jackson() }
            installAuthentication(config)
            intercept(ApplicationCallPipeline.Monitoring) {
                if (call.request.path().startsWith("/auth/")) proxied += "${call.request.httpMethod.value} ${call.request.path()}"
            }
            routing {
                authenticate(DID_AUTH) {
                    get("/protected/{id}") {
                        val id = call.parameters["id"]!!.toInt()
                        val (queries, issuers, holder) = protections[id]
                        call.respond(
                            queries
                                .flatMap { call.challenge(TestRay(id), it, issuers, holder).byQueryId.entries }
                                .associate { it.toPair() },
                        )
                    }
                }
                get("/statuslist") { call.respondText(statusIssuer.statusList(), ContentType("application", "statuslist+jwt")) }
            }
        }.start()

    fun protect(
        vararg queries: Query,
        issuers: IssuerTrust = TestConfig.issuers,
        holder: String? = null,
    ): String {
        protections += Protection(queries.toList(), issuers, holder)
        return "${config.identity.audience}/protected/${protections.lastIndex}"
    }

    override fun close() {
        server.stop()
    }

    private data class Protection(
        val queries: List<Query>,
        val issuers: IssuerTrust,
        val holder: String?,
    )

    private data class TestRay(
        val id: Int,
    ) : ChallengeRay
}

// The verifier only accepts a status list signed by the issuer of the credential, so these credentials need an issuer whose key the test holds.
internal class StatusIssuer(
    private val statusListUrl: String,
) {
    private val key = ECKeyGenerator(Curve.P_256).generate()
    val did = "did:jwk:" + Base64URL.encode(key.toPublicJWK().toJSONString())

    fun issue(revoked: Boolean) =
        arrayOf(
            "issuerKey" to mapOf("type" to "jwk", "jwk" to key.toJSONObject()),
            "issuerDid" to did,
            "credentialStatus" to mapOf("status_list" to mapOf("idx" to if (revoked) 1 else 0, "uri" to statusListUrl)),
        )

    fun statusList(): String {
        // IETF token status list with one bit per entry: entry 0 is valid, entry 1 is revoked.
        val entries = byteArrayOf(0b10)
        val compressed = ByteArrayOutputStream().also { out -> DeflaterOutputStream(out).use { it.write(entries) } }.toByteArray()
        val claims =
            JWTClaimsSet
                .Builder()
                .issuer(did)
                .subject(statusListUrl)
                .issueTime(Date())
                .claim("ttl", 60)
                .claim("status_list", mapOf("bits" to 1, "lst" to Base64URL.encode(compressed).toString()))
                .build()
        val header =
            JWSHeader
                .Builder(JWSAlgorithm.ES256)
                .type(JOSEObjectType("statuslist+jwt"))
                .keyID("$did#0")
                .build()
        return SignedJWT(header, claims).apply { sign(ECDSASigner(key)) }.serialize()
    }
}
