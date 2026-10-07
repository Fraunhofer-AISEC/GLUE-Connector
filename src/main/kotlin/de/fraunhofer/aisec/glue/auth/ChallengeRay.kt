package de.fraunhofer.aisec.glue.auth

/**
 * Used to link a DCQL challenge to a client after repeated requests,
 * while differntiating the entity that is protected by the challenge (e.g. a contract).
 *
 * Implementations should generally be implemented as a data class,
 * or provide a proper equals and hashCode implementation,
 * as they are used to identify the challenge in the cache.
 */
interface ChallengeRay

data class ContractChallengeRay(val contractId: String) : ChallengeRay
