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
import de.fraunhofer.aisec.glue.auth.dcql.Query
import de.fraunhofer.aisec.glue.auth.waltid.VerifierManager
import de.fraunhofer.aisec.glue.auth.waltid.WaltPolicyResult
import de.fraunhofer.aisec.glue.auth.waltid.WaltPresentedCredential
import de.fraunhofer.aisec.glue.auth.waltid.WaltSessionInfo
import de.fraunhofer.aisec.glue.did.DIDPrincipal
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.log
import io.ktor.server.auth.principal
import io.ktor.utils.io.CancellationException

/**
 * Failure modes for [ApplicationCall.challenge]. Thrown rather than returned so that a caller
 * can never accidentally continue past a failed challenge — an uncaught exception fails the
 * request outright instead of silently falling through, which a discarded `null` return could.
 *
 * Install a StatusPages handler for these (see below) to translate them into responses.
 */
sealed class VerificationChallengeException(
    message: String,
) : RuntimeException(message) {
    class Unauthenticated : VerificationChallengeException("request is missing a valid DID principal")

    class PresentationRequired(
        val session: WaltSessionInfo,
        val ray: ChallengeRay,
    ) : VerificationChallengeException("verifiable credential presentation required for session '${session.id}'")

    class PresentationFailed(
        val session: WaltSessionInfo,
        val ray: ChallengeRay,
    ) : VerificationChallengeException("credential presentation for session '${session.id}' failed and cannot be reattempted")

    class SessionResolutionFailed(
        val ray: ChallengeRay,
        cause: Throwable,
    ) : VerificationChallengeException("failed to resolve verification session for ray '$ray'") {
        init {
            initCause(cause)
        }
    }
}

/**
 * Challenges the incoming request to present credentials according to the specified DCQL query.
 * Returns normally if — and only if — the caller's session is verified. Otherwise throws a
 * [VerificationChallengeException] describing why.
 *
 * If [holder] is given, every presented credential must be bound to that DID (`cnf.kid` or its
 * subject); otherwise the session counts as failed. This requires [query] to demand
 * cryptographic holder binding, since the verifier only proves possession of the key then.
 *
 * **Note:** This is an expensive operation, involving multiple external API calls,
 * such as DID resolving and communication to the OpenID4VP backend.
 */
suspend fun ApplicationCall.challenge(
    ray: ChallengeRay,
    query: Query,
    holder: String? = null,
): PresentedCredentials {
    val manager = application.attributes[VerifierManagerKey]
    val log = application.log
    require(holder == null || query.credentials.all { it.requireCryptographicHolderBinding }) {
        "A holder can only be enforced if every credential query requires cryptographic holder binding"
    }
    val principal = principal<DIDPrincipal>() ?: throw VerificationChallengeException.Unauthenticated()

    log.debug("challenging authenticated client '{}' for ray '{}'", principal.did, ray.toString())

    val session =
        try {
            manager
                .fetchSession(principal.did, ray, query)
                ?.takeUnless { it.isExpired }
                ?: manager.createSession(principal.did, ray, query).also {
                    log.debug("created verification session '{}' for client '{}'", it.id, principal.did)
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.error("failed to resolve verification session for client '{}', ray '{}'", principal.did, ray.toString(), e)
            throw VerificationChallengeException.SessionResolutionFailed(ray, e)
        }

    val presented = session.presentedCredentials.values.flatten()
    val unbound = holder != null && (presented.isEmpty() || presented.any { it.holder != holder })

    when {
        session.isVerified && unbound -> {
            log.warn("session '{}' for client '{}' presented credentials not bound to '{}'", session.id, principal.did, holder)
            manager.forgetSession(principal.did, ray, query)
            throw VerificationChallengeException.PresentationFailed(session, ray)
        }

        session.isVerified -> {
            log.debug("client '{}' satisfied verification session '{}'", principal.did, session.id)
            return PresentedCredentials(session.presentedCredentials)
        }

        session.attempted && !session.reattemptable -> {
            log.warn("session '{}' for client '{}' failed and is not reattemptable", session.id, principal.did)
            manager.forgetSession(principal.did, ray, query)
            throw VerificationChallengeException.PresentationFailed(session, ray)
        }

        else -> {
            log.debug(
                "client '{}' has not completed session '{}' (status={})",
                principal.did,
                session.id,
                session.status,
            )
            throw VerificationChallengeException.PresentationRequired(session, ray)
        }
    }
}

class PresentedCredentials(
    val byQueryId: Map<String, List<WaltPresentedCredential>>,
) {
    operator fun get(queryId: String): WaltPresentedCredential? = byQueryId[queryId]?.firstOrNull()

    val claims: Map<String, JsonNode>
        get() = byQueryId.values.flatten().fold(mutableMapOf()) { acc, c -> acc.apply { putAll(c.claims) } }

    fun summary(): String =
        byQueryId.entries.joinToString(prefix = "PresentedCredentials(", postfix = ")") { (queryId, creds) ->
            "$queryId=[${creds.joinToString("; ") { it.claims.keys.joinToString(", ") }}]"
        }
}
