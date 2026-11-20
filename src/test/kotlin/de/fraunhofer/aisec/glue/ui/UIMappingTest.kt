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
package de.fraunhofer.aisec.glue.ui

import de.fraunhofer.aisec.glue.NegotiationTest
import kotlin.test.Test
import kotlin.test.assertEquals

class UIMappingTest {
    @Test
    fun `maps a policy with its constraints, pipeline and placeholders`() {
        val policy = NegotiationTest.exampleOffer.toContract().policy
        assertEquals(Policy.Type.Offer, policy.type)
        val (use, distribute) = policy.rules
        val deploy = use.duties.single()
        assertEquals(listOf(Rule.Kind.PERMISSION, Rule.Kind.PERMISSION), policy.rules.map { it.kind })
        assertEquals(listOf("use", "distribute"), policy.rules.map { it.action.label })
        assertEquals(listOf("dateTime lteq 3000-12-21"), use.constraints)
        assertEquals("deployPipeline", deploy.action.label)
        assertEquals(listOf("proxy:latest", "http-echo:latest"), deploy.pipeline?.containers?.map { it.image.substringAfterLast('/') })
        assertEquals(listOf("nextDataReceiverUid", "nextDataReceiverConstraint"), distribute.duties.single().placeholders)
    }
}
