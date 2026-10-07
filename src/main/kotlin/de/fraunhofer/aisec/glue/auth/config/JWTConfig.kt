package de.fraunhofer.aisec.glue.auth.config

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

    data class Static(
        override val clockSkewSeconds: Int = 30,
        override val maxTokenDurationSeconds: Int = 3600,
    ) : JWTConfig

}
