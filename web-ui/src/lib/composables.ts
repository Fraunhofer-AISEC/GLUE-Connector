import { computed, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import type { Tabs } from "./tabs";

export const now = ref(Date.now());
setInterval(() => (now.value = Date.now()), 30_000);

export function useQueryParam(name: string, fallback = "") {
	const route = useRoute();
	const router = useRouter();
	return computed({
		get: () => {
			const value = route.query[name];
			return typeof value === "string" ? value : fallback;
		},
		set: (value: string) =>
			router.replace({
				query: {
					...route.query,
					[name]: value === fallback ? undefined : value,
				},
			}),
	});
}

export function useList<T>(
	source: () => T[],
	search: (item: T) => (string | undefined)[],
	tabs: Tabs<T> = {},
) {
	const tab = useQueryParam("tab", Object.keys(tabs)[0]);
	const query = useQueryParam("q");

	const rows = computed(() => {
		const inTab = tabs[tab.value]?.match ?? (() => true);
		const needle = query.value.trim().toLowerCase();
		const matchesSearch = (item: T) =>
			!needle ||
			search(item).some((value) => value?.toLowerCase().includes(needle));
		return source().filter((item) => inTab(item) && matchesSearch(item));
	});

	return {
		tab,
		tabs: computed(() =>
			Object.entries(tabs).map(([id, { label, match }]) => ({
				id,
				label,
				count: source().filter(match).length,
			})),
		),
		query,
		rows,
	};
}
