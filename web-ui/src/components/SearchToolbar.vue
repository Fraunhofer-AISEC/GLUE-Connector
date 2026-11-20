<script setup lang="ts">
defineProps<{ placeholder: string }>();
const query = defineModel<string>({ required: true });
</script>

<template>
	<div class="toolbar">
		<input
			v-model="query"
			type="search"
			:placeholder="placeholder"
			aria-label="Search"
		/>
		<slot />
	</div>
</template>
