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

import com.fasterxml.jackson.annotation.JsonProperty

enum class CredentialFormat(
    vararg val id: String,
) {
    @JsonProperty("jwt_vc_json")
    JWT_VC_JSON("jwt_vc_json"),

    @JsonProperty("ldp_vc")
    LDP_VC("ldp_vc"),

    @JsonProperty("mso_mdoc")
    MSO_MDOC("mso_mdoc"),

    @JsonProperty("dc+sd-jwt")
    DC_SD_JWT("dc+sd-jwt", "vc-sd_jwt"),

    @JsonProperty("ac_vp")
    AC_VP("ac_vp"),
}
