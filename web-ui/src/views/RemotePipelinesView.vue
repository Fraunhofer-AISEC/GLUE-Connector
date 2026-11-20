<script setup lang="ts">
import { computed } from "vue";
import { useRoute } from "vue-router";
import type { RemotePipeline } from "../api/model";
import { byId, state } from "../api/store";
import BaseDrawer from "../components/BaseDrawer.vue";
import DataTable from "../components/DataTable.vue";
import KeyValueList from "../components/KeyValueList.vue";
import PageHeader from "../components/PageHeader.vue";
import SearchToolbar from "../components/SearchToolbar.vue";
import type { Column } from "../components/types";
import { useList, useQueryParam } from "../lib/composables";
import { formatPorts, shortId } from "../lib/format";
import { initiatorOf } from "../lib/lineage";
import { links } from "../lib/links";

const route = useRoute();

const { query, rows } = useList(
	() => state.remotePipelines,
	(remote) => [remote.id, remote.remoteId, remote.peer, remote.contractId],
);

const selectedId = useQueryParam("id");
const selected = computed(() => byId(state.remotePipelines, selectedId.value));

const initiator = (remote: RemotePipeline) => {
	const pipeline = initiatorOf(remote);
	return pipeline ? `Pipeline ${shortId(pipeline.id)}` : "Operator";
};

const columns: Column<RemotePipeline>[] = [
	{
		key: "id",
		label: "Remote pipeline",
		type: "id",
		to: (id) => ({ query: { ...route.query, id } }),
	},
	{ key: "peer", label: "Peer", sortable: true },
	{ key: "contractId", label: "Contract", type: "id", to: links.contract },
	{ key: "targetId", label: "Target", value: (r) => shortId(r.targetId) },
	{ key: "action", label: "Action", value: (r) => shortId(r.action) },
	{
		key: "ports",
		label: "Endpoints",
		value: (r) => r.ports.map((port) => port.hostAddress),
	},
	{
		key: "initiatedBy",
		label: "Initiated by",
		value: initiator,
		to: (_, remote) => {
			const pipeline = initiatorOf(remote);
			return pipeline ? links.pipeline(pipeline.id) : undefined;
		},
	},
];
</script>

<template>
	<PageHeader
		title="Remote pipelines"
		subtitle="Pipelines this connector started on peer connectors."
	/>
	<SearchToolbar
		v-model="query"
		placeholder="Search by ID, peer or contract"
	/>
	<DataTable
		:columns="columns"
		:rows="rows"
		empty="No remote pipelines running."
	/>

	<BaseDrawer
		:open="selected !== undefined"
		title="Remote pipeline"
		@update:open="selectedId = ''"
	>
		<KeyValueList
			v-if="selected"
			:items="{
				'Local ID': selected.id,
				'Remote ID': selected.remoteId,
				Peer: selected.peer,
				Contract: selected.contractId,
				Target: selected.targetId,
				Action: selected.action,
				Ports: formatPorts(selected.ports),
				'Initiated by': initiator(selected),
			}"
			:code="['Local ID', 'Remote ID', 'Peer', 'Contract', 'Target']"
		/>
	</BaseDrawer>
</template>
