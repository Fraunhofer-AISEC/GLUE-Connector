package de.fraunhofer.aisec.glue.auth.dcql

import com.fasterxml.jackson.annotation.JsonProperty

enum class TrustedAuthorityType {

    @JsonProperty("aki")
    AKI,

    @JsonProperty("etsi_tl")
    ETSI_TL,

    @JsonProperty("openid_federation")
    OPENID_FEDERATION,

}