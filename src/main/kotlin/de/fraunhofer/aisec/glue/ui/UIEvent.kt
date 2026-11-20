package de.fraunhofer.aisec.glue.ui

/**
 * A change to the [UIState], passed to [UIController.publish]. Creations and updates carry the whole entity, removals
 * only its id.
 */
sealed interface UIEvent

data class NegotiationCreated(
    val negotiation: Negotiation,
) : UIEvent

data class NegotiationUpdated(
    val negotiation: Negotiation,
) : UIEvent

data class NegotiationRemoved(
    val id: String,
) : UIEvent

data class ContractCreated(
    val contract: Contract,
) : UIEvent

data class ContractUpdated(
    val contract: Contract,
) : UIEvent

data class ContractRemoved(
    val id: String,
) : UIEvent

data class PipelineCreated(
    val pipeline: Pipeline,
) : UIEvent

data class PipelineUpdated(
    val pipeline: Pipeline,
) : UIEvent

data class PipelineRemoved(
    val id: String,
) : UIEvent

data class RemotePipelineCreated(
    val remotePipeline: RemotePipeline,
) : UIEvent

data class RemotePipelineUpdated(
    val remotePipeline: RemotePipeline,
) : UIEvent

data class RemotePipelineRemoved(
    val id: String,
) : UIEvent

fun UIState.after(event: UIEvent) =
    when (event) {
        is NegotiationCreated -> copy(negotiations = negotiations.created(event.negotiation))
        is NegotiationUpdated -> copy(negotiations = negotiations.updated(event.negotiation))
        is NegotiationRemoved -> copy(negotiations = negotiations.removed(event.id))
        is ContractCreated -> copy(contracts = contracts.created(event.contract))
        is ContractUpdated -> copy(contracts = contracts.updated(event.contract))
        is ContractRemoved -> copy(contracts = contracts.removed(event.id))
        is PipelineCreated -> copy(pipelines = pipelines.created(event.pipeline))
        is PipelineUpdated -> copy(pipelines = pipelines.updated(event.pipeline))
        is PipelineRemoved -> copy(pipelines = pipelines.removed(event.id))
        is RemotePipelineCreated -> copy(remotePipelines = remotePipelines.created(event.remotePipeline))
        is RemotePipelineUpdated -> copy(remotePipelines = remotePipelines.updated(event.remotePipeline))
        is RemotePipelineRemoved -> copy(remotePipelines = remotePipelines.removed(event.id))
    }

private fun <T : UIEntity> List<T>.created(entity: T) = listOf(entity) + removed(entity.id)

private fun <T : UIEntity> List<T>.updated(entity: T) = map { if (it.id == entity.id) entity else it }

private fun <T : UIEntity> List<T>.removed(id: String) = filterNot { it.id == id }
