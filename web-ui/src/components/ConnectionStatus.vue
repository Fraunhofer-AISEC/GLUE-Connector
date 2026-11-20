<script setup lang="ts">
import { connection } from "../api/store";
import { humanize, toneOf } from "../lib/format";
</script>

<template>
	<span
		role="status"
		:title="`Live connection to the connector: ${humanize(connection).toLowerCase()}`"
	>
		<span
			class="dot"
			:class="[
				toneOf(connection),
				{ pulse: connection === 'CONNECTING' },
			]"
		/>
		<span class="label">{{ humanize(connection) }}</span>
	</span>
</template>
