<script setup lang="ts">
import { state } from "../api/store";
import ConnectionStatus from "./ConnectionStatus.vue";
</script>

<template>
	<header class="navbar">
		<RouterLink :to="{ name: 'overview' }" class="brand">{{
			state.system.name
		}}</RouterLink>
		<span class="pill identity" :title="state.system.publicUrl">{{
			state.system.identity
		}}</span>
		<div class="indicators">
			<span
				class="pill"
				:title="
					state.system.atls.enabled
						? 'Peers are remotely attested'
						: 'ATLS is disabled'
				"
			>
				<span
					class="dot"
					:class="state.system.atls.enabled ? 'success' : 'danger'"
				/>
				{{ state.system.atls.enabled ? "ATLS" : "Insecure" }}
			</span>
			<ConnectionStatus class="pill" />
		</div>
	</header>
</template>

<style scoped>
.navbar {
	position: sticky;
	top: 0;
	z-index: 10;
	display: flex;
	flex-wrap: wrap;
	grid-area: navbar;
	align-items: center;
	gap: var(--space-2) var(--space-4);
	min-height: var(--navbar-height);
	padding: var(--space-2) var(--space-6);
	background: var(--color-navbar);
	color: var(--color-on-navbar);
}

.brand {
	color: inherit;
	font-size: 1.25rem;
	font-weight: 700;
	text-decoration: none;
}

.indicators {
	display: flex;
	flex-wrap: wrap;
	gap: var(--space-2);
	margin-left: auto;
}

.pill {
	display: inline-flex;
	align-items: center;
	gap: var(--space-2);
	padding: var(--space-1) var(--space-3);
	border-radius: 999px;
	background: var(--color-navbar-pill);
	font-size: var(--font-size-sm);
}

.pill :deep(.success) {
	--tone: var(--color-navbar-success);
}

.pill :deep(.warning) {
	--tone: var(--color-navbar-warning);
}

.pill :deep(.danger) {
	--tone: var(--color-navbar-danger);
}

.navbar :focus-visible {
	box-shadow: 0 0 0 3px var(--color-on-navbar);
}

@media (max-width: 40rem) {
	.identity,
	.pill :deep(.label) {
		display: none;
	}
}
</style>
