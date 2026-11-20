<script setup lang="ts">
import type { Tab } from "./types";

defineProps<{ tabs: Tab[] }>();
const active = defineModel<string>({ required: true });
</script>

<template>
	<div class="tabs" role="group">
		<button
			v-for="tab in tabs"
			:key="tab.id"
			type="button"
			:aria-pressed="tab.id === active"
			@click="active = tab.id"
		>
			{{ tab.label }}
			<span v-if="tab.count !== undefined" class="count">{{
				tab.count
			}}</span>
		</button>
	</div>
</template>

<style scoped>
.tabs {
	display: flex;
	gap: var(--space-1);
	overflow-x: auto;
	box-shadow: inset 0 -1px var(--color-border);
}

button {
	padding: var(--space-2) var(--space-3);
	border: 0;
	border-bottom: 2px solid transparent;
	border-radius: 0;
	background: none;
	color: var(--color-text-muted);
	white-space: nowrap;
}

button:hover {
	background: none;
	color: var(--color-text);
}

button[aria-pressed="true"] {
	border-bottom-color: var(--color-primary);
	color: var(--color-text);
}

.count {
	padding: 0 var(--space-2);
	border-radius: 999px;
	background: var(--color-surface-muted);
	font-size: var(--font-size-sm);
}
</style>
