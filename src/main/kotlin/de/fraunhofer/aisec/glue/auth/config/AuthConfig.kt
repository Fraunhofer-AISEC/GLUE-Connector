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

import de.fraunhofer.aisec.glue.did.JWTConfig

/**
 * Root of the authentication configuration.
 */
interface AuthConfig {
    /**
     * This connector's own identity and the audience it expects in incoming tokens.
     */
    val identity: IdentityConfig

    /**
     * Validation limits applied to self-signed DID bearer tokens.
     */
    val jwt: JWTConfig

    /**
     * Addresses and references for the walt.id verifier and wallet services.
     */
    val walt: WaltConfig

    data class Static(
        override val identity: IdentityConfig,
        override val jwt: JWTConfig,
        override val walt: WaltConfig,
    ) : AuthConfig
}
