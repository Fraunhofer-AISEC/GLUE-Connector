<script setup lang="ts">
import type { RouteLocationRaw } from "vue-router";
import { useSection } from "../lib/sections";

defineProps<{
	title: string;
	subtitle?: string;
	back?: { label: string; to: RouteLocationRaw };
}>();

const section = useSection();
</script>

<template>
	<header>
		<RouterLink v-if="back" :to="back.to" class="back"
			>← {{ back.label }}</RouterLink
		>
		<div class="row">
			<component :is="section.icon" v-if="section" :size="28" />
			<h1>{{ title }}</h1>
			<slot name="badges" />
		</div>
		<p v-if="subtitle" class="muted">{{ subtitle }}</p>
	</header>
</template>

<style scoped>
header {
	display: grid;
	justify-items: start;
	gap: var(--space-1);
}

.row {
	gap: var(--space-3);
}

p {
	overflow-wrap: anywhere;
}

.back {
	font-size: var(--font-size-sm);
}
</style>
