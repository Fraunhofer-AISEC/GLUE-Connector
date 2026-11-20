<script setup lang="ts">
import { now } from "../lib/composables";
import { formatDate, relativeTime } from "../lib/format";

defineProps<{ value: string }>();
</script>

<template>
	<time :datetime="value" :title="formatDate(value)">{{
		relativeTime(value, now)
	}}</time>
</template>
