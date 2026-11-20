<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { useRoute } from "vue-router";
import type { Tone } from "../api/model";
import { byId, sendCommand, state } from "../api/store";
import BaseCard from "../components/BaseCard.vue";
import KeyValueList from "../components/KeyValueList.vue";
import PageHeader from "../components/PageHeader.vue";
import StepIndicator from "../components/StepIndicator.vue";

interface Issue {
	tone: Tone;
	text: string;
}

const route = useRoute();
const source = byId(state.negotiations, route.query.from);
const scheme = state.system.atls.enabled ? "https" : "http";
const glue = (term: string) => `http://fhg.de/glue/${term}`;

const stepLabels = ["Peer", "Policy", "Local pipeline", "Review"];
const step = ref(0);

const form = reactive({
	peer: source?.peerUrl ?? "",
	policy: source?.policy ? JSON.stringify(source.policy.raw, null, 2) : "",
	withPipeline: false,
	endpoints: [{ listen: "0.0.0.0:8080", next: "" }],
	containers: [{ image: "", hash: "", allowNetwork: false }],
});

const parsedPolicy = computed(() => {
	try {
		return JSON.parse(form.policy) as Record<string, unknown> | null;
	} catch {
		return null;
	}
});

const peerIssues = computed((): Issue[] => {
	if (!/^https?:\/\/[^/\s]+/.test(form.peer)) {
		return [
			{
				tone: "danger",
				text: `Enter the peer's URL, for example ${scheme}://peer:8444.`,
			},
		];
	}
	return scheme === "https" && form.peer.startsWith("http://")
		? [
				{
					tone: "warning",
					text: "ATLS is enabled, so peers are normally reached via https.",
				},
			]
		: [];
});

const policyIssues = computed((): Issue[] => {
	if (!parsedPolicy.value) {
		const text = form.policy.trim()
			? "The policy is not valid JSON."
			: "Paste a policy.";
		return [{ tone: "danger", text }];
	}
	const issues: Issue[] = [];
	if (!parsedPolicy.value["@id"])
		issues.push({ tone: "danger", text: "The policy needs an @id." });
	if (form.policy.includes("${")) {
		issues.push({
			tone: "warning",
			text: "The policy contains unresolved ${…} placeholders.",
		});
	}
	return issues;
});

const pipelineIssues = computed((): Issue[] =>
	form.withPipeline &&
	form.containers.some((container) => !container.image || !container.hash)
		? [
				{
					tone: "danger",
					text: "Every container needs an image and a hash.",
				},
			]
		: [],
);

const issues = computed(
	() =>
		[peerIssues.value, policyIssues.value, pipelineIssues.value][
			step.value
		] ?? [],
);
const blocked = computed(() =>
	issues.value.some((issue) => issue.tone === "danger"),
);

const request = computed(() => ({
	peer: form.peer,
	contractRequest: parsedPolicy.value,
	localPipeline: form.withPipeline
		? {
				"@type": glue("ContainerPipeline"),
				[glue("atlsProxyOut")]: {
					"@type": glue("AtlsProxyConfiguration"),
					[glue("proxyMode")]: "client",
					[glue("proxyEndpoint")]: form.endpoints.map((endpoint) => ({
						"@type": glue("AtlsProxyEndpoint"),
						[glue("listenEndpoint")]: endpoint.listen,
						[glue("nextEndpoint")]: endpoint.next,
					})),
				},
				[glue("container")]: form.containers.map((container) => ({
					"@type": glue("Container"),
					[glue("image")]: container.image,
					[glue("hash")]: container.hash,
					[glue("allowNetwork")]: container.allowNetwork,
				})),
			}
		: undefined,
}));

function submit() {
	sendCommand("start negotiation", request.value);
}
</script>

<template>
	<PageHeader
		title="Start negotiation"
		subtitle="Propose a contract to a peer connector."
		:back="{ label: 'Negotiations', to: { name: 'negotiations' } }"
	/>
	<StepIndicator :steps="stepLabels" :current="step" />

	<BaseCard :title="stepLabels[step]">
		<template v-if="step === 0">
			<label class="field">
				<span>Peer URL</span>
				<input
					v-model.trim="form.peer"
					:placeholder="`${scheme}://peer:8444`"
				/>
			</label>
		</template>

		<template v-else-if="step === 1">
			<label class="field">
				<span>Policy (ODRL, JSON-LD)</span>
				<textarea
					v-model="form.policy"
					class="mono"
					rows="18"
					spellcheck="false"
				/>
			</label>
		</template>

		<template v-else-if="step === 2">
			<label class="checkbox">
				<input v-model="form.withPipeline" type="checkbox" />
				Start a local pipeline once the contract is finalized
			</label>
			<template v-if="form.withPipeline">
				<fieldset>
					<legend>ATLS client endpoints</legend>
					<div
						v-for="(endpoint, index) in form.endpoints"
						:key="index"
						class="editor-row"
					>
						<label class="field">
							<span>Listen on</span>
							<input v-model.trim="endpoint.listen" />
						</label>
						<label class="field">
							<span>Next connector</span>
							<input
								v-model.trim="endpoint.next"
								placeholder="peer:8444"
							/>
						</label>
						<button
							type="button"
							class="secondary"
							:disabled="form.endpoints.length === 1"
							@click="form.endpoints.splice(index, 1)"
						>
							Remove
						</button>
					</div>
					<button
						type="button"
						class="secondary"
						@click="form.endpoints.push({ listen: '', next: '' })"
					>
						Add endpoint
					</button>
				</fieldset>
				<fieldset>
					<legend>Containers</legend>
					<div
						v-for="(container, index) in form.containers"
						:key="index"
						class="editor-row"
					>
						<label class="field">
							<span>Image</span>
							<input
								v-model.trim="container.image"
								placeholder="registry:5000/proxy:latest"
							/>
						</label>
						<label class="field">
							<span>Hash</span>
							<input
								v-model.trim="container.hash"
								class="mono"
								placeholder="sha256:…"
							/>
						</label>
						<label class="checkbox">
							<input
								v-model="container.allowNetwork"
								type="checkbox"
							/>
							Network
						</label>
						<button
							type="button"
							class="secondary"
							:disabled="form.containers.length === 1"
							@click="form.containers.splice(index, 1)"
						>
							Remove
						</button>
					</div>
					<button
						type="button"
						class="secondary"
						@click="
							form.containers.push({
								image: '',
								hash: '',
								allowNetwork: false,
							})
						"
					>
						Add container
					</button>
				</fieldset>
			</template>
		</template>

		<template v-else>
			<KeyValueList
				:items="{
					Peer: form.peer,
					Policy: String(parsedPolicy?.['@id'] ?? ''),
					'Local pipeline': form.withPipeline
						? `${form.containers.length} container(s)`
						: 'None',
				}"
			/>
			<details>
				<summary>Request body</summary>
				<pre>{{ JSON.stringify(request, null, 2) }}</pre>
			</details>
		</template>

		<p
			v-for="issue in issues"
			:key="issue.text"
			class="callout"
			:class="issue.tone"
		>
			{{ issue.text }}
		</p>

		<div class="row">
			<button
				v-if="step > 0"
				type="button"
				class="secondary"
				@click="step--"
			>
				Back
			</button>
			<button
				v-if="step < stepLabels.length - 1"
				type="button"
				:disabled="blocked"
				@click="step++"
			>
				Next
			</button>
			<button v-else type="button" @click="submit">
				Start negotiation
			</button>
		</div>
	</BaseCard>
</template>

<style scoped>
.editor-row {
	display: flex;
	flex-wrap: wrap;
	align-items: flex-end;
	gap: var(--space-3);
}

.editor-row .field {
	flex: 1 1 14rem;
}

.editor-row .checkbox {
	padding-bottom: var(--space-2);
}

fieldset > button {
	justify-self: start;
}

summary {
	cursor: pointer;
	margin-bottom: var(--space-2);
}
</style>
