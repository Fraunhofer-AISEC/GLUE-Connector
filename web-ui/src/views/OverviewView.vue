<script setup lang="ts">
import { computed } from "vue";
import type { Negotiation, Tone } from "../api/model";
import { state } from "../api/store";
import BaseCard from "../components/BaseCard.vue";
import DataTable from "../components/DataTable.vue";
import KeyValueList from "../components/KeyValueList.vue";
import PageHeader from "../components/PageHeader.vue";
import StatCard from "../components/StatCard.vue";
import type { Column } from "../components/types";
import { duration, humanize, pipelineStatus } from "../lib/format";
import { links } from "../lib/links";
import { negotiationTabs } from "../lib/tabs";

const count = <T,>(items: T[], match: (item: T) => boolean) =>
	items.filter(match).length;

const tile = (
	label: string,
	value: number,
	name: string,
	tone?: Tone,
	tab?: string,
) => ({
	label,
	value,
	to: { name, query: { tab } },
	tone: value > 0 ? tone : undefined,
});

const tiles = computed(() => [
	tile(
		"Negotiations in progress",
		count(state.negotiations, negotiationTabs.active.match),
		"negotiations",
	),
	tile(
		"Failed negotiations",
		count(state.negotiations, negotiationTabs.failed.match),
		"negotiations",
		"danger",
		"failed",
	),
	tile("Contracts", state.contracts.length, "contracts"),
	tile(
		"Running pipelines",
		count(state.pipelines, (p) => pipelineStatus(p) === "RUNNING"),
		"pipelines",
	),
	tile(
		"Pipelines with stopped containers",
		count(state.pipelines, (p) => pipelineStatus(p) !== "RUNNING"),
		"pipelines",
		"danger",
	),
	tile("Remote pipelines", state.remotePipelines.length, "remote-pipelines"),
]);

const recentNegotiations = computed(() =>
	[...state.negotiations]
		.sort((a, b) => b.startedAt.localeCompare(a.startedAt))
		.slice(0, 5),
);

const negotiationColumns: Column<Negotiation>[] = [
	{ key: "id", label: "Negotiation", type: "id", to: links.negotiation },
	{ key: "peer", label: "Peer", value: (n) => n.peer ?? n.peerUrl },
	{ key: "state", label: "State", type: "badge" },
	{ key: "startedAt", label: "Started", type: "time" },
];
</script>

<template>
	<PageHeader title="Overview" :subtitle="state.system.identity" />

	<section class="tiles" aria-label="Key figures">
		<StatCard v-for="item in tiles" :key="item.label" v-bind="item" />
	</section>

	<div class="grid">
		<BaseCard title="Recent negotiations">
			<template #actions>
				<RouterLink
					:to="{ name: 'negotiations', query: { tab: 'all' } }"
					>View all</RouterLink
				>
			</template>
			<DataTable
				:columns="negotiationColumns"
				:rows="recentNegotiations"
				empty="No negotiations yet."
			/>
		</BaseCard>

		<BaseCard title="Connector">
			<KeyValueList
				:items="{
					Identity: state.system.identity,
					'Public URL': state.system.publicUrl,
					Uptime: duration(state.system.startedAt),
					'EDC compatibility': humanize(state.system.edcMode),
					ATLS: state.system.atls.enabled,
				}"
				:code="['Identity', 'Public URL']"
			/>
		</BaseCard>
	</div>
</template>

<style scoped>
/* Columns come in pairs as wide as one .grid column, so the tiles line up with the cards below */
.tiles {
	--tile: calc((min(100%, var(--grid-column)) - var(--grid-gap)) / 2);
	display: grid;
	grid-template-columns: repeat(
		auto-fill,
		minmax(var(--tile), 1fr) minmax(var(--tile), 1fr)
	);
	gap: var(--grid-gap);
}
</style>
