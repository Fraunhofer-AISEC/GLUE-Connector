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
import com.nimbusds.jose.jwk.JWK
import de.fraunhofer.aisec.glue.auth.dcql.Query
import de.fraunhofer.aisec.glue.auth.waltid.WaltPresentedCredential
import de.fraunhofer.aisec.glue.auth.waltid.WaltSessionInfo
import de.fraunhofer.aisec.glue.did.DIDPrincipal
import de.fraunhofer.aisec.glue.did.forLog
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
 * Only credentials issued by [issuers] are accepted.
 *
 * If [holder] is given, every presented credential must be bound to that DID; otherwise the
 * session counts as failed. A credential bound by `cnf.jwk` (SD-JWT VC key binding) is bound
 * if, and only if, that key has the same RFC 7638 thumbprint as a key the DID document of
 * [holder] lists under `authentication`. `assertionMethod` does not count: that relationship is
 * for issuing statements, while the key binding proves the holder authenticated with the key.
 * If the DID cannot be resolved, the key does not match, or it cannot be parsed, the credential
 * is not bound. Any other credential is bound if its `cnf.kid` DID, else its subject, is [holder].
 * This requires [query] to demand cryptographic holder binding, since the verifier only proves
 * possession of the key then.
 *
 * **Note:** This is an expensive operation, involving multiple external API calls,
 * such as DID resolving and communication to the OpenID4VP backend.
 */
suspend fun ApplicationCall.challenge(
    ray: ChallengeRay,
    query: Query,
    issuers: IssuerTrust,
    holder: String? = null,
): PresentedCredentials {
    val manager = application.attributes[VerifierManagerKey]
    val log = application.log
    require(holder == null || query.credentials.all { it.requireCryptographicHolderBinding }) {
        "A holder can only be enforced if every credential query requires cryptographic holder binding"
    }
    val principal = principal<DIDPrincipal>() ?: throw VerificationChallengeException.Unauthenticated()

    log.debug("challenging authenticated client '{}' for ray '{}'", principal.did.forLog(), ray.forLog())

    val session =
        try {
            manager.obtainSession(principal.did, ray, query, issuers)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.error("failed to resolve verification session for client '{}', ray '{}'", principal.did.forLog(), ray.forLog(), e)
            throw VerificationChallengeException.SessionResolutionFailed(ray, e)
        }

    val presented = session.presentedCredentials.values.flatten()
    val unbound = holder != null && session.isVerified && (presented.isEmpty() || !isBoundTo(holder, presented))

    when {
        session.isVerified && unbound -> {
            log.warn(
                "session '{}' for client '{}' presented credentials not bound to '{}'",
                session.id.forLog(),
                principal.did.forLog(),
                holder.forLog(),
            )
            manager.forgetSession(principal.did, ray, query, issuers, session.id)
            throw VerificationChallengeException.PresentationFailed(session, ray)
        }

        session.isVerified -> {
            log.debug("client '{}' satisfied verification session '{}'", principal.did.forLog(), session.id.forLog())
            return PresentedCredentials(session.presentedCredentials)
        }

        session.attempted && !session.reattemptable -> {
            log.warn("session '{}' for client '{}' failed and is not reattemptable", session.id.forLog(), principal.did.forLog())
            manager.forgetSession(principal.did, ray, query, issuers, session.id)
            throw VerificationChallengeException.PresentationFailed(session, ray)
        }

        else -> {
            log.debug(
                "client '{}' has not completed session '{}' (status={})",
                principal.did.forLog(),
                session.id.forLog(),
                session.status.forLog(),
            )
            throw VerificationChallengeException.PresentationRequired(session, ray)
        }
    }
}

private suspend fun ApplicationCall.isBoundTo(
    holder: String,
    credentials: List<WaltPresentedCredential>,
): Boolean {
    val keys = if (credentials.any { it.holderJwk != null }) authenticationKeys(holder) else emptySet()
    return credentials.all { credential ->
        credential.holderJwk?.let { thumbprint(it) in keys } ?: (credential.holder == holder)
    }
}

private suspend fun ApplicationCall.authenticationKeys(did: String): Set<String?> =
    try {
        val document = application.attributes[DIDDocumentLookupKey].resolve(did)
        document.verificationMethods
            .filter { it.id in document.authentication }
            .mapNotNull { it.publicKeyJwk }
            .mapTo(mutableSetOf()) { it.computeThumbprint().toString() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        application.log.warn("could not resolve holder DID '{}': {}", did, e.message)
        emptySet()
    }

private fun thumbprint(jwk: JsonNode): String? = runCatching { JWK.parse(jwk.toString()).computeThumbprint().toString() }.getOrNull()

class PresentedCredentials(
    val byQueryId: Map<String, List<WaltPresentedCredential>>,
) {
    operator fun get(queryId: String): WaltPresentedCredential? = byQueryId[queryId]?.firstOrNull()

    fun claim(
        queryId: String,
        name: String,
    ): JsonNode? = get(queryId)?.claims?.get(name)

    fun summary(): String =
        byQueryId.entries.joinToString(prefix = "PresentedCredentials(", postfix = ")") { (queryId, creds) ->
            "$queryId=[${creds.joinToString("; ") { it.claims.keys.joinToString(", ") }}]"
        }
}
