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

import com.fasterxml.jackson.annotation.JsonEnumDefaultValue
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.JsonNode
import de.fraunhofer.aisec.glue.auth.dcql.Query
import java.time.Instant

@JsonIgnoreProperties(ignoreUnknown = true)
data class WaltSessionInfo(
    val id: String,
    val setup: WaltVerifierSetup? = null,
    val creationDate: String?,
    val expirationDate: String?,
    val retentionDate: String?,
    val status: Status = Status.UNKNOWN,
    val attempted: Boolean = false,
    val reattemptable: Boolean = true,
    val authorizationRequest: WaltAuthorizationRequest? = null,
    val authorizationRequestUrl: String? = null,
    val bootstrapAuthorizationRequestUrl: String? = null,
    val fullAuthorizationRequestUrl: String? = null,
    val requestMode: RequestMode? = null,
    @JsonProperty("presented_credentials")
    val presentedCredentials: Map<String, List<WaltPresentedCredential>> = emptyMap(),
    val policies: WaltPolicies? = null,
    // val policies: List<WaltPolicyResult> = emptyList(), FIXME
    // TODO: https://github.com/walt-id/waltid-identity/blob/33f4366070888c730131f9441e05533a89f28e6f/waltid-libraries/protocols/waltid-openid4vp-verifier/src/commonMain/kotlin/id/walt/verifier2/data/Verification2Session.kt
) {
    val properAuthorizationRequestUrl: String?
        get() = authorizationRequestUrl ?: bootstrapAuthorizationRequestUrl ?: fullAuthorizationRequestUrl

    val isExpired: Boolean
        get() = status == Status.EXPIRED || (!isVerified && expirationDate?.let { Instant.parse(it) < Instant.now() } == true)

    val isVerified: Boolean
        get() = status == Status.SUCCESSFUL

    enum class Status {
        UNKNOWN,
        ACTIVE,
        UNUSED,
        IN_USE,
        VALIDATING_RECEIVED_REQUEST,
        PROCESSING_FLOW,
        EXPIRED,
        SUCCESSFUL,
        FAILED,

        @JsonEnumDefaultValue UNRECOGNIZED,
    }

    enum class RequestMode {
        URL_ENCODED,
        URL_ENCODED_SIGNED,
        REQUEST_URI,
        REQUEST_URI_SIGNED,
        DC_API,

        @JsonEnumDefaultValue UNRECOGNIZED,
    }
}

/**
 * Policies of a session. Each credential policy is either a name or an object naming it as `policy`.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class WaltPolicies(
    @param:JsonProperty("vc_policies") val credentialPolicies: List<JsonNode>? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class WaltVerifierSetup(
    val id: String? = null,
    val name: String? = null,
    @param:JsonProperty("keyId") val keyId: String? = null,
    @param:JsonProperty("did") val did: String? = null,
    @param:JsonProperty("clientIdScheme") val clientIdScheme: String? = null,
    @param:JsonProperty("x5c") val x5c: List<String>? = null,
    @param:JsonProperty("successRedirectUri") val successRedirectUri: String? = null,
    @param:JsonProperty("errorRedirectUri") val errorRedirectUri: String? = null,
    @param:JsonProperty("statusCallbackUri") val statusCallbackUri: String? = null,
    @param:JsonProperty("statusCallbackApiKey") val statusCallbackApiKey: String? = null,
    @param:JsonProperty("additionalConfig") val additionalConfig: JsonNode? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class WaltAuthorizationRequest(
    @param:JsonProperty("response_type") val responseType: String? = null,
    @param:JsonProperty("client_id") val clientId: String? = null,
    @param:JsonProperty("client_id_scheme") val clientIdScheme: String? = null,
    @param:JsonProperty("response_mode") val responseMode: String? = null,
    @param:JsonProperty("redirect_uri") val redirectUri: String? = null,
    @param:JsonProperty("response_uri") val responseUri: String? = null,
    @param:JsonProperty("request_uri") val requestUri: String? = null,
    @param:JsonProperty("request_uri_method") val requestUriMethod: String? = null,
    @param:JsonProperty("nonce") val nonce: String? = null,
    @param:JsonProperty("state") val state: String? = null,
    @param:JsonProperty("dcql_query") val dcqlQuery: Query? = null,
    @param:JsonProperty("client_metadata") val clientMetadata: JsonNode? = null,
    @param:JsonProperty("transaction_data") val transactionData: List<String>? = null,
)

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class WaltPolicyResult(
    val policy: String,
    @param:JsonProperty("credentialId") val credentialId: String? = null,
    @param:JsonProperty("dcqlId") val dcqlId: String? = null,
    val success: Boolean,
    val message: String? = null,
    val error: String? = null,
    @param:JsonProperty("result") val result: JsonNode? = null,
)
