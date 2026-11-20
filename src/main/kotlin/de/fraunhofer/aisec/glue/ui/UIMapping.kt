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
package de.fraunhofer.aisec.glue.ui

import com.fasterxml.jackson.databind.JsonNode
import de.fraunhofer.aisec.glue.negotiation.builtin.BuiltinNegotiationData
import de.fraunhofer.aisec.glue.pipeline.ContainerInfo
import de.fraunhofer.aisec.glue.pipeline.ContainerPipeline
import de.fraunhofer.aisec.glue.pipeline.ContainerPipelineInfo
import de.fraunhofer.aisec.glue.pipeline.ContainerPort
import de.fraunhofer.iosb.odrl.OdrlAction
import de.fraunhofer.iosb.odrl.OdrlAgreement
import de.fraunhofer.iosb.odrl.OdrlConstraint
import de.fraunhofer.iosb.odrl.OdrlConstraintRepresentation
import de.fraunhofer.iosb.odrl.OdrlDuty
import de.fraunhofer.iosb.odrl.OdrlLogicalConstraint
import de.fraunhofer.iosb.odrl.OdrlPolicy
import de.fraunhofer.iosb.odrl.OdrlRightOperand
import de.fraunhofer.iosb.odrl.OdrlRule
import de.fraunhofer.iosb.odrl.glue.GlueAtlsProxyConfiguration
import de.fraunhofer.iosb.odrl.glue.GlueContainerPipeline
import de.fraunhofer.iosb.odrl.glue.GlueIdentifiers
import de.fraunhofer.iosb.odrl.glue.GlueValue
import java.net.URI
import kotlin.time.toJavaInstant
import de.fraunhofer.aisec.glue.pipeline.RemotePipeline as ConnectorRemotePipeline

// Converts the connector's objects to the ones in UIModel.kt

fun BuiltinNegotiationData.toUI() =
    Negotiation(
        id = id.toString(),
        role = Role.valueOf(role.name),
        peer = peer,
        peerUrl = peerUrl.toString(),
        peerPid = peerPid,
        callbackUrl = callbackUrl.toString(),
        state = Negotiation.State.valueOf(state.name),
        startedAt = startTimestamp.toJavaInstant(),
        failureReason = failureReason,
        policy = contract?.toUI(),
    )

fun OdrlPolicy.toContract() = Contract(uid.toString(), toUI())

suspend fun ContainerPipeline.toUI(): Pipeline {
    val info = ContainerPipelineInfo.from(this)
    return Pipeline(
        id = name,
        contractId = contractId,
        targetId = targetId,
        backend = info.backend,
        containers = info.containers.map { it.toUI() },
        parameters = placeholderValues.map { (key, value) -> Pipeline.Parameter(key, value.toString()) },
        followUpContracts =
            contracts().flatMap { (peer, contracts) ->
                contracts.map { Pipeline.FollowUpContract(peer, it.uid.toString()) }
            },
        remotePipelineIds = remotePipelines().map { it.id },
    )
}

fun ConnectorRemotePipeline.toUI() = RemotePipeline(id, remoteId, peer.toString(), contractId, targetId, actionId, ports.map { it.toUI() })

private fun ContainerInfo.toUI() =
    Container(name, ipAddresses, ports.map { it.toUI() }, Container.Status.valueOf(status.name), pid, exitCode)

private fun ContainerPort.toUI() = Port(containerPort.toInt(), hostAddress, protocol)

private fun OdrlPolicy.toUI() =
    Policy(
        uid = uid.toString(),
        type = if (this is OdrlAgreement) Policy.Type.Agreement else Policy.Type.Offer,
        rules =
            permission.map { it.toUI(Rule.Kind.PERMISSION, it.duty) } +
                prohibition.map { it.toUI(Rule.Kind.PROHIBITION) } +
                obligation.map { it.toUI(Rule.Kind.OBLIGATION) },
        raw = this,
    )

private fun OdrlRule.toUI(
    kind: Rule.Kind,
    duties: List<OdrlDuty> = emptyList(),
) = Rule(
    kind = kind,
    action = action.toUI(),
    target = target?.uid?.toString().orEmpty(),
    assigner = assigner?.uid?.toString(),
    assignee = assignee?.uid?.toString(),
    constraints = constraint.map { it.describe() },
    duties = duties.map { it.toDuty() },
)

private fun OdrlDuty.toDuty(): Rule.Duty {
    val operands = action.refinement.filterIsInstance<OdrlConstraint>().flatMap { it.rightOperand }
    return Rule.Duty(
        action = action.toUI(),
        pipeline = operands.filterIsInstance<GlueContainerPipeline>().firstOrNull()?.toUI(),
        placeholders = operands.filterIsInstance<GlueValue>().firstOrNull()?.let { placeholdersIn(it.json).distinct() },
    )
}

private fun OdrlAction.toUI() = Labeled(value.uid.toString(), value.uid.label())

private fun GlueContainerPipeline.toUI() =
    PipelineSpec(
        atlsProxyIn = atlsProxyIn?.toUI(),
        atlsProxyOut = atlsProxyOut?.toUI(),
        containers = container.map { PipelineSpec.Container(it.image, it.hash, it.allowNetwork == true) },
    )

private fun GlueAtlsProxyConfiguration.toUI() = PipelineSpec.AtlsProxy(proxyMode, proxyEndpoint?.firstOrNull()?.nextEndpoint)

private fun OdrlConstraintRepresentation.describe(): String =
    when (this) {
        is OdrlConstraint -> "${leftOperand.uid.label()} ${operator.uid.label()} ${rightOperand.joinToString { it.text() }}"
        is OdrlLogicalConstraint -> joined()
        else -> toString()
    }

private fun OdrlLogicalConstraint.joined() =
    mapOf("or" to or, "xone" to xone, "and" to and, "andSequence" to andSequence)
        .filterValues { it.isNotEmpty() }
        .entries
        .joinToString { (operator, operands) -> operands.joinToString(" $operator ", "(", ")") { it.describe() } }

// Literals are data classes that print as XmlDate(value=…)
private fun OdrlRightOperand.text() = toString().removeSurrounding("${javaClass.simpleName}(value=", ")")

private fun placeholdersIn(json: JsonNode): List<String> {
    val key = json[GlueIdentifiers.KEY] ?: json["glue:key"]
    return when {
        key != null -> listOf(key.asText())
        json.isTextual && json.asText().startsWith(GlueIdentifiers.PARAMETER_PLACEHOLDER) -> listOf(json.asText().substringAfter("key="))
        else -> json.flatMap(::placeholdersIn)
    }
}

private fun URI.label() = toString().split('/', '#', ':').last()
