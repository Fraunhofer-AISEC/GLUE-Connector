package de.fraunhofer.aisec.glue.auth.waltid

import com.fasterxml.jackson.databind.JsonNode
import java.util.UUID

interface WalletManager {

    val walletId: UUID
    suspend fun resolveRequest(request: PresentCredentialRequest): JsonNode?

}
