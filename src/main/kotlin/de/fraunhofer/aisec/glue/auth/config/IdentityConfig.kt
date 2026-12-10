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
package de.fraunhofer.aisec.glue.auth.config

import com.nimbusds.jose.jwk.JWK

/**
 * The identity this connector authenticates as, and the one it expects to be addressed by.
 */
interface IdentityConfig {
    /**
     * Public URL of this connector. Incoming bearer tokens must carry it verbatim as `aud`; the
     * comparison is an exact string match, so a trailing slash is significant. Must not be blank;
     * installing authentication fails otherwise.
     */
    val audience: String

    /**
     * This connector's own DID, used when it authenticates as a client towards other connectors.
     */
    val did: String

    /**
     * Private key belonging to [did], used to sign the tokens this connector issues.
     */
    val key: JWK

    data class Static(
        override val audience: String,
        override val did: String,
        override val key: JWK,
    ) : IdentityConfig {
        // Leaves out the private key.
        override fun toString() = "Static(audience=$audience, did=$did)"
    }
}
