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
package de.fraunhofer.aisec.glue.auth.client

import de.fraunhofer.aisec.glue.auth.config.WaltConfig
import io.ktor.client.HttpClient

data class ChallengeHandlerConfig(
    var client: HttpClient? = null,
    var walt: WaltConfig? = null,
    /**
     * Maximum number of presentations the wallet makes for a single request. The request is sent
     * again after each presentation; a challenge that remains after the last one is returned as is.
     */
    var maxAttempts: UInt = 1U,
    /**
     * Hosts a challenge may send the wallet to, besides the host that issued the challenge.
     */
    var verifierHosts: Set<String> = emptySet(),
)
