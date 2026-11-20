<script setup lang="ts">
import { computed } from "vue";
import type { RouteLocationRaw } from "vue-router";
import IdChip from "./IdChip.vue";
import RelativeTime from "./RelativeTime.vue";
import StatusBadge from "./StatusBadge.vue";
import type { CellType } from "./types";

const props = defineProps<{
	value: unknown;
	type?: CellType;
	link: (text: string) => RouteLocationRaw | undefined;
}>();

const text = computed(() => {
	if (Array.isArray(props.value)) return props.value.join(", ");
	return props.value === undefined ||
		props.value === null ||
		props.value === false
		? ""
		: String(props.value);
});
const to = computed(() => props.link(text.value));
</script>

<template>
	<template v-if="!text">—</template>
	<StatusBadge v-else-if="type === 'badge'" :value="text" />
	<RelativeTime v-else-if="type === 'time'" :value="text" />
	<IdChip v-else-if="type === 'id'" :value="text" :to="to" />
	<code v-else-if="type === 'code'">{{ text }}</code>
	<RouterLink v-else-if="to" :to="to">{{ text }}</RouterLink>
	<template v-else>{{ text }}</template>
</template>
