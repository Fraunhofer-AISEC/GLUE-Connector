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

import de.fraunhofer.aisec.glue.auth.config.AuthConfig
import de.fraunhofer.aisec.glue.auth.config.IdentityConfig
import de.fraunhofer.aisec.glue.auth.config.WaltConfig
import de.fraunhofer.aisec.glue.did.DIDFactory
import de.fraunhofer.aisec.glue.did.JWTConfig

object TestConfig {
    /**
     * The issuer of ./auth-integration-test/config/issuer2/issuer2-profiles.conf
     */
    val issuers =
        IssuerTrust.DIDs(
            setOf(
                "did:jwk:eyJrdHkiOiJFQyIsImNydiI6IlAtMjU2IiwieCI6IkcwUklOQmlGLW9RVUQzZDVER25lZ1F1WGVuSTI5SkRhTUdvTXZpb0tSQk0iLCJ5" +
                    "IjoiZWQzZUZHczJwRXRycDd2QVo3QkxjYnJVdHBLa1lXQVQySlBVUUs0bE40RSJ9",
            ),
        )

    fun createID() = DIDFactory.generate()

    fun createConfig(
        audience: String = "http://localhost:8080/",
        walt: WaltConfig = createWaltConfig(),
    ): AuthConfig {
        val id = createID()
        return AuthConfig.Static(
            identity =
                IdentityConfig.Static(
                    audience = audience,
                    did = id.did,
                    key = id.jwk,
                ),
            jwt =
                JWTConfig.Static(
                    clockSkewSeconds = 30,
                    maxTokenDurationSeconds = 3600,
                ),
            walt = walt,
        )
    }

    fun createWaltConfig(
        verifierUrlPrefix: String = "http://verifier2:7004/verification-session",
        walletId: String = "",
        walletKeyReference: String = "",
    ) = WaltConfig.Static(
        verifierServer = "http://localhost:7004", // expected server, see ./auth-integration-test/
        verifierUrlHost = "openid4vp://authorize",
        verifierUrlPrefix = verifierUrlPrefix,
        walletServer = "http://localhost:7006", // expected server, see ./auth-integration-test/
        walletId = walletId,
        walletKeyReference = walletKeyReference,
        walletDidReference = "",
    )
}
