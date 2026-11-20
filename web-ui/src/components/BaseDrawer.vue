<script setup lang="ts">
import { X } from "@lucide/vue";
import { useTemplateRef, watch } from "vue";

defineProps<{ title: string }>();
const open = defineModel<boolean>("open", { required: true });
const dialog = useTemplateRef<HTMLDialogElement>("dialog");

watch([open, dialog], ([isOpen, element]) => {
	if (isOpen && !element?.open) element?.showModal();
	if (!isOpen) element?.close();
});
</script>

<template>
	<dialog
		ref="dialog"
		:aria-label="title"
		@close="open = false"
		@click.self="open = false"
	>
		<div class="panel">
			<header>
				<h2>{{ title }}</h2>
				<button
					type="button"
					class="icon"
					aria-label="Close"
					@click="open = false"
				>
					<X :size="18" />
				</button>
			</header>
			<div v-if="open" class="body">
				<slot />
			</div>
		</div>
	</dialog>
</template>

<style scoped>
dialog {
	width: min(34rem, 100%);
	height: 100%;
	max-height: none;
	margin: 0 0 0 auto;
	padding: 0;
	border: 1px solid var(--color-border);
	background: var(--color-surface);
	box-shadow: var(--shadow);
	color: var(--color-text);
}

dialog::backdrop {
	background: rgb(0 0 0 / 40%);
}

.panel {
	display: flex;
	flex-direction: column;
	height: 100%;
}

header {
	display: flex;
	flex-wrap: wrap;
	align-items: center;
	justify-content: space-between;
	gap: var(--space-3);
	padding: var(--space-4) var(--space-6);
	border-bottom: 1px solid var(--color-border);
}

h2 {
	font-size: var(--font-size-lg);
}

.body {
	display: grid;
	flex: 1;
	align-content: start;
	gap: var(--space-4);
	padding: var(--space-6);
	overflow-y: auto;
}
</style>
