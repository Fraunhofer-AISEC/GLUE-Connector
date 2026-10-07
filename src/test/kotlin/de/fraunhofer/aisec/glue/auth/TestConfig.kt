package de.fraunhofer.aisec.glue.auth

import de.fraunhofer.aisec.glue.auth.config.AuthConfig
import de.fraunhofer.aisec.glue.auth.config.IdentityConfig
import de.fraunhofer.aisec.glue.auth.config.JWTConfig
import de.fraunhofer.aisec.glue.auth.config.WaltConfig
import de.fraunhofer.aisec.glue.auth.did.DIDFactory

object TestConfig {

    fun createID() = DIDFactory.generate()

    fun createConfig(): AuthConfig {
        val id = createID()
        return AuthConfig.Static(
            identity = IdentityConfig.Static(
                audience = "http://localhost:8080/",
                did = id.did,
                key = id.jwk,
            ),
            jwt = JWTConfig.Static(
                clockSkewSeconds = 30,
                maxTokenDurationSeconds = 3600,
            ),
            walt = WaltConfig.Static(
                verifierServer = "http://localhost:7004", // expected server, see ./auth-integration-test/
                verifierUrlHost = "openid4vp://authorize",
                verifierUrlPrefix = "http://verifier2:7004/verification-session",
                walletServer = "http://localhost:7006", // expected server, see ./auth-integration-test/
                walletId = System.getenv("WALLET_ID") ?: "",
                walletKeyReference = System.getenv("KEY_ID") ?: "",
                walletDidReference = "",
            ),
        )
    }

}