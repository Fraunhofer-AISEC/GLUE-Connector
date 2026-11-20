<script setup lang="ts">
import { humanize, toneOf } from "../lib/format";

defineProps<{ value: string }>();
</script>

<template>
	<span class="badge" :class="toneOf(value)">{{ humanize(value) }}</span>
</template>
