<script setup lang="ts">
import StatusBadge from "./StatusBadge.vue";
import type { TreeNode } from "./types";

defineProps<{ nodes: TreeNode[] }>();
</script>

<template>
	<ul class="tree">
		<li v-for="(node, index) in nodes" :key="index">
			<span class="row">
				<strong
					v-if="node.current || !node.to"
					:aria-current="node.current ? 'true' : undefined"
					>{{ node.label }}</strong
				>
				<RouterLink v-else :to="node.to">{{ node.label }}</RouterLink>
				<StatusBadge v-if="node.status" :value="node.status" />
			</span>
			<TreeList v-if="node.children.length" :nodes="node.children" />
		</li>
	</ul>
</template>

<style scoped>
.tree {
	display: grid;
	gap: var(--space-2);
	padding: 0;
	list-style: none;
}

.tree .tree {
	margin: var(--space-2) 0 0 var(--space-2);
	padding-left: var(--space-4);
	border-left: 2px solid var(--color-border);
}
</style>
