<script setup lang="ts">
import StatusBadge from "./StatusBadge.vue";
import type { FlowNode } from "./types";

defineProps<{ nodes: FlowNode[] }>();
</script>

<template>
	<ol class="flow">
		<li v-for="(node, index) in nodes" :key="index">
			<strong>{{ node.title }}</strong>
			<span v-if="node.subtitle" class="muted mono">{{
				node.subtitle
			}}</span>
			<StatusBadge v-if="node.status" :value="node.status" />
		</li>
	</ol>
</template>

<style scoped>
.flow {
	display: flex;
	flex-wrap: wrap;
	gap: var(--space-4) var(--space-8);
	padding: 0;
	list-style: none;
}

li {
	position: relative;
	display: grid;
	gap: var(--space-1);
	justify-items: start;
	min-width: 10rem;
	padding: var(--space-3) var(--space-4);
	border: 1px solid var(--color-border);
	border-top: 3px solid var(--color-primary);
	border-radius: var(--radius);
	background: var(--color-surface);
}

li + li::before {
	content: "→";
	position: absolute;
	top: 50%;
	left: calc(-1 * var(--space-8));
	width: var(--space-8);
	color: var(--color-text-muted);
	text-align: center;
	transform: translateY(-50%);
}
</style>
