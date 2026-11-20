package de.fraunhofer.aisec.glue.ui

import de.fraunhofer.iosb.odrl.OdrlOffer
import de.fraunhofer.iosb.odrl.parser.OdrlParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class UIMappingTest {
    @Test
    fun `maps a policy with its constraints, pipeline and placeholders`() {
        val offer = OdrlParser().mapper.readValue(File("test-containers/example-policy.json"), OdrlOffer::class.java)
        val policy = offer.toContract().policy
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
