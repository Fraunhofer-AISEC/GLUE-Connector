package de.fraunhofer.aisec.glue.auth

import de.fraunhofer.aisec.glue.auth.config.AuthConfig
import de.fraunhofer.aisec.glue.auth.did.DIDPrincipal
import io.ktor.client.HttpClient
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.content.OutgoingContent
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.*
import io.ktor.server.request.contentLength
import io.ktor.server.request.contentType
import io.ktor.server.request.httpMethod
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.util.appendAll
import io.ktor.util.toMap
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.copyAndClose
import java.util.UUID

fun Route.addAuthenticationRoutes(config: AuthConfig) = route("/auth") {
    val proxClient = HttpClient()

    route("/oid4vp/session/{id}") {
        get("/request") {
            val id = tryOrNull<IllegalArgumentException, UUID?> { call.parameters["id"]?.let(UUID::fromString) }
            call.forward(proxClient, config.walt.verifierServer + "/verification-session/$id/request")
        }
        post("/request") {
            val id = tryOrNull<IllegalArgumentException, UUID?> { call.parameters["id"]?.let(UUID::fromString) }
            call.forward(proxClient, config.walt.verifierServer + "/verification-session/$id/request")
        }
        post("/response") {
            val id = tryOrNull<IllegalArgumentException, UUID?> { call.parameters["id"]?.let(UUID::fromString) }
            call.forward(proxClient, config.walt.verifierServer + "/verification-session/$id/response")
        }
    }
}

private suspend fun ApplicationCall.forward(client: HttpClient, target: String) {
    val proxyResponse = client.request(target) {
        method = request.httpMethod
        headers.appendAll(request.headers.toMap())

        val channel = receiveChannel()
        setBody(object : OutgoingContent.ReadChannelContent() {
            override val contentType = request.contentType()
            override val contentLength = request.contentLength()
            override fun readFrom() = channel
        })
    }

    val dontForward = listOf(
        "Transfer-Encoding",
        "Content-Length",
        "Connection",
        "Keep-Alive",
        "Proxy-Authenticate",
        "Proxy-Authorization",
        "TE",
        "Trailers",
        "Upgrade",
    )
    proxyResponse.headers.forEach { header, values ->
        if (!dontForward.contains(header)) {
            for (value in values) response.header(header, value)
        }
    }

    val proxyChannel = proxyResponse.bodyAsChannel()
    respond(status = proxyResponse.status, object : OutgoingContent.WriteChannelContent() {
        override suspend fun writeTo(channel: ByteWriteChannel) { proxyChannel.copyAndClose(channel) }
    })
}

private inline fun <reified E : Throwable, T> tryOrNull(block: () -> T): T? {
    return try { block() } catch (ex: Throwable) { if(ex is E) null else throw ex }
}
