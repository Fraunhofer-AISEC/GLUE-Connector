package de.fraunhofer.aisec.glue.auth.config

import com.nimbusds.jose.jwk.JWK

/**
 * The identity this connector authenticates as, and the one it expects to be addressed by.
 */
interface IdentityConfig {

    /**
     * Public URL of this connector. Incoming bearer tokens must carry it verbatim as `aud`; the
     * comparison is an exact string match, so a trailing slash is significant.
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
    ) : IdentityConfig

}
