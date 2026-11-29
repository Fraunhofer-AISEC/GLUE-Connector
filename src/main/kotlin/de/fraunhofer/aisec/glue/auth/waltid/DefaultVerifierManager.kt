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

import de.fraunhofer.aisec.glue.auth.ChallengeRay
import de.fraunhofer.aisec.glue.auth.config.WaltConfig
import de.fraunhofer.aisec.glue.auth.dcql.Query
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
import org.slf4j.Logger
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap

internal class DefaultVerifierManager(
    private val config: WaltConfig,
    private val client: HttpClient,
    private val log: Logger,
) : VerifierManager {
    private val lookupCache: ConcurrentMap<Triple<String, ChallengeRay, Query>, String> = ConcurrentHashMap()

    private fun lookupSessionId(
        did: String,
        ray: ChallengeRay,
        query: Query,
    ): String? = lookupCache[Triple(did, ray, query)]

    private fun updateSessionId(
        did: String,
        ray: ChallengeRay,
        query: Query,
        sessionId: String,
    ) {
        lookupCache[Triple(did, ray, query)] = sessionId
    }

    override suspend fun createSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
    ): WaltSessionInfo {
        log.info("creating verification session for client '{}'.", did)

        val setup =
            WaltSessionSetup(
                urlConfig =
                    WaltSessionSetup.URLConfig(
                        host = config.verifierUrlHost,
                        prefix = config.verifierUrlPrefix,
                    ),
                coreFlow = WaltSessionSetup.CoreFlow(query),
            )

        val creation =
            client.post("/verification-session/create") {
                expectSuccess = true
                header(HttpHeaders.ContentType, ContentType.Application.Json)
                setBody(setup)
            }

        val sessionId = creation.body<WaltSessionCreation>().sessionId
        val session = fetchSessionById(sessionId)

        if (session != null) {
            updateSessionId(did, ray, query, sessionId)
            return session
        } else {
            log.error("failed to create verification session, or could not fetch afterward.")
            throw IllegalStateException("failed to create verification session")
        }
    }

    override suspend fun fetchSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
    ): WaltSessionInfo? {
        val sessionId = lookupSessionId(did, ray, query) ?: return null
        return fetchSessionById(sessionId)
    }

    override fun forgetSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
    ) {
        lookupCache.remove(Triple(did, ray, query))
    }

    private suspend fun fetchSessionById(sessionId: String): WaltSessionInfo? {
        val response = client.get("/verification-session/$sessionId/info")

        return when (response.status) {
            HttpStatusCode.OK -> {
                response.body<WaltSessionInfo>().also {
                    log.info("checked verification session '{}', state is '{}'.", sessionId, it.status)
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
                    message,
                )
                throw IllegalStateException("failed to fetch session from verifier")
            }
        }
    }
}
