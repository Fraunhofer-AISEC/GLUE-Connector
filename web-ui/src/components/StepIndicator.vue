<script setup lang="ts">
// With failed set, every step is skipped and failed follows as the last one
const props = defineProps<{
	steps: string[];
	current: number;
	failed?: string;
}>();

const stateOf = (index: number) => {
	if (props.failed) return "skipped";
	if (index < props.current) return "done";
	return index === props.current ? "current" : undefined;
};
</script>

<template>
	<ol class="steps">
		<li
			v-for="(step, index) in steps"
			:key="index"
			:class="stateOf(index)"
			:aria-current="stateOf(index) === 'current' ? 'step' : undefined"
		>
			{{ step }}
		</li>
		<li v-if="failed" class="failed">{{ failed }}</li>
	</ol>
</template>

<style scoped>
.steps {
	display: flex;
	flex-wrap: wrap;
	gap: var(--space-3) var(--space-6);
	padding: 0;
	list-style: none;
	counter-reset: step;
}

li {
	display: flex;
	align-items: center;
	gap: var(--space-2);
	color: var(--color-text-muted);
	counter-increment: step;
}

li::before {
	content: counter(step);
	display: grid;
	place-items: center;
	width: 1.75rem;
	height: 1.75rem;
	border: 2px solid var(--color-border-strong);
	border-radius: 50%;
	font-size: var(--font-size-sm);
	font-weight: var(--font-weight-medium);
}

.done,
.current,
.failed {
	color: var(--color-text);
}

.current {
	font-weight: var(--font-weight-bold);
}

.done::before {
	content: "✓";
	border-color: var(--color-primary-strong);
	background: var(--color-primary-strong);
	color: var(--color-on-primary);
}

.current::before {
	border-color: var(--color-primary);
}

.skipped::before {
	border-style: dashed;
}

.failed::before {
	content: "✕";
	border-color: var(--color-danger);
	background: var(--color-danger);
	color: var(--color-on-danger);
}
</style>
