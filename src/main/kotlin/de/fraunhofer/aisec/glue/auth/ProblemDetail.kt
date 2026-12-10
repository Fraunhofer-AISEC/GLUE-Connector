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

import com.fasterxml.jackson.annotation.JsonInclude
import io.ktor.http.HttpStatusCode

/**
 * Problem detail response following RFC 9457.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
open class ProblemDetail(
    val type: String = "about:blank",
    val status: Int,
    val title: String,
    val detail: String? = null,
    val instance: String? = null,
) {
    class RequiredPresentation(
        instance: String,
        val endpoint: String,
        val authorizationRequestUrl: String,
    ) : ProblemDetail(
            type = TYPE,
            status = HttpStatusCode.Forbidden.value,
            title = "Verifiable credential presentation required",
            detail = "Access to this endpoint requires presenting one or more verifiable credentials",
            instance = instance,
        ) {
        companion object {
            const val TYPE = "required-verifiable-credential-presentation" // TODO: proper type?
        }
    }
}
