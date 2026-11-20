import type { Negotiation, Pipeline, RemotePipeline } from "../api/model";
import { byId, state } from "../api/store";
import type { TreeNode } from "../components/types";
import { pipelineStatus, shortId } from "./format";
import { links } from "./links";

// The pipeline whose follow-up contract this is
export const parentPipelineOf = (contractId: string) =>
	state.pipelines.find((pipeline) =>
		pipeline.followUpContracts.some(
			(followUp) => followUp.contractId === contractId,
		),
	);

export const initiatorOf = (remote: RemotePipeline) =>
	state.pipelines.find((pipeline) =>
		pipeline.remotePipelineIds.includes(remote.id),
	);

// The negotiation that produced this contract
export const negotiationOf = (contractId: string) =>
	state.negotiations.find(
		(negotiation) =>
			negotiation.state === "FINALIZED" &&
			negotiation.policy?.uid === contractId,
	);

export const contractOf = (negotiation: Negotiation) =>
	byId(state.contracts, negotiation.policy?.uid);

export function lineage(
	contractId: string,
	currentId = contractId,
): TreeNode[] {
	const visited = new Set<string>();

	const contractNode = (id: string): TreeNode => {
		visited.add(id);
		return {
			label: `Contract ${shortId(id)}`,
			to: links.contract(id),
			current: id === currentId,
			children: state.pipelines
				.filter(
					(pipeline) =>
						pipeline.contractId === id && !visited.has(pipeline.id),
				)
				.map(pipelineNode),
		};
	};

	const pipelineNode = (pipeline: Pipeline): TreeNode => {
		visited.add(pipeline.id);
		return {
			label: `Pipeline ${shortId(pipeline.id)}`,
			status: pipelineStatus(pipeline),
			to: links.pipeline(pipeline.id),
			current: pipeline.id === currentId,
			children: [
				...pipeline.followUpContracts
					.filter((followUp) => !visited.has(followUp.contractId))
					.map((followUp) => contractNode(followUp.contractId)),
				...state.remotePipelines
					.filter((remote) => initiatorOf(remote) === pipeline)
					.map(remoteNode),
			],
		};
	};

	const remoteNode = (remote: RemotePipeline): TreeNode => ({
		label: `Remote pipeline on ${remote.peer}`,
		to: links.remotePipeline(remote.id),
		children: [],
	});

	const parentOf = (id: string) => parentPipelineOf(id)?.contractId;
	const ancestors = new Set([contractId]);
	let root = contractId;
	for (
		let parent = parentOf(root);
		parent && !ancestors.has(parent);
		parent = parentOf(parent)
	) {
		ancestors.add(parent);
		root = parent;
	}
	return [contractNode(root)];
}
