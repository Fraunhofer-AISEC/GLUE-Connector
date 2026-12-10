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

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.JsonProperty
import de.fraunhofer.aisec.glue.auth.dcql.Query

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
internal data class WaltSessionSetup(
    @param:JsonProperty("flow_type")
    val flowType: String = "cross_device",
    @param:JsonProperty("url_config")
    val urlConfig: URLConfig = URLConfig(),
    @param:JsonProperty("core_flow")
    val coreFlow: CoreFlow? = null,
) {
    data class CoreFlow(
        @param:JsonProperty("dcql_query") val query: Query,
        val policies: WaltPolicies,
    )

    data class URLConfig(
        @param:JsonProperty("url_host")
        val host: String? = null,
        @param:JsonProperty("url_prefix")
        val prefix: String? = null,
    )
}
