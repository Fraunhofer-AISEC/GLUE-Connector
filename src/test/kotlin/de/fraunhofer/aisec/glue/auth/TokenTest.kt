package de.fraunhofer.aisec.glue.auth

import de.fraunhofer.aisec.glue.auth.did.DIDPrincipal
import de.fraunhofer.aisec.glue.auth.did.DIDTokenIssuer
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
    fun testValidToken() = testApplication {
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
        val token = DIDTokenIssuer(id.did, id.jwk).issue(
            issuer = id.did,
            subject = id.did,
            audience = listOf(config.identity.audience),
            ttl = 5 * 60,
        ).serialize()

        val response = client.get("/self") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }

        assertEquals(id.did, response.bodyAsText())
    }

    // TODO: invalid token, wrong audience

}