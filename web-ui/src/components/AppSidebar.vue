<script setup lang="ts">
import { sections, useSection } from "../lib/sections";

const section = useSection();
</script>

<template>
	<nav class="sidebar" aria-label="Main">
		<RouterLink
			v-for="item in sections"
			:key="item.name"
			:to="{ name: item.name }"
			:aria-current="section === item ? 'page' : undefined"
		>
			<component :is="item.icon" :size="18" />
			{{ item.label }}
		</RouterLink>
	</nav>
</template>

<style scoped>
.sidebar {
	position: sticky;
	top: var(--navbar-height);
	display: flex;
	flex-direction: column;
	grid-area: sidebar;
	align-self: start;
	gap: var(--space-1);
	height: calc(100vh - var(--navbar-height));
	padding: var(--space-4) var(--space-3);
	overflow-y: auto;
	border-right: 1px solid var(--color-border);
	background: var(--color-surface);
}

a {
	display: flex;
	align-items: center;
	gap: var(--space-3);
	padding: var(--space-2) var(--space-3);
	border-left: 3px solid transparent;
	border-radius: 0 var(--radius) var(--radius) 0;
	color: var(--color-text);
	text-decoration: none;
}

a:hover {
	background: var(--color-surface-muted);
	color: var(--color-text);
}

svg {
	flex: none;
}

a[aria-current="page"] {
	border-left-color: var(--color-primary);
	background: var(--color-primary-subtle);
	font-weight: var(--font-weight-medium);
}

@media (max-width: 60rem) {
	.sidebar {
		position: static;
		flex-direction: row;
		height: auto;
		padding: var(--space-2) var(--space-4);
		overflow-x: auto;
		border-right: 0;
		border-bottom: 1px solid var(--color-border);
	}

	a {
		border-left: 0;
		border-bottom: 3px solid transparent;
		border-radius: var(--radius) var(--radius) 0 0;
		white-space: nowrap;
	}

	a[aria-current="page"] {
		border-bottom-color: var(--color-primary);
	}
}
</style>
