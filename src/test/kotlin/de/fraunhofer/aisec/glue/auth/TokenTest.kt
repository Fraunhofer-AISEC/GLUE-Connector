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

import de.fraunhofer.aisec.glue.did.DIDPrincipal
import de.fraunhofer.aisec.glue.did.DIDTokenIssuer
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.serialization.jackson.jackson
import io.ktor.server.application.install
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class TokenTest {
    @Test
    fun testValidToken() =
        testApplication {
            val config = TestConfig.createConfig()

            application {
                install(ContentNegotiation) { jackson() }
                installAuthentication(config)
            }

            routing {
                authenticate(DID_AUTH) {
                    get("/self") {
                        val did = call.principal<DIDPrincipal>()
                        call.respondText { did?.did.toString() }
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

            val response =
                client.get("/self") {
                    header(HttpHeaders.Authorization, "Bearer $token")
                }

            assertEquals(id.did, response.bodyAsText())
        }

    // TODO: invalid token, wrong audience
}
