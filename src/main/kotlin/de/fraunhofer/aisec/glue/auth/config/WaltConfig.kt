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

import io.ktor.http.Url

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

    /**
     * [path] below [verifierServer], keeping the base's own path.
     */
    fun verifierUrl(path: String): String = joinUrl(verifierServer, path)

    /**
     * [path] below [walletServer], keeping the base's own path.
     */
    fun walletUrl(path: String): String = joinUrl(walletServer, path)

    data class Static(
        override val verifierServer: String,
        override val verifierUrlHost: String,
        override val verifierUrlPrefix: String,
        override val walletServer: String,
        override val walletId: String,
        override val walletKeyReference: String,
        override val walletDidReference: String,
    ) : WaltConfig {
        init {
            requireHttpUrl("verifierServer", verifierServer)
            requireHttpUrl("walletServer", walletServer)
        }
    }
}

private fun joinUrl(
    base: String,
    path: String,
) = base.trimEnd('/') + "/" + path.trimStart('/')

private fun requireHttpUrl(
    name: String,
    value: String,
) = require(runCatching { Url(value).protocol }.getOrNull()?.name in setOf("http", "https")) {
    "$name must be an http(s) URL, got '$value'"
}
