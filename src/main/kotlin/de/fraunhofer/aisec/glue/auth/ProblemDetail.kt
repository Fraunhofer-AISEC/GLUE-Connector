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
        type = "required-verifiable-credential-presentation", // TODO: proper type?
        status = HttpStatusCode.Forbidden.value,
        title = "Verifiable credential presentation required",
        detail = "Access to this endpoint requires presenting one or more verifiable credentials",
        instance = instance,
    )

}
