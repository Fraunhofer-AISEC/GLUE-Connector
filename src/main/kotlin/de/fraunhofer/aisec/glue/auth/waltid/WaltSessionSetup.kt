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
    )

    data class URLConfig(
        @param:JsonProperty("url_host")
        val host: String? = null,
        @param:JsonProperty("url_prefix")
        val prefix: String? = null,
    )

}