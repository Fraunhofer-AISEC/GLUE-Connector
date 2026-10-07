package de.fraunhofer.aisec.glue.auth.client

import com.fasterxml.jackson.databind.JsonNode
import de.fraunhofer.aisec.glue.auth.ProblemDetail
import de.fraunhofer.aisec.glue.auth.waltid.PresentCredentialRequest
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.api.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.util.*
import io.ktor.utils.io.*
import org.slf4j.LoggerFactory

private val ChallengeAttemptsKey = AttributeKey<UInt>("OpenID4VPChallengeAttempts")
private val log = LoggerFactory.getLogger("OpenID4VPChallengeHandler")

val ChallengeHandler = createClientPlugin("OpenID4VPChallengeHandler", ::ChallengeHandlerConfig) {

    val walletClient = requireNotNull(pluginConfig.client) {
        "ChallengeHandler requires 'client' to be configured"
    }

    val walt = requireNotNull(pluginConfig.walt) {
        "ChallengeHandler requires 'walt' to be configured"
    }

    client.plugin(HttpSend).intercept { request ->
        var call = execute(request)
        val attempts = request.attributes.getOrNull(ChallengeAttemptsKey) ?: 0U

        val detail = call.response.asRequiredPresentationChallenge()
        if (detail != null && attempts < pluginConfig.maxAttempts) {
            val url = detail.authorizationRequestUrl
            log.debug(
                "resolving credential presentation challenge for '{}' (attempt {}/{})",
                url, attempts + 1U, pluginConfig.maxAttempts,
            )

            val presentRequest = PresentCredentialRequest(
                requestUrl = url,
                keyId = walt.walletKeyReference,
                did = walt.walletDidReference,
            )

            val response = try {
                walletClient.post("/wallet/${walt.walletId}/credentials/present") {
                    header(HttpHeaders.ContentType, ContentType.Application.Json)
                    setBody(presentRequest)
                    expectSuccess = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ResponseException) {
                log.warn(
                    "wallet rejected presentation for '{}': {} — {}",
                    url, e.response.status, runCatching { e.response.bodyAsText() }.getOrNull(),
                )
                return@intercept call
            } catch (e: Exception) {
                log.error("failed to reach wallet while resolving challenge for '{}'", url, e)
                return@intercept call
            }

            val body = runCatching { response.body<JsonNode>() }.getOrElse {
                log.warn("wallet returned an unparseable body for '{}'", url, it)
                null
            }

            log.debug("wallet accepted presentation for '{}' ({})", url, response.status)
            log.trace("wallet presentation response for '{}': {}", url, body)

            request.attributes.put(ChallengeAttemptsKey, attempts + 1U)
            call = execute(request)

            if (call.response.status == HttpStatusCode.Forbidden) {
                log.warn("presentation for '{}' was accepted by the wallet but the request is still forbidden", url)
            }
        }

        return@intercept call
    }
}

private suspend fun HttpResponse.asRequiredPresentationChallenge(): ProblemDetail.RequiredPresentation? {
    if (status != HttpStatusCode.Forbidden) return null
    return runCatching { body<ProblemDetail.RequiredPresentation>() }.getOrNull()
}
