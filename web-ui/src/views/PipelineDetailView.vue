<script setup lang="ts">
import { computed } from "vue";
import { useRoute } from "vue-router";
import type { Container, Pipeline, RemotePipeline } from "../api/model";
import { byId, state } from "../api/store";
import BaseCard from "../components/BaseCard.vue";
import DataTable from "../components/DataTable.vue";
import FlowChain from "../components/FlowChain.vue";
import IdChip from "../components/IdChip.vue";
import KeyValueList from "../components/KeyValueList.vue";
import PageHeader from "../components/PageHeader.vue";
import StatusBadge from "../components/StatusBadge.vue";
import TreeList from "../components/TreeList.vue";
import type { Column } from "../components/types";
import { formatPorts, pipelineStatus, shortId } from "../lib/format";
import { lineage } from "../lib/lineage";
import { links } from "../lib/links";

const route = useRoute();
const pipeline = computed(() => byId(state.pipelines, route.params.id));
const remotePipelines = computed(() =>
	state.remotePipelines.filter((remote) =>
		pipeline.value?.remotePipelineIds.includes(remote.id),
	),
);

const nodes = computed(
	() =>
		pipeline.value?.containers.map((container) => ({
			title: container.name,
			subtitle: formatPorts(container.ports),
			status: container.status,
		})) ?? [],
);

const details = (container: Container) => ({
	"IP addresses": container.ipAddresses.join(", "),
	Ports: formatPorts(container.ports),
	PID: container.pid,
	"Exit code": container.exitCode,
});

const parameterColumns: Column<Pipeline["parameters"][number]>[] = [
	{ key: "key", label: "Key", type: "code" },
	{ key: "value", label: "Value", type: "code" },
];

const followUpColumns: Column<Pipeline["followUpContracts"][number]>[] = [
	{ key: "peer", label: "Peer" },
	{ key: "contractId", label: "Contract", type: "id", to: links.contract },
];

const remoteColumns: Column<RemotePipeline>[] = [
	{
		key: "id",
		label: "Remote pipeline",
		type: "id",
		to: links.remotePipeline,
	},
	{ key: "peer", label: "Peer" },
];
</script>

<template>
	<template v-if="pipeline">
		<PageHeader
			:title="`Pipeline ${shortId(pipeline.id)}`"
			:subtitle="`Contract ${shortId(pipeline.contractId)} · ${shortId(pipeline.targetId)}`"
			:back="{ label: 'Pipelines', to: { name: 'pipelines' } }"
		>
			<template #badges>
				<StatusBadge :value="pipelineStatus(pipeline)" />
			</template>
		</PageHeader>

		<BaseCard v-if="nodes.length" title="Data flow">
			<FlowChain :nodes="nodes" />
		</BaseCard>

		<div class="grid">
			<BaseCard title="Overview">
				<KeyValueList
					:items="{
						Target: pipeline.targetId,
						Backend: pipeline.backend,
					}"
					:code="['Target']"
				>
					<dt>Contract</dt>
					<dd>
						<IdChip
							:value="pipeline.contractId"
							:to="links.contract(pipeline.contractId)"
						/>
					</dd>
				</KeyValueList>
			</BaseCard>
			<BaseCard title="Lineage">
				<TreeList :nodes="lineage(pipeline.contractId, pipeline.id)" />
			</BaseCard>
		</div>

		<div v-if="pipeline.containers.length" class="grid">
			<BaseCard
				v-for="container in pipeline.containers"
				:key="container.name"
				:title="container.name"
			>
				<template #actions>
					<StatusBadge :value="container.status" />
				</template>
				<KeyValueList
					:items="details(container)"
					:code="['IP addresses']"
				/>
			</BaseCard>
		</div>

		<div class="grid">
			<BaseCard title="Policy parameters">
				<p class="muted">
					Set by the pipeline's containers to fill in follow-up
					policies.
				</p>
				<DataTable
					:columns="parameterColumns"
					:rows="pipeline.parameters"
					row-key="key"
					empty="No parameters set."
				/>
			</BaseCard>
			<BaseCard title="Follow-up contracts">
				<DataTable
					:columns="followUpColumns"
					:rows="pipeline.followUpContracts"
					row-key="contractId"
					empty="No follow-up contracts."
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
	<p v-else class="empty">Pipeline not found.</p>
</template>
