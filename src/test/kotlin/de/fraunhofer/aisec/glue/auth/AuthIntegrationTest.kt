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
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.Ed25519Signer
import com.nimbusds.jose.jwk.JWK
import com.nimbusds.jose.util.Base64URL
import com.nimbusds.jwt.SignedJWT
import de.fraunhofer.aisec.glue.auth.client.ChallengeHandler
import de.fraunhofer.aisec.glue.auth.dcql.SdJwtVcCredentialBuilder
import de.fraunhofer.aisec.glue.auth.dcql.query
import de.fraunhofer.aisec.glue.did.DIDTokenIssuer
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.serialization.jackson.jackson
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@EnabledIfEnvironmentVariable(named = "AUTH_INTEGRATION_TEST", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthIntegrationTest {
    private val id = TestConfig.createID()
    private val closeables = mutableListOf<AutoCloseable>()
    private val legalName = certificate { claim("legal_name") }

    private lateinit var stack: WaltStack
    private lateinit var connector: Connector
    private lateinit var statusIssuers: IssuerTrust
    private lateinit var holder: Wallet
    private lateinit var expired: Wallet
    private lateinit var active: Wallet
    private lateinit var revoked: Wallet

    @BeforeAll
    fun setUp() =
        runBlocking {
            stack = WaltStack().also(closeables::add)
            connector = Connector().also(closeables::add)
            statusIssuers = IssuerTrust.DIDs(setOf(connector.statusIssuer.did))
            holder = stack.wallet()
            expired = stack.wallet("mapping" to mapOf("exp" to "<timestamp-before-seconds:1d>"))
            active = stack.wallet(*connector.statusIssuer.issue(revoked = false))
            revoked = stack.wallet(*connector.statusIssuer.issue(revoked = true))
        }

    @AfterAll
    fun tearDown() = closeables.forEach { it.close() }

    @Test
    fun `request without token is unauthorized`() = assertUnauthorized(null)

    @Test
    fun `malformed token is unauthorized`() = assertUnauthorized("not.a.token")

    @Test
    fun `token for another audience is unauthorized`() = assertUnauthorized(token(audience = "http://localhost:1"))

    @Test
    fun `token with another typ is unauthorized`() = assertUnauthorized(token(typ = JOSEObjectType("at+jwt")))

    @Test
    fun `token without typ is unauthorized`() = assertUnauthorized(token(typ = null))

    @Test
    fun `expired token is unauthorized`() = assertUnauthorized(token(ttl = -60))

    @Test
    fun `fulfillable query grants access to the requested claims only`() =
        runBlocking {
            val response = client().get(connector.protect(legalName))

            assertEquals(HttpStatusCode.OK, response.status)
            val claims = response.body<JsonNode>()["cert"].single()["claims"]
            assertEquals("Fraunhofer AISEC", claims["legal_name"].asText())
            assertNull(claims["pci_dss_level"])
        }

    @Test
    fun `matching claim values grant access`() =
        runBlocking {
            val query =
                certificate {
                    claim("iso_27001_certified", values = listOf(true))
                    claim("iso_27001_certificate_id", values = listOf("ISO27001-DE-2024-0000", "ISO27001-DE-2024-0042"))
                }

            val response = client().get(connector.protect(query))

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("ISO27001-DE-2024-0042", response.body<JsonNode>()["cert"].single()["claims"]["iso_27001_certificate_id"].asText())
        }

    @Test
    @Disabled("challenge() hands out the by-value request URL, in which wallet2 1.3.1 reads a space as '+', so the value never matches")
    fun `matching claim value with a space grants access`() =
        runBlocking {
            val query = certificate { claim("pci_dss_level", values = listOf("Level 1")) }

            assertEquals(HttpStatusCode.OK, client().get(connector.protect(query)).status)
        }

    @Test
    fun `credential bound to the required holder by cnf jwk grants access`() =
        runBlocking {
            val response = client().get(connector.protect(legalName, holder = holder.did))

            assertEquals(HttpStatusCode.OK, response.status)
            val bound = JWK.parse(response.body<JsonNode>()["cert"].single()["credentialData"]["cnf"]["jwk"].toString())
            val held = JWK.parse(Base64URL(holder.did.removePrefix("did:jwk:")).decodeToString())
            assertEquals(held.computeThumbprint(), bound.computeThumbprint())
        }

    @Test
    fun `credential with a valid status grants access`() =
        runBlocking {
            assertEquals(HttpStatusCode.OK, client(active).get(connector.protect(legalName, issuers = statusIssuers)).status)
        }

    @Test
    fun `verified session is reused without a new presentation`() =
        runBlocking {
            val url = connector.protect(legalName)

            assertEquals(HttpStatusCode.OK, client().get(url).status)
            assertEquals(HttpStatusCode.OK, client(wallet = null).get(url).status)
        }

    @Test
    fun `verifier applies the policies sent with the session`() =
        runBlocking {
            val response = client(wallet = null).get(connector.protect(legalName))

            assertEquals(HttpStatusCode.Forbidden, response.status)
            val policies = stack.session(response.sessionId())["policies"]["vc_policies"]
            assertEquals(
                listOf("signature", "expiration", "not-before", "allowed-issuer", "credential-status"),
                policies.map { it["policy"].asText() },
            )
            assertEquals(TestConfig.issuers.dids, policies[3]["allowed_issuer"].map { it.asText() }.toSet())
            assertEquals("""{"discriminator":"ietf","value":0}""", policies[4]["argument"].toString())
        }

    @Test
    fun `wallet posts the presentation through the proxy`() =
        runBlocking {
            val url = connector.protect(legalName)
            val session = client(wallet = null).get(url).sessionId()

            assertEquals(HttpStatusCode.OK, client().get(url).status)
            assertContains(connector.proxied, "POST /auth/oid4vp/session/$session/response")
        }

    @Test
    fun `wallet fetches the request through the proxy`() =
        runBlocking {
            val url = connector.protect(legalName)
            val session = client(wallet = null).get(url).sessionId()

            stack.present(holder, stack.session(session)["bootstrapAuthorizationRequestUrl"].asText())

            assertEquals(HttpStatusCode.OK, client(wallet = null).get(url).status)
            assertContains(connector.proxied, "GET /auth/oid4vp/session/$session/request")
        }

    @Test
    fun `wallet presents to the verifier directly if the client allows its host`() =
        runBlocking {
            val direct = Connector(proxy = false).also(closeables::add)
            val token = token(audience = direct.config.identity.audience)
            val verifier = Url(direct.config.walt.verifierUrlPrefix).host

            val response = client(token = token, verifierHosts = setOf(verifier)).get(direct.protect(legalName))

            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(direct.proxied.isEmpty())
        }

    @Test
    fun `challenge naming a verifier host the client does not allow is not followed`() =
        runBlocking {
            assertEquals(HttpStatusCode.Forbidden to 0, attempt(connector.protect(legalName), verifierHosts = emptySet()))
        }

    @Test
    fun `challenge the wallet cannot fulfil is retried maxAttempts times`() =
        runBlocking {
            val query = certificate { claim("iso_27001_certified", values = listOf(false)) }

            assertEquals(HttpStatusCode.Forbidden to 3, attempt(connector.protect(query), maxAttempts = 3U))
        }

    @Test
    fun `consecutive challenges are answered within maxAttempts`() =
        runBlocking {
            val certified = query { sdJWT("iso", VCT) { claim("iso_27001_certified", values = listOf(true)) } }

            assertEquals(HttpStatusCode.Forbidden to 1, attempt(connector.protect(legalName, certified), maxAttempts = 1U))
            assertEquals(HttpStatusCode.OK to 2, attempt(connector.protect(legalName, certified), maxAttempts = 2U))
        }

    @Test
    fun `claim value that does not match denies access`() =
        runBlocking {
            val query = certificate { claim("iso_27001_certified", values = listOf(false)) }

            assertDenied(client().get(connector.protect(query)), "access_denied")
        }

    @Test
    fun `credential type the wallet does not hold denies access`() =
        runBlocking {
            val query = query { sdJWT("cert", "$VCT/other") { claim("legal_name") } }

            assertDenied(client().get(connector.protect(query)), "access_denied")
        }

    @Test
    fun `credential of an untrusted issuer denies access`() =
        runBlocking {
            assertDenied(client(active).get(connector.protect(legalName)), "allowed-issuer")
        }

    @Test
    fun `expired credential denies access`() =
        runBlocking {
            assertDenied(client(expired).get(connector.protect(legalName)), "exp-check")
        }

    @Test
    fun `revoked credential denies access`() =
        runBlocking {
            assertDenied(client(revoked).get(connector.protect(legalName, issuers = statusIssuers)), "credential-status")
        }

    @Test
    fun `credential bound to another holder denies access`() =
        runBlocking {
            val response = client().get(connector.protect(legalName, holder = TestConfig.createID().did))

            assertEquals(HttpStatusCode.Forbidden, response.status)
            assertEquals("Presentation failed", response.body<JsonNode>()["title"].asText())
        }

    private fun certificate(claims: SdJwtVcCredentialBuilder.() -> Unit) = query { sdJWT("cert", VCT, block = claims) }

    private fun assertUnauthorized(token: String?) =
        runBlocking {
            assertEquals(HttpStatusCode.Unauthorized, client(token = token).get(connector.protect(legalName)).status)
        }

    private suspend fun assertDenied(
        response: HttpResponse,
        failure: String,
    ) {
        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertContains(stack.session(response.sessionId())["failure"].toString(), failure)
    }

    private suspend fun attempt(
        url: String,
        maxAttempts: UInt = 1U,
        verifierHosts: Set<String> = setOf(CONNECTOR_HOST),
    ): Pair<HttpStatusCode, Int> {
        val presentations = AtomicInteger()
        val response = client(maxAttempts = maxAttempts, verifierHosts = verifierHosts, presentations = presentations).get(url)
        return response.status to presentations.get()
    }

    private suspend fun HttpResponse.sessionId() = body<JsonNode>()["instance"].asText().substringAfterLast('/')

    private fun token(
        audience: String = connector.config.identity.audience,
        ttl: Long = 300,
        typ: JOSEObjectType? = JOSEObjectType.JWT,
    ): String {
        val jwt = DIDTokenIssuer(id.did, id.jwk).issue(id.did, id.did, listOf(audience), ttl)
        if (typ == jwt.header.type) return jwt.serialize()
        val header = JWSHeader.Builder(jwt.header).type(typ).build()
        return SignedJWT(header, jwt.jwtClaimsSet).apply { sign(Ed25519Signer(id.jwk.toOctetKeyPair())) }.serialize()
    }

    private fun client(
        wallet: Wallet? = holder,
        token: String? = token(),
        maxAttempts: UInt = 1U,
        verifierHosts: Set<String> = setOf(CONNECTOR_HOST),
        presentations: AtomicInteger = AtomicInteger(),
    ) = HttpClient(CIO) {
        install(ContentNegotiation) { jackson() }
        token?.let { defaultRequest { bearerAuth(it) } }
        wallet?.let {
            install(ChallengeHandler) {
                client =
                    HttpClient(CIO) {
                        install(ContentNegotiation) { jackson() }
                        install(createClientPlugin("PresentationCounter") { onRequest { _, _ -> presentations.incrementAndGet() } })
                    }.also(closeables::add)
                walt = TestConfig.createWaltConfig(walletId = it.id, walletKeyReference = it.keyId)
                this.maxAttempts = maxAttempts
                this.verifierHosts = verifierHosts
            }
        }
    }.also(closeables::add)
}
