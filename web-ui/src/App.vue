<script setup lang="ts">
import { watchEffect } from "vue";
import { useRoute } from "vue-router";
import { loaded, state } from "./api/store";
import AppBanners from "./components/AppBanners.vue";
import AppNavbar from "./components/AppNavbar.vue";
import AppSidebar from "./components/AppSidebar.vue";
import ConnectionStatus from "./components/ConnectionStatus.vue";
import ToastHost from "./components/ToastHost.vue";

const route = useRoute();

watchEffect(() => {
	if (loaded.value)
		document.title = `${route.meta.title} · ${state.system.name}`;
});
</script>

<template>
	<div v-if="loaded" class="shell">
		<AppNavbar />
		<AppSidebar />
		<main class="content">
			<AppBanners />
			<RouterView />
		</main>
	</div>
	<main v-else class="connecting">
		<h1>GLUE Connector</h1>
		<ConnectionStatus class="row" />
		<p class="muted">Waiting for data from the connector.</p>
	</main>
	<ToastHost />
</template>
