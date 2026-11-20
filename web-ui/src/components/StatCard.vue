<script setup lang="ts">
import { RouterLink, type RouteLocationRaw } from "vue-router";
import type { Tone } from "../api/model";

defineProps<{
	label: string;
	value: number | string;
	to?: RouteLocationRaw;
	tone?: Tone;
}>();
</script>

<template>
	<component
		:is="to ? RouterLink : 'div'"
		:to="to"
		class="stat"
		:class="tone"
	>
		<span class="value">{{ value }}</span>
		<span class="label">{{ label }}</span>
	</component>
</template>

<style scoped>
.stat {
	display: grid;
	align-content: start;
	gap: var(--space-1);
	padding: var(--space-4);
	border: 1px solid var(--color-border);
	border-left: 4px solid var(--tone, var(--color-border));
	border-radius: var(--radius-lg);
	background: var(--color-surface);
	box-shadow: var(--shadow-sm);
	color: var(--color-text);
	text-decoration: none;
	transition: box-shadow var(--transition);
}

a.stat:hover {
	box-shadow: var(--shadow);
	color: var(--color-text);
}

.value {
	font-size: 2rem;
	font-weight: var(--font-weight-bold);
	line-height: 1;
}

.label {
	color: var(--color-text-muted);
	font-size: var(--font-size-sm);
}
</style>
