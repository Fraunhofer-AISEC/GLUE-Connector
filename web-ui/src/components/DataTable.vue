<script setup lang="ts" generic="T extends object">
import { computed, ref } from "vue";
import DataCell from "./DataCell.vue";
import type { Column } from "./types";

const {
	columns,
	rows,
	rowKey = "id",
	empty = "Nothing to show.",
} = defineProps<{
	columns: Column<T>[];
	rows: T[];
	rowKey?: string;
	empty?: string;
}>();

const sortKey = ref("");
const descending = ref(false);

const field = (row: T, key: string) => (row as Record<string, unknown>)[key];
const valueOf = (row: T, column: Column<T>) =>
	column.value ? column.value(row) : field(row, column.key);

function compare(a: unknown, b: unknown) {
	return typeof a === "number" && typeof b === "number"
		? a - b
		: String(a ?? "").localeCompare(String(b ?? ""));
}

const sortedRows = computed(() => {
	const column = columns.find((candidate) => candidate.key === sortKey.value);
	if (!column) return rows;
	const direction = descending.value ? -1 : 1;
	return [...rows].sort(
		(a, b) => direction * compare(valueOf(a, column), valueOf(b, column)),
	);
});

function sortBy(key: string) {
	descending.value = sortKey.value === key && !descending.value;
	sortKey.value = key;
}

const ariaSort = (key: string) =>
	sortKey.value === key
		? descending.value
			? "descending"
			: "ascending"
		: undefined;
const sortIndicator = (key: string) =>
	({ ascending: "↑", descending: "↓", none: "↕" })[ariaSort(key) ?? "none"];
</script>

<template>
	<div class="table-scroll">
		<table>
			<thead>
				<tr>
					<th
						v-for="column in columns"
						:key="column.key"
						scope="col"
						:aria-sort="ariaSort(column.key)"
					>
						<button
							v-if="column.sortable"
							type="button"
							class="plain"
							@click="sortBy(column.key)"
						>
							{{ column.label }}
							<span aria-hidden="true">{{
								sortIndicator(column.key)
							}}</span>
						</button>
						<template v-else>{{ column.label }}</template>
					</th>
				</tr>
			</thead>
			<tbody>
				<tr v-for="row in sortedRows" :key="String(field(row, rowKey))">
					<td v-for="column in columns" :key="column.key">
						<DataCell
							:value="valueOf(row, column)"
							:type="column.type"
							:link="(text: string) => column.to?.(text, row)"
						/>
					</td>
				</tr>
				<tr v-if="!rows.length">
					<td :colspan="columns.length" class="empty">{{ empty }}</td>
				</tr>
			</tbody>
		</table>
	</div>
</template>

<style scoped>
button.plain {
	gap: var(--space-1);
}

button span {
	color: var(--color-text-muted);
	font-size: 0.85em;
}
</style>
