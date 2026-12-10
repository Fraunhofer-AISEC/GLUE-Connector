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

/**
 * Issuers a challenge accepts credentials from. The verifier only checks that a credential is
 * signed by the key the credential itself names, so without this restriction anyone could issue
 * the requested credential to themselves.
 */
sealed interface IssuerTrust {
    /**
     * Accepts credentials issued by one of these DIDs. Other issuer identifiers cannot be pinned
     * this way, because the verifier would take their key from the credential's own `x5c` chain.
     */
    data class DIDs(
        val dids: Set<String>,
    ) : IssuerTrust {
        init {
            require(dids.isNotEmpty() && dids.all { it.startsWith("did:") }) { "Trusted issuers must be a non-empty set of DIDs" }
        }
    }

    /**
     * Accepts credentials whose signing certificate is one of these certificates or chains to one
     * of them. Certificates are given as PEM or base64-encoded DER.
     */
    data class X509(
        val roots: List<String>,
    ) : IssuerTrust {
        init {
            require(roots.isNotEmpty()) { "At least one trusted certificate is required" }
        }
    }
}
