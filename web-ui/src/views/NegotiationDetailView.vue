<script setup lang="ts">
import { computed } from "vue";
import { useRoute } from "vue-router";
import type { NegotiationState } from "../api/model";
import { byId, state } from "../api/store";
import BaseCard from "../components/BaseCard.vue";
import IdChip from "../components/IdChip.vue";
import KeyValueList from "../components/KeyValueList.vue";
import PageHeader from "../components/PageHeader.vue";
import PolicyViewer from "../components/PolicyViewer.vue";
import StatusBadge from "../components/StatusBadge.vue";
import StepIndicator from "../components/StepIndicator.vue";
import { formatDate, humanize, shortId } from "../lib/format";
import { contractOf } from "../lib/lineage";
import { links } from "../lib/links";

const route = useRoute();
const negotiation = computed(() => byId(state.negotiations, route.params.id));
const contract = computed(
	() => negotiation.value && contractOf(negotiation.value),
);

// Only the current state is known, so a terminated negotiation shows no progress
const flow: NegotiationState[] = [
	"REQUESTED",
	"OFFERED",
	"ACCEPTED",
	"AGREED",
	"VERIFIED",
	"FINALIZED",
];
</script>

<template>
	<template v-if="negotiation">
		<PageHeader
			:title="`Negotiation ${shortId(negotiation.id)}`"
			:back="{ label: 'Negotiations', to: { name: 'negotiations' } }"
		>
			<template #badges>
				<StatusBadge :value="negotiation.state" />
				<StatusBadge :value="negotiation.role" />
			</template>
		</PageHeader>

		<StepIndicator
			:steps="flow.map(humanize)"
			:current="
				negotiation.state === 'FINALIZED'
					? flow.length
					: flow.indexOf(negotiation.state)
			"
			:failed="
				negotiation.state === 'TERMINATED' ? 'Terminated' : undefined
			"
		/>
		<p v-if="negotiation.state === 'TERMINATED'" class="callout danger">
			Terminated: {{ negotiation.failureReason ?? "no reason given" }}.
		</p>
		<p
			v-else-if="negotiation.state === 'FINALIZED'"
			class="callout success"
		>
			Finalized. The agreement is stored as a contract.
		</p>

		<div class="grid">
			<BaseCard title="Details">
				<KeyValueList
					:items="{
						'Our process ID': negotiation.id,
						'Peer process ID': negotiation.peerPid,
						Peer: negotiation.peer ?? 'Not identified yet',
						'Peer URL': negotiation.peerUrl,
						'Callback URL': negotiation.callbackUrl,
						Started: formatDate(negotiation.startedAt),
					}"
					:code="[
						'Our process ID',
						'Peer process ID',
						...(negotiation.peer ? ['Peer'] : []),
						'Peer URL',
						'Callback URL',
					]"
				>
					<template v-if="contract">
						<dt>Contract</dt>
						<dd>
							<IdChip
								:value="contract.id"
								:to="links.contract(contract.id)"
							/>
						</dd>
					</template>
				</KeyValueList>
			</BaseCard>
		</div>

		<BaseCard
			v-if="negotiation.policy"
			:title="
				negotiation.policy.type === 'Agreement'
					? 'Agreed terms'
					: 'Offered terms'
			"
		>
			<PolicyViewer :policy="negotiation.policy" />
		</BaseCard>
	</template>
	<p v-else class="empty">Negotiation not found.</p>
</template>
