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

import de.fraunhofer.aisec.glue.auth.client.ChallengeHandler
import de.fraunhofer.aisec.glue.auth.dcql.Query
import de.fraunhofer.aisec.glue.auth.dcql.query
import de.fraunhofer.aisec.glue.did.DIDTokenIssuer
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariables
import kotlin.test.assertEquals
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation as ClientContentNegotation

class QueryTest {
    @Test
    @EnabledIfEnvironmentVariables(
        value = [
            EnabledIfEnvironmentVariable(named = "VCT", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "KEY_ID", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "WALLET_ID", matches = ".+"),
        ],
    )
    fun testFulfillableQuery() {
        val query =
            query {
                sdJWT("cert", System.getenv("VCT")) {
                    claim("legal_name", id = "legal_name")
                    claim("iso_27001_certified", id = "iso_27001_certified", values = listOf(true))
                }
            }
        testQuery(query) {
            assertEquals(HttpStatusCode.OK, it.status)
        }
    }

    @Test
    @EnabledIfEnvironmentVariables(
        value = [
            EnabledIfEnvironmentVariable(named = "VCT", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "KEY_ID", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "WALLET_ID", matches = ".+"),
        ],
    )
    fun testMultiCertificationQuery() {
        val query =
            query {
                sdJWT("cert", System.getenv("VCT")) {
                    claim("legal_name", id = "legal_name")
                    claim("iso_27001_certified", id = "iso_27001_certified", values = listOf(true))
                    claim("soc2_type2_certified", id = "soc2_type2_certified", values = listOf(true))
                }
            }
        testQuery(query) {
            assertEquals(HttpStatusCode.OK, it.status)
        }
    }

    @Test
    @EnabledIfEnvironmentVariables(
        value = [
            EnabledIfEnvironmentVariable(named = "VCT", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "KEY_ID", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "WALLET_ID", matches = ".+"),
        ],
    )
    fun testUnfulfillableQuery() {
        val query =
            query {
                sdJWT("cert", System.getenv("VCT")) {
                    claim("legal_name", id = "legal_name")
                    claim("fedramp_certified", id = "fedramp_certified") // never issued by this profile
                }
            }
        testQuery(query) {
            assertEquals(HttpStatusCode.Forbidden, it.status)
        }
    }

    @Test
    @EnabledIfEnvironmentVariables(
        value = [
            EnabledIfEnvironmentVariable(named = "VCT", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "KEY_ID", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "WALLET_ID", matches = ".+"),
        ],
    )
    fun testWrongValueQuery() {
        val query =
            query {
                sdJWT("cert", System.getenv("VCT")) {
                    claim("pci_dss_level", id = "pci_dss_level", values = listOf("Level 4"))
                }
            }
        testQuery(query) {
            assertEquals(HttpStatusCode.Forbidden, it.status)
        }
    }

    @Test
    @EnabledIfEnvironmentVariables(
        value = [
            EnabledIfEnvironmentVariable(named = "VCT", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "KEY_ID", matches = ".+"),
            EnabledIfEnvironmentVariable(named = "WALLET_ID", matches = ".+"),
        ],
    )
    fun testWrongVctQuery() {
        val query =
            query {
                sdJWT("cert", "https://not-what-was-issued.example/nope") {
                    claim("legal_name", id = "legal_name")
                }
            }
        testQuery(query) {
            assertEquals(HttpStatusCode.Forbidden, it.status)
        }
    }

    private fun testQuery(
        query: Query,
        callback: (HttpResponse) -> Unit,
    ) = testApplication {
        val config = TestConfig.createConfig()

        application {
            install(ContentNegotiation) { jackson() }
            installAuthentication(config)
        }

        routing {
            authenticate(DID_AUTH) {
                get("/test") {
                    val result = call.challenge(TestRay, query, TestConfig.issuers)
                    call.respond(HttpStatusCode.OK, "")
                }
            }
        }

        val id = TestConfig.createID()
        val token =
            DIDTokenIssuer(id.did, id.jwk)
                .issue(
                    issuer = id.did,
                    subject = id.did,
                    audience = listOf(config.identity.audience),
                    ttl = 5 * 60,
                ).serialize()

        client =
            createClient {
                install(ClientContentNegotation) { jackson() }
                install(ChallengeHandler) {
                    this.client =
                        HttpClient(CIO) {
                            install(ClientContentNegotation) { jackson() }
                            defaultRequest { url(config.walt.walletServer) }
                        }
                    this.walt = config.walt
                    this.verifierHosts = setOf(Url(config.walt.verifierUrlPrefix).host)
                }
            }
        val response =
            client.get("/test") {
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        callback(response)
    }

    object TestRay : ChallengeRay
}
