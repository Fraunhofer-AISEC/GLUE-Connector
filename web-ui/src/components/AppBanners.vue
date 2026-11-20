<script setup lang="ts">
import { X } from "@lucide/vue";
import { computed, reactive } from "vue";
import { connection, state } from "../api/store";

const dismissed = reactive(new Set<string>());

const banners = computed(() =>
	[
		{
			id: "connection",
			visible: connection.value !== "CONNECTED",
			text: "Not connected to the connector. The data shown may be out of date.",
		},
		{
			id: "atls",
			visible: !state.system.atls.enabled,
			text: "ATLS is disabled. Peers are neither attested nor authenticated.",
		},
	].filter((banner) => banner.visible && !dismissed.has(banner.id)),
);
</script>

<template>
	<div
		v-for="banner in banners"
		:key="banner.id"
		class="callout warning"
		role="status"
	>
		<span>{{ banner.text }}</span>
		<button
			type="button"
			class="icon"
			aria-label="Dismiss"
			@click="dismissed.add(banner.id)"
		>
			<X :size="16" />
		</button>
	</div>
</template>
