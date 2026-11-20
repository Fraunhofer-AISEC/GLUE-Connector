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

import com.fasterxml.jackson.databind.JsonNode
import de.fraunhofer.aisec.glue.NegotiationTest
import de.fraunhofer.aisec.glue.config.ConfigManager
import de.fraunhofer.aisec.glue.pipeline.ContainerInfo
import de.fraunhofer.aisec.glue.pipeline.ContainerPipeline
import de.fraunhofer.aisec.glue.pipeline.PipelineManager
import de.fraunhofer.iosb.odrl.parser.OdrlParser
import io.ktor.client.plugins.websocket.*
import io.ktor.server.config.*
import io.ktor.server.testing.*
import io.ktor.websocket.*
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.lang.management.ManagementFactory
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import io.ktor.client.plugins.websocket.WebSockets as ClientWebSockets
import io.ktor.server.websocket.WebSockets as ServerWebSockets

class UIControllerTest {
    private val objectMapper = OdrlParser().mapper
    private val config = ConfigManager(MapApplicationConfig("connector.identity" to "https://connector.test"))
    private val pipelineManager = mockk<PipelineManager> { coEvery { getPipelines() } returns emptyMap() }
    private val policy = Policy(uid = "policy", type = Policy.Type.Agreement, rules = emptyList(), raw = emptyMap<String, Any>())
    private val negotiation =
        Negotiation(
            id = "negotiation",
            role = Role.CONSUMER,
            peerUrl = "http://peer",
            peerPid = "peer-negotiation",
            callbackUrl = "http://connector.test/callback",
            state = Negotiation.State.REQUESTED,
            startedAt = Instant.now(),
            policy = policy,
        )
    private val contract = Contract(id = "contract", policy = policy)
    private val pipeline =
        Pipeline(
            id = "pipeline",
            contractId = contract.id,
            targetId = "target",
            backend = "Docker",
            containers =
                listOf(
                    Container(name = "workload", ipAddresses = emptyList(), ports = emptyList(), status = Container.Status.STARTED),
                ),
            parameters = emptyList(),
            followUpContracts = emptyList(),
            remotePipelineIds = emptyList(),
        )
    private val remotePipeline =
        RemotePipeline(
            id = "remote-pipeline",
            remoteId = "remote-pipeline",
            peer = "http://peer",
            contractId = contract.id,
            targetId = "target",
            action = "use",
            ports = emptyList(),
        )

    private fun withUI(test: suspend ApplicationTestBuilder.(UIController) -> Unit) =
        testApplication {
            val controller = UIController(objectMapper, config, pipelineManager, 10.milliseconds)
            install(ServerWebSockets)
            routing { with(controller) { registerRoutes() } }
            test(controller)
        }

    private fun ApplicationTestBuilder.client() = createClient { install(ClientWebSockets) }

    private suspend fun DefaultClientWebSocketSession.receiveState(): JsonNode =
        objectMapper.readTree((incoming.receive() as Frame.Text).readText())

    private suspend fun DefaultClientWebSocketSession.awaitState(condition: (JsonNode) -> Boolean): JsonNode {
        var state: JsonNode
        do state = receiveState() while (!condition(state))
        return state
    }

    private fun <T : UIEntity> assertAppliesEvents(
        first: T,
        second: T,
        changed: T,
        list: (UIState) -> List<T>,
        created: (T) -> UIEvent,
        updated: (T) -> UIEvent,
        removed: (String) -> UIEvent,
    ) {
        val filled = UIState(mockk()).after(created(first)).after(created(second))
        assertEquals(listOf(second, first), list(filled))
        assertEquals(listOf(second, changed), list(filled.after(updated(changed))))
        val emptied = filled.after(removed(first.id))
        assertEquals(listOf(second), list(emptied))
        assertEquals(listOf(second), list(emptied.after(updated(changed))))
    }

    @Test
    fun `applies every event, adding new entities first and not bringing removed ones back`() {
        assertAppliesEvents(
            negotiation,
            negotiation.copy(id = "second"),
            negotiation.copy(state = Negotiation.State.FINALIZED),
            UIState::negotiations,
            ::NegotiationCreated,
            ::NegotiationUpdated,
            ::NegotiationRemoved,
        )
        assertAppliesEvents(
            contract,
            contract.copy(id = "second"),
            contract.copy(policy = policy.copy(uid = "changed")),
            UIState::contracts,
            ::ContractCreated,
            ::ContractUpdated,
            ::ContractRemoved,
        )
        assertAppliesEvents(
            pipeline,
            pipeline.copy(id = "second"),
            pipeline.copy(backend = "changed"),
            UIState::pipelines,
            ::PipelineCreated,
            ::PipelineUpdated,
            ::PipelineRemoved,
        )
        assertAppliesEvents(
            remotePipeline,
            remotePipeline.copy(id = "second"),
            remotePipeline.copy(action = "changed"),
            UIState::remotePipelines,
            ::RemotePipelineCreated,
            ::RemotePipelineUpdated,
            ::RemotePipelineRemoved,
        )
    }

    @Test
    fun `sends the system info and no entities on connecting`() =
        withUI {
            client().webSocket("/ui/ws") {
                val state = receiveState()
                assertEquals("GLUE Connector", state["system"]["name"].asText())
                assertEquals("https://connector.test", state["system"]["identity"].asText())
                assertEquals("unix:/run/cmcd.sock", state["system"]["atls"]["cmcAddress"].asText())
                val startedAt = Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().startTime)
                assertEquals(startedAt, Instant.parse(state["system"]["startedAt"].asText()))
                assertEquals(0, state["negotiations"].size())
            }
        }

    @Test
    fun `sends the current state to a UI that connects later`() =
        withUI { controller ->
            controller.publish(NegotiationCreated(negotiation))
            client().webSocket("/ui/ws") {
                assertEquals(negotiation.id, receiveState()["negotiations"][0]["id"].asText())
            }
        }

    @Test
    fun `sends every change to every connected UI`() =
        withUI { controller ->
            client().webSocket("/ui/ws") {
                val first = this
                receiveState()
                client().webSocket("/ui/ws") {
                    receiveState()
                    controller.publish(PipelineCreated(pipeline))
                    assertEquals(pipeline.id, receiveState()["pipelines"][0]["id"].asText())
                    assertEquals(pipeline.id, first.receiveState()["pipelines"][0]["id"].asText())
                }
            }
        }

    @Test
    fun `serializes real policies`() =
        withUI { controller ->
            controller.publish(ContractCreated(NegotiationTest.exampleAgreement.toContract()))
            client().webSocket("/ui/ws") {
                val policy = receiveState()["contracts"][0]["policy"]
                assertEquals("Agreement", policy["type"].asText())
                assertEquals(NegotiationTest.exampleAgreement.uid.toString(), policy["raw"]["uid"].asText())
            }
        }

    @Test
    fun `ignores what clients send and keeps the connection open`() =
        withUI { controller ->
            client().webSocket("/ui/ws") {
                receiveState()
                send("not json")
                controller.publish(ContractCreated(contract))
                assertEquals(contract.id, receiveState()["contracts"][0]["id"].asText())
            }
        }

    @Test
    fun `publishing never waits for a UI that reads nothing, and the newest state still arrives`() =
        withUI { controller ->
            client().webSocket("/ui/ws") {
                receiveState()
                controller.publish(ContractCreated(contract))
                repeat(10_000) {
                    controller.publish(ContractUpdated(contract.copy(policy = policy.copy(uid = "policy-$it"))))
                }
                awaitState { it["contracts"][0]?.get("policy")?.get("uid")?.asText() == "policy-9999" }
            }
        }

    @Test
    fun `refreshes the pipelines it knows`() =
        withUI { controller ->
            val running =
                listOf("pipeline", "unknown").associateWith { id ->
                    mockk<ContainerPipeline> {
                        every { name } returns id
                        every { contractId } returns contract.id
                        every { targetId } returns "target"
                        every { placeholderValues } returns mutableMapOf()
                        coEvery { getContainerInfo() } returns
                            listOf(ContainerInfo("workload", emptyList(), emptyList(), ContainerInfo.ContainerStatus.DOWN))
                        coEvery { contracts() } returns emptyMap()
                        coEvery { remotePipelines() } returns emptySet()
                    }
                }
            coEvery { pipelineManager.getPipelines() } returns running
            controller.publish(PipelineCreated(pipeline))
            client().webSocket("/ui/ws") {
                val state = awaitState { it["pipelines"][0]["containers"][0]["status"].asText() == "DOWN" }
                assertEquals(1, state["pipelines"].size())
            }
        }
}
