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

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.databind.JsonNode

@JsonIgnoreProperties(ignoreUnknown = true)
data class WaltPresentedCredential(
    val format: String? = null,
    val issuer: String? = null,
    val credentialData: JsonNode? = null,
    val originalCredentialData: JsonNode? = null,
    val disclosures: List<WaltDisclosure> = emptyList(),
) {
    val claims: Map<String, JsonNode>
        get() =
            credentialData
                ?.properties()
                ?.filterNot { it.key in RESERVED }
                ?.associate { it.key to it.value }
                ?: emptyMap()

    /**
     * The key from `cnf.jwk` (RFC 7800), which the verifier proved the holder controls, if present.
     */
    val holderJwk: JsonNode?
        get() =
            listOfNotNull(credentialData, originalCredentialData)
                .map { it.at("/cnf/jwk") }
                .firstOrNull { it.isObject }

    /**
     * DID the credential is bound to: the DID of `cnf.kid`, else the credential subject.
     * Does not consider [holderJwk].
     */
    val holder: String?
        get() =
            HOLDER_POINTERS
                .flatMap { pointer -> listOfNotNull(credentialData, originalCredentialData).map { it.at(pointer) } }
                .firstNotNullOfOrNull { it.textValue() }
                ?.substringBefore('#')

    private companion object {
        val HOLDER_POINTERS = listOf("/cnf/kid", "/credentialSubject/id", "/vc/credentialSubject/id", "/sub")

        val RESERVED = setOf("_sd", "_sd_alg", "cnf", "iss", "iat", "nbf", "exp", "vct", "id")
    }
}
