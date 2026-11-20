package de.fraunhofer.aisec.glue.auth.waltid

import de.fraunhofer.aisec.glue.auth.ChallengeRay
import de.fraunhofer.aisec.glue.auth.dcql.Query

interface VerifierManager {

    /**
     * Creates a new verification session for the given DID and ray information.
     * If there is a pending session for the same DID and ray, it is invalidated.
     */
    suspend fun createSession(did: String, ray: ChallengeRay, query: Query): WaltSessionInfo

    /**
     * Fetches the current session of a given DID with associated ray information.
     */
    suspend fun fetchSession(did: String, ray: ChallengeRay, query: Query): WaltSessionInfo?

    /**
     * Forgets the current session of a given DID with associated ray information,
     * so that the next challenge creates a new one.
     */
    fun forgetSession(did: String, ray: ChallengeRay, query: Query)

}
