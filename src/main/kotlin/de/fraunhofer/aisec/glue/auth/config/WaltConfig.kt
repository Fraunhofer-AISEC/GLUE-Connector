package de.fraunhofer.aisec.glue.auth.config

/**
 * Addresses and references for the walt.id services backing the OpenID4VP flow.
 */
interface WaltConfig {

    /**
     * Base URL of the verifier API, as reachable from this connector.
     */
    val verifierServer: String

    /**
     * Scheme wallets are addressed by in authorization request URLs, e.g. `openid4vp://authorize`.
     */
    val verifierUrlHost: String

    /**
     * Base URL wallets are pointed at to fetch and answer a request; must be reachable from the wallet.
     */
    val verifierUrlPrefix: String

    /**
     * Base URL of the wallet API used to present credentials, as reachable from this connector.
     */
    val walletServer: String

    /**
     * Identifier of the wallet holding the credentials to present.
     */
    val walletId: String

    /**
     * Key within that wallet used to sign presentations.
     */
    val walletKeyReference: String

    /**
     * DID within that wallet to present as; an empty value selects the wallet's default.
     */
    val walletDidReference: String

    data class Static(
        override val verifierServer: String,
        override val verifierUrlHost: String,
        override val verifierUrlPrefix: String,

        override val walletServer: String,
        override val walletId: String,
        override val walletKeyReference: String,
        override val walletDidReference: String,
    ) : WaltConfig

}
