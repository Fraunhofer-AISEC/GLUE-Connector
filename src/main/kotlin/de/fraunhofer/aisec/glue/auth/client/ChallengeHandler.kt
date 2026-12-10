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
package de.fraunhofer.aisec.glue.auth.client

import com.fasterxml.jackson.databind.JsonNode
import de.fraunhofer.aisec.glue.auth.ProblemDetail
import de.fraunhofer.aisec.glue.auth.waltid.PresentCredentialRequest
import de.fraunhofer.aisec.glue.did.forLog
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.api.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.util.*
import io.ktor.utils.io.*
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("OpenID4VPChallengeHandler")

val ChallengeHandler =
    createClientPlugin("OpenID4VPChallengeHandler", ::ChallengeHandlerConfig) {

        val walletClient =
            requireNotNull(pluginConfig.client) {
                "ChallengeHandler requires 'client' to be configured"
            }

        val walt =
            requireNotNull(pluginConfig.walt) {
                "ChallengeHandler requires 'walt' to be configured"
            }

        client.plugin(HttpSend).intercept { request ->
            var call = execute(request)
            var attempts = 0U

            while (attempts < pluginConfig.maxAttempts) {
                val url = call.response.requiredPresentationUrl() ?: break
                if (!namesAllowedVerifier(url, pluginConfig.verifierHosts + request.url.host)) {
                    log.info(
                        "ignoring presentation challenge from '{}': it names a verifier that is not allowed",
                        request.url.host.forLog(),
                    )
                    return@intercept call
                }
                log.debug(
                    "resolving credential presentation challenge for '{}' (attempt {}/{})",
                    url.forLog(),
                    attempts + 1U,
                    pluginConfig.maxAttempts,
                )

                val presentRequest =
                    PresentCredentialRequest(
                        requestUrl = url,
                        keyId = walt.walletKeyReference,
                        did = walt.walletDidReference,
                    )

                val response =
                    try {
                        walletClient.post(walt.walletUrl("wallet/${walt.walletId}/credentials/present")) {
                            header(HttpHeaders.ContentType, ContentType.Application.Json)
                            setBody(presentRequest)
                            expectSuccess = true
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ResponseException) {
                        log.warn(
                            "wallet rejected presentation for '{}': {} — {}",
                            url.forLog(),
                            e.response.status,
                            runCatching { e.response.bodyAsText() }.getOrNull().forLog(),
                        )
                        return@intercept call
                    } catch (e: Exception) {
                        log.error("failed to reach wallet while resolving challenge for '{}'", url.forLog(), e)
                        return@intercept call
                    }

                val body =
                    runCatching { response.body<JsonNode>() }.getOrElse {
                        log.warn("wallet returned an unparseable body for '{}'", url.forLog(), it)
                        null
                    }

                log.debug("wallet accepted presentation for '{}' ({})", url.forLog(), response.status)
                log.trace("wallet presentation response for '{}': {}", url.forLog(), body.forLog(1000))

                attempts++
                call = execute(request)

                if (call.response.status == HttpStatusCode.Forbidden) {
                    log.warn("presentation for '{}' was accepted by the wallet but the request is still forbidden", url.forLog())
                }
            }

            return@intercept call
        }
    }

private suspend fun HttpResponse.requiredPresentationUrl(): String? {
    if (status != HttpStatusCode.Forbidden) return null
    val problem = runCatching { body<JsonNode>() }.getOrNull() ?: return null
    if (problem.path("type").textValue() != ProblemDetail.RequiredPresentation.TYPE) return null
    return problem.path("authorizationRequestUrl").textValue()
}

/**
 * The wallet fetches the request from, and sends the presentation to, wherever the authorization
 * request says. A challenge is therefore only followed if all of these locations are on [hosts].
 */
private fun namesAllowedVerifier(
    authorizationRequestUrl: String,
    hosts: Set<String>,
): Boolean {
    val parameters = parseQueryString(authorizationRequestUrl.substringAfter('?', ""))
    val targets = listOf("request_uri", "response_uri", "redirect_uri").mapNotNull { parameters[it] }
    return targets.isNotEmpty() && targets.all { isOnHosts(it, hosts) }
}

private fun isOnHosts(
    target: String,
    hosts: Set<String>,
): Boolean {
    // Rejects what a wallet might parse to a different host than we do.
    if ('@' in target || '\\' in target) return false
    val url = runCatching { Url(target) }.getOrNull() ?: return false
    return url.protocol.name in setOf("http", "https") && hosts.any { it.equals(url.host, ignoreCase = true) }
}
