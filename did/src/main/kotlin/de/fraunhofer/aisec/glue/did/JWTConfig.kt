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
package de.fraunhofer.aisec.glue.did

/**
 * Validation limits for the self-signed DID bearer tokens presented by clients.
 */
interface JWTConfig {
    /**
     * Tolerance granted when checking `exp` and `nbf`, to absorb clock drift between peers.
     */
    val clockSkewSeconds: Int

    /**
     * Upper bound on a token's validity window (`exp` - `nbf`), capping how long a client may
     * make its own tokens live.
     */
    val maxTokenDurationSeconds: Int

    /**
     * Hosts that did:web issuers may be resolved from. The document is fetched before the token's
     * signature can be checked, so any other host is rejected; empty disables did:web.
     *
     * An entry is `host` or `host:port`. Host and port must both match: an entry without a port
     * only allows the default HTTPS port (443), so `example.com` does not allow
     * `did:web:example.com%3A8443`, which needs the entry `example.com:8443`.
     */
    val didWebHosts: Set<String>

    data class Static(
        override val clockSkewSeconds: Int = 30,
        override val maxTokenDurationSeconds: Int = 3600,
        override val didWebHosts: Set<String> = emptySet(),
    ) : JWTConfig
}
