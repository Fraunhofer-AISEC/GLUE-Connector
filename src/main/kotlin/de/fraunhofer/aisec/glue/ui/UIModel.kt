package de.fraunhofer.aisec.glue.ui

import java.time.Instant

/**
 * Everything the web UI displays, limited to what the connector actually tracks. These classes mirror
 * `web-ui/src/api/model.ts`, so keep both in sync.
 */
data class UIState(
    val system: SystemInfo,
    val negotiations: List<Negotiation> = emptyList(),
    val contracts: List<Contract> = emptyList(),
    val pipelines: List<Pipeline> = emptyList(),
    val remotePipelines: List<RemotePipeline> = emptyList(),
)

interface UIEntity {
    val id: String
}

enum class Role { PROVIDER, CONSUMER }

data class Labeled(
    val iri: String,
    val label: String,
)

data class PipelineSpec(
    val atlsProxyIn: AtlsProxy? = null,
    val atlsProxyOut: AtlsProxy? = null,
    val containers: List<Container>,
) {
    data class AtlsProxy(
        val mode: String,
        val next: String? = null,
    )

    data class Container(
        val image: String,
        val hash: String,
        val allowNetwork: Boolean,
    )
}

data class Rule(
    val kind: Kind,
    val action: Labeled,
    val target: String,
    val assigner: String? = null,
    val assignee: String? = null,
    val constraints: List<String>,
    val duties: List<Duty>,
) {
    enum class Kind { PERMISSION, PROHIBITION, OBLIGATION }

    data class Duty(
        val action: Labeled,
        val pipeline: PipelineSpec? = null,
        val placeholders: List<String>? = null,
    )
}

data class Policy(
    val uid: String,
    val type: Type,
    val rules: List<Rule>,
    val raw: Any,
) {
    enum class Type { Offer, Agreement }
}

/** A negotiation of the builtin negotiation manager; [peer] is the peer's identity, once it is known. */
data class Negotiation(
    override val id: String,
    val role: Role,
    val peer: String? = null,
    val peerUrl: String,
    val peerPid: String,
    val callbackUrl: String,
    val state: State,
    val startedAt: Instant,
    val failureReason: String? = null,
    val policy: Policy? = null,
) : UIEntity {
    enum class State { INITIAL, REQUESTED, OFFERED, ACCEPTED, AGREED, VERIFIED, FINALIZED, TERMINATED }
}

/** An agreement in the data store, identified by its policy's uid. */
data class Contract(
    override val id: String,
    val policy: Policy,
) : UIEntity

data class Port(
    val containerPort: Int,
    val hostAddress: String,
    val protocol: String,
)

data class Container(
    val name: String,
    val ipAddresses: List<String>,
    val ports: List<Port>,
    val status: Status,
    val pid: Int? = null,
    val exitCode: Int? = null,
) {
    enum class Status { DOWN, STARTED, HEALTHY }
}

/** A running pipeline of this connector; removed pipelines are forgotten. */
data class Pipeline(
    override val id: String,
    val contractId: String,
    val targetId: String,
    val backend: String,
    val containers: List<Container>,
    val parameters: List<Parameter>,
    val followUpContracts: List<FollowUpContract>,
    val remotePipelineIds: List<String>,
) : UIEntity {
    /** A policy parameter set by one of the containers; [value] is JSON. */
    data class Parameter(
        val key: String,
        val value: String,
    )

    data class FollowUpContract(
        val peer: String,
        val contractId: String,
    )
}

/** A pipeline this connector started on a peer. */
data class RemotePipeline(
    override val id: String,
    val remoteId: String,
    val peer: String,
    val contractId: String,
    val targetId: String,
    val action: String,
    val ports: List<Port>,
) : UIEntity

data class SystemInfo(
    val name: String,
    val identity: String,
    val publicUrl: String,
    val startedAt: Instant,
    val edcMode: EdcMode,
    val atls: Atls,
    val docker: Docker,
) {
    enum class EdcMode { NONE, COMPAT }

    data class Atls(
        val enabled: Boolean,
        val cmcAddress: String,
        val caCertPath: String,
        val proxyImage: String,
        val proxyHash: String,
    )

    data class Docker(
        val publicHostname: String,
    )
}
