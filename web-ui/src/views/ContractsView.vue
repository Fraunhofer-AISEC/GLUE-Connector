<script setup lang="ts">
import type { Contract } from "../api/model";
import { state } from "../api/store";
import DataTable from "../components/DataTable.vue";
import PageHeader from "../components/PageHeader.vue";
import SearchToolbar from "../components/SearchToolbar.vue";
import type { Column } from "../components/types";
import { useList } from "../lib/composables";
import { actionsOf, targetsOf } from "../lib/format";
import { negotiationOf, parentPipelineOf } from "../lib/lineage";
import { links } from "../lib/links";

const { query, rows } = useList(
	() => state.contracts,
	(contract) => [contract.id, ...targetsOf(contract.policy)],
);

function pipelineSummary(contract: Contract) {
	const count = (pipelines: { contractId: string }[]) =>
		pipelines.filter((pipeline) => pipeline.contractId === contract.id)
			.length;
	return `${count(state.pipelines)} local · ${count(state.remotePipelines)} remote`;
}

const columns: Column<Contract>[] = [
	{ key: "id", label: "Contract", type: "id", to: links.contract },
	{ key: "targets", label: "Targets", value: (c) => targetsOf(c.policy) },
	{ key: "actions", label: "Actions", value: (c) => actionsOf(c.policy) },
	{ key: "pipelines", label: "Pipelines", value: pipelineSummary },
	{
		key: "negotiation",
		label: "Negotiation",
		type: "id",
		value: (c) => negotiationOf(c.id)?.id,
		to: links.negotiation,
	},
	{
		key: "derivedFrom",
		label: "Derived from",
		type: "id",
		value: (c) => parentPipelineOf(c.id)?.contractId,
		to: links.contract,
	},
];
</script>

<template>
	<PageHeader
		title="Contracts"
		subtitle="Agreements negotiated with peer connectors."
	/>
	<SearchToolbar v-model="query" placeholder="Search by ID or target" />
	<DataTable :columns="columns" :rows="rows" empty="No contracts yet." />
</template>
