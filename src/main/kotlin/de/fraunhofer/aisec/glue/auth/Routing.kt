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

import de.fraunhofer.aisec.glue.auth.config.AuthConfig
import de.fraunhofer.aisec.glue.did.DIDPrincipal
import io.ktor.client.HttpClient
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.application
import io.ktor.server.auth.*
import io.ktor.server.request.contentLength
import io.ktor.server.request.contentType
import io.ktor.server.request.httpMethod
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.copyAndClose
import java.util.UUID

fun Route.addAuthenticationRoutes(config: AuthConfig) =
    route("/auth") {
        val proxClient = HttpClient { followRedirects = false }
        application.monitor.subscribe(ApplicationStopped) { proxClient.close() }

        route("/oid4vp/session/{id}") {
            get("/request") { call.forwardToSession(proxClient, config, "request") }
            post("/request") { call.forwardToSession(proxClient, config, "request") }
            post("/response") { call.forwardToSession(proxClient, config, "response") }
        }
    }

private suspend fun ApplicationCall.forwardToSession(
    client: HttpClient,
    config: AuthConfig,
    endpoint: String,
) {
    val id =
        tryOrNull<IllegalArgumentException, UUID?> { parameters["id"]?.let(UUID::fromString) }
            ?: return respond(
                HttpStatusCode.BadRequest,
                ProblemDetail(
                    status = HttpStatusCode.BadRequest.value,
                    title = "Invalid session id",
                    detail = "The session id must be a UUID",
                ),
            )
    forward(client, "${config.walt.verifierServer}/verification-session/$id/$endpoint")
}

private suspend fun ApplicationCall.forward(
    client: HttpClient,
    target: String,
) {
    val proxyResponse =
        client.request(target) {
            method = request.httpMethod
            request.headers.forEach { name, values -> if (isForwardable(name)) headers.appendAll(name, values) }

            val channel = receiveChannel()
            setBody(
                object : OutgoingContent.ReadChannelContent() {
                    override val contentType = request.contentType()
                    override val contentLength = request.contentLength()

                    override fun readFrom() = channel
                },
            )
        }

    proxyResponse.headers.forEach { name, values ->
        if (isForwardable(name)) values.forEach { response.header(name, it) }
    }

    val proxyChannel = proxyResponse.bodyAsChannel()
    respond(
        status = proxyResponse.status,
        object : OutgoingContent.WriteChannelContent() {
            override val contentType = proxyResponse.contentType()
            override val contentLength = proxyResponse.contentLength()

            override suspend fun writeTo(channel: ByteWriteChannel) {
                proxyChannel.copyAndClose(channel)
            }
        },
    )
}

private val unforwardedHeaders =
    listOf(
        HttpHeaders.Host,
        HttpHeaders.ContentType,
        HttpHeaders.ContentLength,
        HttpHeaders.TransferEncoding,
        HttpHeaders.Connection,
        "Keep-Alive",
        HttpHeaders.ProxyAuthenticate,
        HttpHeaders.ProxyAuthorization,
        HttpHeaders.TE,
        HttpHeaders.Trailer,
        HttpHeaders.Upgrade,
    )

private fun isForwardable(header: String) = unforwardedHeaders.none { it.equals(header, ignoreCase = true) }

private inline fun <reified E : Throwable, T> tryOrNull(block: () -> T): T? =
    try {
        block()
    } catch (ex: Throwable) {
        if (ex is E) null else throw ex
    }
