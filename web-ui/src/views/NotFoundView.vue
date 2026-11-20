<script setup lang="ts">
import PageHeader from "../components/PageHeader.vue";
</script>

<template>
	<PageHeader
		title="Page not found"
		subtitle="The page you are looking for does not exist."
	/>
	<p>
		<RouterLink :to="{ name: 'overview' }">Back to the overview</RouterLink>
	</p>
</template>
