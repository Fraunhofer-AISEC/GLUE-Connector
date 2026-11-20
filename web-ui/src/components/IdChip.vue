<script setup lang="ts">
import { Check, Copy } from "@lucide/vue";
import { ref } from "vue";
import { RouterLink, type RouteLocationRaw } from "vue-router";
import { notify } from "../api/store";
import { shortId } from "../lib/format";

const props = defineProps<{ value: string; to?: RouteLocationRaw }>();
const copied = ref(false);

async function copy() {
	try {
		await navigator.clipboard.writeText(props.value);
		copied.value = true;
		setTimeout(() => (copied.value = false), 1500);
	} catch {
		notify("Copying to the clipboard is not available here.", "warning");
	}
}
</script>

<template>
	<span class="id-chip" :title="value">
		<component :is="to ? RouterLink : 'span'" :to="to" class="mono">{{
			shortId(value)
		}}</component>
		<button
			type="button"
			class="icon"
			:aria-label="copied ? 'Copied' : 'Copy to clipboard'"
			@click="copy"
		>
			<Check v-if="copied" :size="14" />
			<Copy v-else :size="14" />
		</button>
	</span>
</template>

<style scoped>
.id-chip {
	display: inline-flex;
	align-items: center;
	gap: var(--space-1);
	white-space: nowrap;
}

svg {
	max-width: none;
}
</style>
