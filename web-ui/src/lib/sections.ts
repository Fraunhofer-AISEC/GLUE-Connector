import {
	Handshake,
	LayoutDashboard,
	Network,
	ScrollText,
	Settings,
	Workflow,
} from "@lucide/vue";
import { computed } from "vue";
import { useRoute } from "vue-router";

export const sections = [
	{ name: "overview", label: "Overview", icon: LayoutDashboard },
	{ name: "negotiations", label: "Negotiations", icon: Handshake },
	{ name: "contracts", label: "Contracts", icon: ScrollText },
	{ name: "pipelines", label: "Pipelines", icon: Workflow },
	{ name: "remote-pipelines", label: "Remote pipelines", icon: Network },
	{ name: "system", label: "System", icon: Settings },
];

export function useSection() {
	const route = useRoute();
	return computed(() =>
		sections.find(
			(section) => section.name === (route.meta.section ?? route.name),
		),
	);
}
