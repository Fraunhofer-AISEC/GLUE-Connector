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
import de.fraunhofer.aisec.glue.auth.IssuerTrust
import de.fraunhofer.aisec.glue.auth.dcql.Query

interface VerifierManager {
    /**
     * Returns the current session of a given DID with associated ray information, or creates
     * one if there is none or it expired. Concurrent calls for the same DID, ray, query and
     * issuers share one session. The session only accepts credentials from [issuers].
     */
    suspend fun obtainSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
        issuers: IssuerTrust,
    ): WaltSessionInfo

    /**
     * Forgets the session [sessionId] of a given DID with associated ray information,
     * so that the next challenge creates a new one. Does nothing if the current session
     * is a different one, as it has been replaced in the meantime.
     */
    fun forgetSession(
        did: String,
        ray: ChallengeRay,
        query: Query,
        issuers: IssuerTrust,
        sessionId: String,
    )
}
