package de.fraunhofer.aisec.glue.auth.dcql

import com.fasterxml.jackson.annotation.JsonProperty

enum class CredentialFormat(vararg val id: String) {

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
