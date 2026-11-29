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
package de.fraunhofer.aisec.glue.auth.waltid

import de.fraunhofer.aisec.glue.auth.ChallengeRay
import de.fraunhofer.aisec.glue.auth.dcql.Query

interface VerifierManager {
    /**
     * Creates a new verification session for the given DID and ray information.
     * If there is a pending session for the same DID and ray, it is invalidated.
     */
    suspend fun createSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
    ): WaltSessionInfo

    /**
     * Fetches the current session of a given DID with associated ray information.
     */
    suspend fun fetchSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
    ): WaltSessionInfo?

    /**
     * Forgets the current session of a given DID with associated ray information,
     * so that the next challenge creates a new one.
     */
    fun forgetSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
    )
}
