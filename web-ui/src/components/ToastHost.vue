<script setup lang="ts">
import { toasts } from "../api/store";
</script>

<template>
	<div class="toasts" role="status" aria-live="polite">
		<div
			v-for="toast in toasts"
			:key="toast.id"
			class="callout"
			:class="toast.tone"
		>
			{{ toast.message }}
		</div>
	</div>
</template>

<style scoped>
.toasts {
	position: fixed;
	right: var(--space-6);
	bottom: var(--space-6);
	z-index: 100;
	display: grid;
	gap: var(--space-2);
	width: min(24rem, calc(100% - 2 * var(--space-6)));
}

.callout {
	box-shadow: var(--shadow);
}
</style>
