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

data class ContractChallengeRay(
    val contractId: String,
) : ChallengeRay
