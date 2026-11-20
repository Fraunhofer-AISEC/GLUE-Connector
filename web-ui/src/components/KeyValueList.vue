<script setup lang="ts">
type Value = string | number | boolean | null | undefined;

defineProps<{ items: Record<string, Value>; code?: string[] }>();

const empty = (value: Value) =>
	value === undefined || value === null || value === "";

function display(value: Value) {
	if (empty(value)) return "—";
	if (typeof value === "boolean") return value ? "Yes" : "No";
	return String(value);
}
</script>

<template>
	<dl class="kv">
		<template v-for="(value, label) in items" :key="label">
			<dt>{{ label }}</dt>
			<dd>
				<code v-if="code?.includes(label) && !empty(value)">{{
					value
				}}</code>
				<template v-else>{{ display(value) }}</template>
			</dd>
		</template>
		<slot />
	</dl>
</template>
