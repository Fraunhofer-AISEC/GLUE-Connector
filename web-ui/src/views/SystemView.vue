<script setup lang="ts">
import { computed } from "vue";
import { state } from "../api/store";
import BaseCard from "../components/BaseCard.vue";
import KeyValueList from "../components/KeyValueList.vue";
import PageHeader from "../components/PageHeader.vue";
import StatusBadge from "../components/StatusBadge.vue";
import { duration, formatDate, humanize } from "../lib/format";

const system = computed(() => state.system);
</script>

<template>
	<PageHeader title="System" subtitle="Configuration of this connector." />
	<div class="grid">
		<BaseCard title="Connector">
			<KeyValueList
				:items="{
					Identity: system.identity,
					'Public URL': system.publicUrl,
					Started: formatDate(system.startedAt),
					Uptime: duration(system.startedAt),
					'EDC compatibility': humanize(system.edcMode),
				}"
				:code="['Identity', 'Public URL']"
			/>
		</BaseCard>
		<BaseCard title="ATLS">
			<template #actions>
				<StatusBadge
					:value="system.atls.enabled ? 'ENABLED' : 'DISABLED'"
				/>
			</template>
			<KeyValueList
				:items="{
					'CMC address': system.atls.cmcAddress,
					'CA certificates': system.atls.caCertPath,
					'Proxy image': system.atls.proxyImage,
					'Proxy hash': system.atls.proxyHash,
				}"
				:code="[
					'CMC address',
					'CA certificates',
					'Proxy image',
					'Proxy hash',
				]"
			/>
		</BaseCard>
		<BaseCard title="Docker">
			<KeyValueList
				:items="{ 'Public hostname': system.docker.publicHostname }"
				:code="['Public hostname']"
			/>
		</BaseCard>
	</div>
</template>
