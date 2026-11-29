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
package de.fraunhofer.aisec.glue.auth.dcql

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.JsonNode

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
data class CredentialQuery(
    val id: String,
    val format: CredentialFormat,
    val meta: JsonNode?,
    val multiple: Boolean = false,
    @param:JsonProperty("trusted_authorities")
    val trustedAuthorities: List<TrustedAuthoritiesQuery>? = null,
    @param:JsonProperty("require_cryptographic_holder_binding")
    val requireCryptographicHolderBinding: Boolean = true,
    @param:JsonProperty("claims")
    val claims: List<ClaimsQuery>? = null,
    @param:JsonProperty("claim_sets")
    val sets: List<List<String>>? = null,
)
