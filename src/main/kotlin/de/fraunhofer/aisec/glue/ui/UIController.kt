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

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import de.fraunhofer.aisec.glue.config.ConfigManager
import de.fraunhofer.aisec.glue.config.ConnectorConfig
import de.fraunhofer.aisec.glue.controllers.Controller
import de.fraunhofer.aisec.glue.pipeline.PipelineManager
import de.fraunhofer.aisec.glue.pipeline.atls.AtlsConfig
import de.fraunhofer.aisec.glue.pipeline.docker.DockerBackend
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.network.sockets.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.lang.management.ManagementFactory
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the web UI's state, calculated from the [UIEvent]s passed to [publish], and sends it over a websocket to every
 * client, when it connects and on every change. A client that falls behind only receives the newest state.
 */
class UIController(
    objectMapper: ObjectMapper,
    configManager: ConfigManager,
    private val pipelineManager: PipelineManager,
    private val refreshPeriod: Duration = 5.seconds,
) : Controller {
    private val mapper =
        objectMapper
            .copy()
            .registerModule(JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .setDefaultPropertyInclusion(JsonInclude.Include.NON_NULL)

    private val state = MutableStateFlow(UIState(systemInfo(configManager)))

    init {
        current = this
    }

    fun publish(event: UIEvent) {
        state.update { it.after(event) }
    }

    override fun Route.registerRoutes() {
        application.launch { refreshPipelines() }
        webSocket("/ui/ws") {
            val updates = launch { state.collect { send(mapper.writeValueAsString(it)) } }
            try {
                incoming.consumeEach {}
            } finally {
                updates.cancel()
            }
        }
    }

    private suspend fun refreshPipelines() {
        while (true) {
            delay(refreshPeriod)
            pipelineManager.getPipelines().values.forEach { publish { PipelineUpdated(it.toUI()) } }
        }
    }

    companion object {
        private val LOG = KotlinLogging.logger {}

        @Volatile
        private var current: UIController? = null

        /** Publishes the event that [event] builds on the connector's UI controller, if there is one, without failing the caller. */
        suspend fun publish(event: suspend () -> UIEvent) {
            val controller = current ?: return
            try {
                controller.publish(event())
            } catch (e: Exception) {
                LOG.atWarn {
                    message = "Could not publish a UI event"
                    cause = e
                }
            }
        }
    }
}

private fun systemInfo(configManager: ConfigManager): SystemInfo {
    val connector = configManager.getConfig(::ConnectorConfig)
    val atls = configManager.getConfig(::AtlsConfig)
    return SystemInfo(
        name = "GLUE Connector",
        identity = connector.identity,
        publicUrl = connector.publicUrl.toString(),
        startedAt = Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().startTime),
        edcMode = SystemInfo.EdcMode.valueOf(connector.edcMode.name),
        atls =
            SystemInfo.Atls(
                enabled = atls.enabled,
                cmcAddress =
                    when (val address = atls.cmcAddress) {
                        is UnixSocketAddress -> "unix:${address.path}"
                        is InetSocketAddress -> "tcp://${address.hostname}:${address.port}"
                    },
                caCertPath = atls.caCertPath,
                proxyImage = atls.proxyContainer,
                proxyHash = atls.proxyHash,
            ),
        docker = SystemInfo.Docker(publicHostname = configManager.getConfig(DockerBackend::DockerConfig).publicHostname),
    )
}
