<script setup lang="ts">
import type { Pipeline } from "../api/model";
import { state } from "../api/store";
import DataTable from "../components/DataTable.vue";
import PageHeader from "../components/PageHeader.vue";
import SearchToolbar from "../components/SearchToolbar.vue";
import type { Column } from "../components/types";
import { useList } from "../lib/composables";
import {
	formatPorts,
	pipelineStatus,
	runningContainers,
	shortId,
} from "../lib/format";
import { links } from "../lib/links";

const { query, rows } = useList(
	() => state.pipelines,
	(pipeline) => [pipeline.id, pipeline.contractId, pipeline.targetId],
);

const columns: Column<Pipeline>[] = [
	{ key: "id", label: "Pipeline", type: "id", to: links.pipeline },
	{
		key: "status",
		label: "Status",
		type: "badge",
		value: pipelineStatus,
		sortable: true,
	},
	{ key: "contractId", label: "Contract", type: "id", to: links.contract },
	{ key: "targetId", label: "Target", value: (p) => shortId(p.targetId) },
	{
		key: "containers",
		label: "Containers",
		value: (p) => `${runningContainers(p)}/${p.containers.length} running`,
	},
	{
		key: "entry",
		label: "Entry",
		value: (p) => formatPorts(p.containers[0]?.ports),
	},
	{ key: "backend", label: "Backend" },
];
</script>

<template>
	<PageHeader
		title="Pipelines"
		subtitle="Container pipelines running on this connector."
	/>
	<SearchToolbar
		v-model="query"
		placeholder="Search by ID, contract or target"
	/>
	<DataTable :columns="columns" :rows="rows" empty="No pipelines running." />
</template>
