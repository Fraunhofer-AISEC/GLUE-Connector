<script setup lang="ts">
import type { Negotiation } from "../api/model";
import { state } from "../api/store";
import BaseTabs from "../components/BaseTabs.vue";
import DataTable from "../components/DataTable.vue";
import PageHeader from "../components/PageHeader.vue";
import SearchToolbar from "../components/SearchToolbar.vue";
import type { Column } from "../components/types";
import { useList, useQueryParam } from "../lib/composables";
import { targetsOf } from "../lib/format";
import { contractOf } from "../lib/lineage";
import { links } from "../lib/links";
import { negotiationTabs } from "../lib/tabs";

const role = useQueryParam("role");

const { tab, tabs, query, rows } = useList(
	() =>
		state.negotiations.filter(
			(negotiation) => !role.value || negotiation.role === role.value,
		),
	(negotiation) => [
		negotiation.id,
		negotiation.peer,
		negotiation.peerUrl,
		negotiation.peerPid,
		negotiation.policy?.uid,
	],
	negotiationTabs,
);

const columns: Column<Negotiation>[] = [
	{ key: "id", label: "Negotiation", type: "id", to: links.negotiation },
	{ key: "role", label: "Role", type: "badge", sortable: true },
	{
		key: "peer",
		label: "Peer",
		value: (n) => n.peer ?? n.peerUrl,
		sortable: true,
	},
	{ key: "state", label: "State", type: "badge", sortable: true },
	{
		key: "targets",
		label: "Target",
		value: (n) => n.policy && targetsOf(n.policy),
	},
	{
		key: "contract",
		label: "Contract",
		type: "id",
		value: (n) => contractOf(n)?.id,
		to: links.contract,
	},
	{ key: "failureReason", label: "Failure" },
	{ key: "startedAt", label: "Started", type: "time", sortable: true },
];
</script>

<template>
	<PageHeader
		title="Negotiations"
		subtitle="Contract negotiations with peer connectors."
	/>
	<BaseTabs v-model="tab" :tabs="tabs" />
	<SearchToolbar v-model="query" placeholder="Search by ID, peer or policy">
		<select v-model="role" aria-label="Role">
			<option value="">All roles</option>
			<option value="PROVIDER">Provider</option>
			<option value="CONSUMER">Consumer</option>
		</select>
	</SearchToolbar>
	<DataTable
		:columns="columns"
		:rows="rows"
		empty="No negotiations match the filters."
	/>
</template>
