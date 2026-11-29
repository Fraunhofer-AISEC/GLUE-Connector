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
package de.fraunhofer.aisec.glue.auth.dcql

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory

@DslMarker
annotation class DigitalCredentialsQueryLanguageDSL

fun query(block: QueryBuilder.() -> Unit): Query = QueryBuilder().apply(block).build()

@DigitalCredentialsQueryLanguageDSL
class QueryBuilder internal constructor() {
    private val credentials = mutableListOf<CredentialQuery>()
    private val sets = mutableListOf<CredentialSetQuery>()

    fun sdJWT(
        id: String,
        vararg vct: String,
        block: SdJwtVcCredentialBuilder.() -> Unit = {},
    ) {
        require(vct.isNotEmpty()) { "sdJwtVcCredential '$id' requires at least one vct value" }
        credentials += SdJwtVcCredentialBuilder(id, vct.toList()).apply(block).build()
    }

    fun mdoc(
        id: String,
        doctype: String,
        block: MdocCredentialBuilder.() -> Unit = {},
    ) {
        credentials += MdocCredentialBuilder(id, doctype).apply(block).build()
    }

    fun w3cJWT(
        id: String,
        types: List<String>,
        vararg alternativeTypes: List<String>,
        block: W3cCredentialBuilder.() -> Unit = {},
    ) {
        require(types.isNotEmpty()) { "w3cCredential '$id' requires at least one type" }
        credentials += W3cCredentialBuilder(id, CredentialFormat.JWT_VC_JSON, listOf(types) + alternativeTypes).apply(block).build()
    }

    fun w3cLDP(
        id: String,
        types: List<String>,
        vararg alternativeTypes: List<String>,
        block: W3cCredentialBuilder.() -> Unit = {},
    ) {
        require(types.isNotEmpty()) { "w3cCredential '$id' requires at least one type" }
        credentials += W3cCredentialBuilder(id, CredentialFormat.LDP_VC, listOf(types) + alternativeTypes).apply(block).build()
    }

    fun credential(
        id: String,
        format: CredentialFormat,
        meta: JsonNode? = null,
        block: RawCredentialBuilder.() -> Unit = {},
    ) {
        credentials += RawCredentialBuilder(id, format, meta).apply(block).build()
    }

    fun set(block: CredentialSetBuilder.() -> Unit) {
        sets += CredentialSetBuilder().apply(block).build()
    }

    internal fun build(): Query {
        require(credentials.isNotEmpty()) { "DCQL query requires at least one credential query" }

        val ids = credentials.map { it.id }
        val duplicates =
            ids
                .groupingBy { it }
                .eachCount()
                .filterValues { it > 1 }
                .keys
        require(duplicates.isEmpty()) { "duplicate credential ids in DCQL query: $duplicates" }

        sets.forEach { set ->
            set.options.forEach { option ->
                val unknown = option.filterNot { it in ids }
                require(unknown.isEmpty()) { "credential_sets option references unknown credential id(s): $unknown" }
            }
        }

        return Query(credentials = credentials.toList(), sets = sets.takeIf { it.isNotEmpty() })
    }
}

@DigitalCredentialsQueryLanguageDSL
sealed class CredentialQueryBuilder(
    protected val id: String,
    protected val format: CredentialFormat,
) {
    protected val claims = mutableListOf<ClaimsQuery>()
    protected val claimSets = mutableListOf<List<String>>()
    protected val trustedAuthorities = mutableListOf<TrustedAuthoritiesQuery>()

    var multiple: Boolean = false
    var requireCryptographicHolderBinding: Boolean = true

    fun authority(
        type: TrustedAuthorityType,
        vararg values: String,
    ) {
        require(values.isNotEmpty()) { "trustedAuthority requires at least one value" }
        trustedAuthorities += TrustedAuthoritiesQuery(type, values.toList())
    }

    fun claimSet(vararg claimIds: String) {
        require(claimIds.isNotEmpty()) { "claimSet requires at least one claim id" }
        claimSets += claimIds.toList()
    }

    protected abstract fun meta(): JsonNode?

    internal fun build(): CredentialQuery {
        if (claimSets.isNotEmpty()) {
            val declaredIds = claims.mapNotNull { it.id }.toSet()
            claimSets.flatten().distinct().forEach { referenced ->
                require(referenced in declaredIds) {
                    "claimSet in credential '$id' references claim id '$referenced', " +
                        "which was never declared with claim(..., id = \"$referenced\")"
                }
            }
        }
        return CredentialQuery(
            id = id,
            format = format,
            meta = meta(),
            claims = claims.takeIf { it.isNotEmpty() },
            sets = claimSets.takeIf { it.isNotEmpty() },
            multiple = multiple,
            trustedAuthorities = trustedAuthorities.takeIf { it.isNotEmpty() },
            requireCryptographicHolderBinding = requireCryptographicHolderBinding,
        )
    }
}

@DigitalCredentialsQueryLanguageDSL
class SdJwtVcCredentialBuilder(
    id: String,
    private val vctValues: List<String>,
) : CredentialQueryBuilder(id, CredentialFormat.DC_SD_JWT) {
    fun claim(
        vararg path: String,
        id: String? = null,
        values: List<Any>? = null,
    ) {
        claims +=
            ClaimsQuery(
                id = id,
                path = path.map { jsonText(it) },
                values = values?.map { jsonValue(it) },
            )
    }

    override fun meta(): JsonNode =
        JsonNodeFactory.instance.objectNode().apply {
            putArray("vct_values").apply { vctValues.forEach(::add) }
        }
}

@DigitalCredentialsQueryLanguageDSL
class MdocCredentialBuilder(
    id: String,
    private val doctype: String,
) : CredentialQueryBuilder(id, CredentialFormat.MSO_MDOC) {
    fun claim(
        namespace: String,
        elementIdentifier: String,
        id: String? = null,
        intentToRetain: Boolean? = null,
        values: List<Any>? = null,
    ) {
        claims +=
            ClaimsQuery(
                id = id,
                path = listOf(jsonText(namespace), jsonText(elementIdentifier)),
                values = values?.map { jsonValue(it) },
                intentToRetain = intentToRetain,
            )
    }

    override fun meta(): JsonNode =
        JsonNodeFactory.instance
            .objectNode()
            .put("doctype_value", doctype)
}

@DigitalCredentialsQueryLanguageDSL
class W3cCredentialBuilder(
    id: String,
    format: CredentialFormat,
    private val typeValues: List<List<String>>,
) : CredentialQueryBuilder(id, format) {
    fun claim(
        vararg path: String,
        id: String? = null,
        values: List<Any>? = null,
    ) {
        claims +=
            ClaimsQuery(
                id = id,
                path = path.map { jsonText(it) },
                values = values?.map { jsonValue(it) },
            )
    }

    override fun meta(): JsonNode =
        JsonNodeFactory.instance.objectNode().apply {
            putArray("type_values").apply {
                typeValues.forEach { types -> addArray().apply { types.forEach(::add) } }
            }
        }
}

@DigitalCredentialsQueryLanguageDSL
class RawCredentialBuilder(
    id: String,
    format: CredentialFormat,
    private val rawMeta: JsonNode?,
) : CredentialQueryBuilder(id, format) {
    fun claim(
        vararg path: Any?,
        id: String? = null,
        values: List<Any>? = null,
    ) {
        claims +=
            ClaimsQuery(
                id = id,
                path = path.map { jsonPathSegment(it) },
                values = values?.map { jsonValue(it) },
            )
    }

    override fun meta(): JsonNode? = rawMeta
}

@DigitalCredentialsQueryLanguageDSL
class CredentialSetBuilder internal constructor() {
    private val optionSets = mutableListOf<List<String>>()

    var required: Boolean = true
    var purpose: String? = null

    fun options(vararg credentialIds: String) {
        require(credentialIds.isNotEmpty()) { "credentialSet options() requires at least one credential id" }
        optionSets += credentialIds.toList()
    }

    internal fun build(): CredentialSetQuery {
        require(optionSets.isNotEmpty()) { "credentialSet requires at least one options(...) entry" }
        return CredentialSetQuery(
            options = optionSets.toList(),
            required = required,
        )
    }
}

private fun jsonText(value: String): JsonNode = JsonNodeFactory.instance.textNode(value)

private fun jsonPathSegment(value: Any?): JsonNode =
    when (value) {
        null -> JsonNodeFactory.instance.nullNode()

        is String -> JsonNodeFactory.instance.textNode(value)

        is Int -> JsonNodeFactory.instance.numberNode(value)

        else -> throw IllegalArgumentException(
            "DCQL claim path segments must be String, Int, or null (wildcard) — got ${value::class}",
        )
    }

private fun jsonValue(value: Any): JsonNode =
    when (value) {
        is String -> JsonNodeFactory.instance.textNode(value)
        is Int -> JsonNodeFactory.instance.numberNode(value)
        is Long -> JsonNodeFactory.instance.numberNode(value)
        is Double -> JsonNodeFactory.instance.numberNode(value)
        is Boolean -> JsonNodeFactory.instance.booleanNode(value)
        else -> throw IllegalArgumentException("Unsupported DCQL claim value type: ${value::class}")
    }
