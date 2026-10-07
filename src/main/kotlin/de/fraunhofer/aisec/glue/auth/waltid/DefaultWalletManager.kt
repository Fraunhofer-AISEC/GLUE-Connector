package de.fraunhofer.aisec.glue.auth.waltid

import com.fasterxml.jackson.databind.JsonNode
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import org.slf4j.Logger
import java.util.UUID

internal class DefaultWalletManager(
    private val client: HttpClient,
    private val log: Logger,
    override val walletId: UUID,
) : WalletManager {

    override suspend fun resolveRequest(request: PresentCredentialRequest): JsonNode? {
        log.debug("Resolving presentation request for wallet {}", walletId)

        val response: HttpResponse = try {
            client.post("/wallet/$walletId/credentials/present") {
                setBody(request)
            }
        } catch (e: Exception) {
            log.error("failed to reach wallet service for wallet {}", walletId, e)
            return null
        }

        val rawBody = response.bodyAsText()

        if (!response.status.isSuccess()) {
            log.error(
                "wallet service returned {} while presenting credentials for wallet {}: {}",
                response.status, walletId, rawBody,
            )
            return null
        }

        try {
            log.debug("successfully resolved presentation request for wallet {}", walletId)
            return response.body<JsonNode>()
        } catch (e: Exception) {
            log.error(
                "Could not parse wallet service response as JSON for wallet {}: {}",
                walletId, rawBody, e,
            )
            return null
        }
    }

}