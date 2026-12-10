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
package de.fraunhofer.aisec.glue.auth.waltid

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import de.fraunhofer.aisec.glue.auth.ChallengeRay
import de.fraunhofer.aisec.glue.auth.IssuerTrust
import de.fraunhofer.aisec.glue.auth.config.WaltConfig
import de.fraunhofer.aisec.glue.auth.dcql.Query
import de.fraunhofer.aisec.glue.did.forLog
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.slf4j.Logger

internal class DefaultVerifierManager(
    private val config: WaltConfig,
    private val client: HttpClient,
    private val log: Logger,
) : VerifierManager {
    // Least recently used entries are dropped first, so self-made DIDs cannot grow it without bound.
    private val lookupCache =
        object : LinkedHashMap<SessionKey, String>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SessionKey, String>) = size > MAX_CACHED_SESSIONS
        }
    private val locks = Array(LOCK_STRIPES) { Mutex() }

    override suspend fun obtainSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
        issuers: IssuerTrust,
    ): WaltSessionInfo {
        val key = SessionKey(did, ray, query, issuers)
        return locks[Math.floorMod(key.hashCode(), LOCK_STRIPES)].withLock {
            val sessionId = synchronized(lookupCache) { lookupCache[key] }
            sessionId?.let { fetchSessionById(it) }?.takeUnless { it.isExpired } ?: createSession(key)
        }
    }

    private suspend fun createSession(key: SessionKey): WaltSessionInfo {
        log.info("creating verification session for client '{}'.", key.did.forLog())

        // Naming policies replaces the verifier's default, so the signature check is listed as well.
        // Expiry, not-before and status pass for credentials that carry no such claim.
        // The objects are added as a list: a JsonNode is itself an Iterable, so `+ node` would add its values instead.
        val sent =
            SIMPLE_POLICIES.map(JsonNodeFactory.instance::textNode) + listOf(key.issuers.toPolicy(), statusPolicy())
        val policies = WaltPolicies(sent)
        val setup =
            WaltSessionSetup(
                urlConfig =
                    WaltSessionSetup.URLConfig(
                        host = config.verifierUrlHost,
                        prefix = config.verifierUrlPrefix,
                    ),
                coreFlow = WaltSessionSetup.CoreFlow(key.query, policies),
            )

        val creation =
            client.post(config.verifierUrl("verification-session/create")) {
                expectSuccess = true
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                setBody(setup)
            }

        val sessionId = creation.body<WaltSessionCreation>().sessionId
        val session = fetchSessionById(sessionId)

        if (session != null) {
            // Fail closed if the verifier dropped a policy, as it then accepts e.g. any issuer or expired credentials.
            val applied =
                session.policies
                    ?.credentialPolicies
                    .orEmpty()
                    .map { it.policyId() }
                    .toSet()
            val missing = sent.map { it.policyId() } - applied
            check(missing.isEmpty()) { "verifier did not apply policies $missing to session '$sessionId'" }
            synchronized(lookupCache) { lookupCache[key] = sessionId }
            return session
        } else {
            log.error("failed to create verification session, or could not fetch afterward.")
            throw IllegalStateException("failed to create verification session")
        }
    }

    override fun forgetSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
        issuers: IssuerTrust,
        sessionId: String,
    ) {
        synchronized(lookupCache) { lookupCache.remove(SessionKey(did, ray, query, issuers), sessionId) }
    }

    private suspend fun fetchSessionById(sessionId: String): WaltSessionInfo? {
        val response = client.get(config.verifierUrl("verification-session/$sessionId/info"))

        return when (response.status) {
            HttpStatusCode.OK -> {
                response.body<WaltSessionInfo>().also {
                    log.info("checked verification session '{}', state is '{}'.", sessionId.forLog(), it.status.forLog())
                }
            }

            HttpStatusCode.NotFound -> {
                null
            }

            else -> {
                val message = response.bodyAsText()
                log.error(
                    "failed to fetch session from verifier: status {} with message '{}'.",
                    response.status,
                    message.forLog(),
                )
                throw IllegalStateException("failed to fetch session from verifier")
            }
        }
    }

    private fun IssuerTrust.toPolicy(): JsonNode =
        JsonNodeFactory.instance.objectNode().apply {
            when (this@toPolicy) {
                is IssuerTrust.DIDs -> {
                    put(POLICY, "allowed-issuer")
                    putArray("allowed_issuer").apply { dids.forEach(::add) }
                }

                is IssuerTrust.X509 -> {
                    put(POLICY, "x509-trust")
                    putArray("trustRoots").apply { roots.forEach(::add) }
                }
            }
        }

    private fun statusPolicy(): JsonNode =
        JsonNodeFactory.instance.objectNode().apply {
            put(POLICY, "credential-status")
            putObject("argument").apply {
                put("discriminator", "ietf")
                put("value", 0)
            }
        }

    private fun JsonNode.policyId(): String = if (isTextual) asText() else path(POLICY).asText()

    private data class SessionKey(
        val did: String,
        val ray: ChallengeRay,
        val query: Query,
        val issuers: IssuerTrust,
    )

    private companion object {
        const val POLICY = "policy"
        val SIMPLE_POLICIES = listOf("signature", "expiration", "not-before")
        const val MAX_CACHED_SESSIONS = 10_000
        const val LOCK_STRIPES = 64
    }
}
