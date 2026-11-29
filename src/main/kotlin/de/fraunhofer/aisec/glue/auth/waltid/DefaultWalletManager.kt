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

        val response: HttpResponse =
            try {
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
                response.status,
                walletId,
                rawBody,
            )
            return null
        }

        try {
            log.debug("successfully resolved presentation request for wallet {}", walletId)
            return response.body<JsonNode>()
        } catch (e: Exception) {
            log.error(
                "Could not parse wallet service response as JSON for wallet {}: {}",
                walletId,
                rawBody,
                e,
            )
            return null
        }
    }
}
