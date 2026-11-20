<script setup lang="ts">
import { ref } from "vue";
import type { PipelineSpec, Policy } from "../api/model";
import { imageName, shortHash, shortId } from "../lib/format";
import BaseTabs from "./BaseTabs.vue";
import FlowChain from "./FlowChain.vue";
import StatusBadge from "./StatusBadge.vue";
import type { FlowNode } from "./types";

defineProps<{ policy: Policy }>();

const view = ref("summary");
const views = [
	{ id: "summary", label: "Summary" },
	{ id: "raw", label: "JSON-LD" },
];

const specNodes = (spec: PipelineSpec): FlowNode[] => [
	...(spec.atlsProxyIn
		? [{ title: "ATLS in", subtitle: spec.atlsProxyIn.mode }]
		: []),
	...spec.containers.map((container) => ({
		title: imageName(container.image),
		subtitle: shortHash(container.hash),
	})),
	...(spec.atlsProxyOut
		? [
				{
					title: "ATLS out",
					subtitle: [spec.atlsProxyOut.mode, spec.atlsProxyOut.next]
						.filter(Boolean)
						.join(" → "),
				},
			]
		: []),
];
</script>

<template>
	<BaseTabs v-model="view" :tabs="views" />
	<div v-if="view === 'summary'" class="rules">
		<article
			v-for="(rule, index) in policy.rules"
			:key="index"
			class="rule"
		>
			<header class="row">
				<StatusBadge :value="rule.kind" />
				<strong :title="rule.action.iri">{{
					rule.action.label
				}}</strong>
				<code :title="rule.target">{{ shortId(rule.target) }}</code>
			</header>
			<p class="muted">
				{{ rule.assigner ?? "Any assigner" }} →
				{{ rule.assignee ?? "any assignee" }}
			</p>
			<ul v-if="rule.constraints.length">
				<li v-for="constraint in rule.constraints" :key="constraint">
					{{ constraint }}
				</li>
			</ul>
			<section
				v-for="(duty, dutyIndex) in rule.duties"
				:key="dutyIndex"
				class="duty"
			>
				<strong :title="duty.action.iri"
					>Duty: {{ duty.action.label }}</strong
				>
				<FlowChain
					v-if="duty.pipeline"
					:nodes="specNodes(duty.pipeline)"
				/>
				<p v-if="duty.placeholders" class="row">
					Placeholders:
					<code v-for="key in duty.placeholders" :key="key">{{
						key
					}}</code>
				</p>
			</section>
		</article>
	</div>
	<pre v-else>{{ JSON.stringify(policy.raw, null, 2) }}</pre>
</template>

<style scoped>
.rules {
	display: grid;
	gap: var(--space-4);
}

.rule {
	display: grid;
	gap: var(--space-3);
	padding: var(--space-4);
	border: 1px solid var(--color-border);
	border-radius: var(--radius);
}

.rule ul {
	padding-left: 1.25rem;
}

.duty {
	display: grid;
	gap: var(--space-3);
	padding-left: var(--space-4);
	border-left: 3px solid var(--color-primary);
}

pre {
	max-height: 32rem;
}
</style>
