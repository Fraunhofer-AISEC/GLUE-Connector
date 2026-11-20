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
