<script setup lang="ts">
defineProps<{ title: string }>();
</script>

<template>
	<section class="card">
		<header>
			<h2>{{ title }}</h2>
			<div class="row">
				<slot name="actions" />
			</div>
		</header>
		<slot />
	</section>
</template>

<style scoped>
.card {
	display: grid;
	gap: var(--space-4);
	align-content: start;
	min-width: 0;
}

header {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	justify-content: space-between;
	gap: var(--space-2);
}

h2 {
	font-size: var(--font-size-lg);
}
</style>
