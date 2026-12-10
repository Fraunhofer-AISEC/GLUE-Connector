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

import com.fasterxml.jackson.databind.DeserializationFeature
import de.fraunhofer.aisec.glue.auth.config.AuthConfig
import de.fraunhofer.aisec.glue.auth.waltid.DefaultVerifierManager
import de.fraunhofer.aisec.glue.auth.waltid.VerifierManager
import de.fraunhofer.aisec.glue.did.DIDDocument
import de.fraunhofer.aisec.glue.did.DIDResolver
import de.fraunhofer.aisec.glue.did.DIDTokenVerifier
import de.fraunhofer.aisec.glue.did.forLog
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.util.*
import org.slf4j.LoggerFactory
import java.text.ParseException

const val DID_AUTH = "did-auth"

val TokenVerifierKey = AttributeKey<DIDTokenVerifier>("DIDTokenVerifier")

fun interface DIDDocumentLookup {
    suspend fun resolve(did: String): DIDDocument
}

val DIDDocumentLookupKey = AttributeKey<DIDDocumentLookup>("DIDDocumentLookup")
val VerifierManagerKey = AttributeKey<VerifierManager>("VerifierManager")

fun Application.installAuthentication(config: AuthConfig) {
    val client =
        HttpClient(CIO) {
            install(ContentNegotiation) { jackson() }
            followRedirects = false
        }
    val verifierClient =
        HttpClient(CIO) {
            // The verifier is not pinned to a version, so values this code does not know must not fail the whole session
            install(ContentNegotiation) { jackson { enable(DeserializationFeature.READ_UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE) } }
        }
    monitor.subscribe(ApplicationStopped) {
        client.close()
        verifierClient.close()
    }

    val tokenVerifier = DIDTokenVerifier(audience = config.identity.audience, config = config.jwt)
    attributes[TokenVerifierKey] = tokenVerifier
    attributes[DIDDocumentLookupKey] = DIDDocumentLookup { did -> DIDResolver.resolve(did, client, config.jwt.didWebHosts) }
    authentication {
        bearer(DID_AUTH) {
            authenticate { credential ->
                try {
                    // throws exception on error (like invalid token)
                    tokenVerifier.verify(credential.token, client)
                } catch (ex: Exception) {
                    when (ex) {
                        is IllegalArgumentException, is ParseException, is UnsupportedOperationException, is ClientRequestException -> {
                            application.log.debug("DID authentication rejected: {}", ex.message.forLog())
                        }

                        else -> {
                            application.log.warn("DID authentication failed: {}", ex.message.forLog(), ex)
                        }
                    }
                    return@authenticate null
                }
            }
        }
    }

    attributes[VerifierManagerKey] =
        DefaultVerifierManager(
            config.walt,
            verifierClient,
            LoggerFactory.getLogger("waltid:verifier"),
        )

    install(StatusPages) {
        installChallengeHandling()
    }

    routing {
        addAuthenticationRoutes(config)
    }
}

/**
 * Identifies the occurrence of a challenge problem to the client.
 *
 * The verification session id is used rather than the [ChallengeRay]: it is server-generated and
 * opaque, whereas a ray describes the entity being protected and would disclose it (a contract id,
 * say) along with the implementing class name. Server-side logs tie the session id back to the ray
 * and the client DID, so correlation is preserved without the response carrying either.
 */
private fun sessionInstance(sessionId: String) = "/auth/oid4vp/session/$sessionId"

private fun StatusPagesConfig.installChallengeHandling() {
    exception<VerificationChallengeException.Unauthenticated> { call, _ ->
        call.response.header(HttpHeaders.WWWAuthenticate, """Bearer error="invalid_token"""")
        call.respond(
            HttpStatusCode.Unauthorized,
            ProblemDetail(
                title = "Unauthenticated",
                status = HttpStatusCode.Unauthorized.value,
                detail = "A valid DID-bound bearer token is required",
            ),
        )
    }

    exception<VerificationChallengeException.PresentationRequired> { call, cause ->
        call.response.header(
            HttpHeaders.WWWAuthenticate,
            """Bearer error="insufficient_scope",error_description="Verifiable credential presentation required"""",
        )
        call.respond(
            HttpStatusCode.Forbidden,
            ProblemDetail.RequiredPresentation(
                instance = sessionInstance(cause.session.id),
                endpoint = "${sessionInstance(cause.session.id)}/request",
                authorizationRequestUrl = cause.session.properAuthorizationRequestUrl ?: "",
            ),
        )
    }

    exception<VerificationChallengeException.PresentationFailed> { call, cause ->
        call.respond(
            HttpStatusCode.Forbidden,
            ProblemDetail(
                title = "Presentation failed",
                status = HttpStatusCode.Forbidden.value,
                detail = "Credential presentation for this session failed and cannot be retried; repeat the request to start a new session",
                instance = sessionInstance(cause.session.id),
            ),
        )
    }

    exception<VerificationChallengeException.SessionResolutionFailed> { call, cause ->
        call.application.log.error("session resolution failure for ray '{}'", cause.ray.forLog(), cause)
        call.respond(
            HttpStatusCode.ServiceUnavailable,
            ProblemDetail(
                title = "Verification backend unavailable",
                status = HttpStatusCode.ServiceUnavailable.value,
                detail = "Could not reach the credential verification backend",
            ),
        )
    }
}
