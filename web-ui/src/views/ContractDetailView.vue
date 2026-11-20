<script setup lang="ts">
import { computed } from "vue";
import { useRoute } from "vue-router";
import type { Pipeline, RemotePipeline } from "../api/model";
import { state } from "../api/store";
import BaseCard from "../components/BaseCard.vue";
import DataTable from "../components/DataTable.vue";
import IdChip from "../components/IdChip.vue";
import PageHeader from "../components/PageHeader.vue";
import PolicyViewer from "../components/PolicyViewer.vue";
import TreeList from "../components/TreeList.vue";
import type { Column } from "../components/types";
import { formatPorts, pipelineStatus, shortId } from "../lib/format";
import { lineage, negotiationOf, parentPipelineOf } from "../lib/lineage";
import { contractKey, links } from "../lib/links";

const route = useRoute();
const contract = computed(() =>
	state.contracts.find(
		(candidate) => contractKey(candidate.id) === route.params.key,
	),
);
const negotiation = computed(
	() => contract.value && negotiationOf(contract.value.id),
);
const parentPipeline = computed(
	() => contract.value && parentPipelineOf(contract.value.id),
);
const localPipelines = computed(() =>
	state.pipelines.filter(
		(pipeline) => pipeline.contractId === contract.value?.id,
	),
);
const remotePipelines = computed(() =>
	state.remotePipelines.filter(
		(pipeline) => pipeline.contractId === contract.value?.id,
	),
);
const pipelineColumns: Column<Pipeline>[] = [
	{ key: "id", label: "Pipeline", type: "id", to: links.pipeline },
	{ key: "status", label: "Status", type: "badge", value: pipelineStatus },
	{
		key: "entry",
		label: "Entry",
		value: (pipeline) => formatPorts(pipeline.containers[0]?.ports),
	},
];

const remoteColumns: Column<RemotePipeline>[] = [
	{
		key: "id",
		label: "Remote pipeline",
		type: "id",
		to: links.remotePipeline,
	},
	{ key: "peer", label: "Peer" },
	{
		key: "ports",
		label: "Endpoints",
		value: (pipeline) => pipeline.ports.map((port) => port.hostAddress),
	},
];
</script>

<template>
	<template v-if="contract">
		<PageHeader
			:title="`Contract ${shortId(contract.id)}`"
			:subtitle="contract.id"
			:back="{ label: 'Contracts', to: { name: 'contracts' } }"
		/>

		<div class="grid">
			<BaseCard title="Details">
				<dl class="kv">
					<dt>Negotiation</dt>
					<dd>
						<IdChip
							v-if="negotiation"
							:value="negotiation.id"
							:to="links.negotiation(negotiation.id)"
						/>
						<template v-else>—</template>
					</dd>
					<template v-if="parentPipeline">
						<dt>Derived from</dt>
						<dd>
							<IdChip
								:value="parentPipeline.contractId"
								:to="links.contract(parentPipeline.contractId)"
							/>
						</dd>
						<dt>Via pipeline</dt>
						<dd>
							<IdChip
								:value="parentPipeline.id"
								:to="links.pipeline(parentPipeline.id)"
							/>
						</dd>
					</template>
				</dl>
			</BaseCard>
			<BaseCard title="Lineage">
				<TreeList :nodes="lineage(contract.id)" />
			</BaseCard>
		</div>

		<BaseCard title="Terms">
			<PolicyViewer :policy="contract.policy" />
		</BaseCard>

		<div class="grid">
			<BaseCard title="Local pipelines">
				<DataTable
					:columns="pipelineColumns"
					:rows="localPipelines"
					empty="No local pipelines."
				/>
			</BaseCard>
			<BaseCard title="Remote pipelines">
				<DataTable
					:columns="remoteColumns"
					:rows="remotePipelines"
					empty="No remote pipelines."
				/>
			</BaseCard>
		</div>
	</template>
	<p v-else class="empty">Contract not found.</p>
</template>
