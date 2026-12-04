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
package de.fraunhofer.aisec.glue.controllers.api

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import de.fraunhofer.aisec.glue.controllers.Controller
import de.fraunhofer.aisec.glue.events.Event
import de.fraunhofer.aisec.glue.events.EventStream
import io.ktor.http.HttpMethod
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.server.sse.heartbeat
import io.ktor.server.sse.sse
import io.ktor.util.AttributeKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlin.time.Instant

class EventsApiController(
    private val eventStream: EventStream,
    private val objectMapper: ObjectMapper,
) : Controller {
    override fun Route.registerRoutes() {
        route(ApiConstants.API_BASE_PATH) {
            /**
             * Subscribe to events on the current connector. Events are returned as a stream of Server Side Events.
             *
             * Query parameters:
             *  - since [String] When set to a valid ISO 8601 timestamp, all events emitted after it are returned.
             *  - type [String]+ Filter events by their type. Can be repeated to include multiple types.
             *  - action [String]+ Filter events by their action. Can be repeated to include multiple actions.
             *  - source [String]+ Filter events by their source. Can be repeated to include multiple sources.
             *
             * Responses:
             *  - 200 text/event-stream A stream of events. The exact format depends on the event type.
             *  - 400 Invalid timestamp for the `since` query parameter
             *
             * Tag: Events
             */
            route("/events", HttpMethod.Get) {
                // Using the SSE handler returns a 200 response before we can do any validation, so we register a custom
                // plugin before it to do all validation and provide the event stream.
                install(
                    createRouteScopedPlugin("EventsQuery") {
                        onCall { call ->
                            val since =
                                try {
                                    call.request.queryParameters["since"]?.let { Instant.parse(it) }
                                } catch (e: IllegalArgumentException) {
                                    throw BadRequestException("Could not parse value for since", e)
                                }
                            // This assignment might look a bit complicated, but it just selects the filter functions to
                            // apply based on what http parameters are present.
                            val filters =
                                FILTERS.mapNotNull { (name, property) ->
                                    val values = call.request.queryParameters.getAll(name) ?: return@mapNotNull null
                                    { evt: Event -> property(evt) in values }
                                }
                            call.attributes.put(
                                EVENTS,
                                eventStream.events(since).filter { event ->
                                    filters.all { it(event) }
                                },
                            )
                        }
                    },
                )

                sse {
                    // Keeps idle streams open and detects disconnected clients by sending an SSE comment every 30s.
                    heartbeat()
                    call.attributes[EVENTS].collect {
                        // We also insert the event type here as the client will not have access to reflection.
                        val json =
                            objectMapper
                                .valueToTree<ObjectNode>(it)
                                .put("type", it::class.simpleName)
                        send(objectMapper.writeValueAsString(json))
                    }
                }
            }
        }
    }

    companion object {
        private val EVENTS = AttributeKey<Flow<Event>>("EventsQuery")

        private val FILTERS =
            mapOf(
                "type" to { it::class.simpleName },
                "action" to Event::action,
                "source" to Event::source,
            )
    }
}
