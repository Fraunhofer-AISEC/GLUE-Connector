import { createRouter, createWebHashHistory } from "vue-router";
import { readOnly } from "./api/store";

declare module "vue-router" {
	interface RouteMeta {
		title: string;
		section?: string;
		disabled?: boolean;
	}
}

export const router = createRouter({
	history: createWebHashHistory(),
	routes: [
		{
			path: "/",
			name: "overview",
			component: () => import("./views/OverviewView.vue"),
			meta: { title: "Overview" },
		},
		{
			path: "/negotiations",
			name: "negotiations",
			component: () => import("./views/NegotiationsView.vue"),
			meta: { title: "Negotiations" },
		},
		{
			path: "/negotiations/new",
			name: "negotiation-new",
			component: () => import("./views/NegotiationWizardView.vue"),
			meta: {
				title: "Start negotiation",
				section: "negotiations",
				disabled: readOnly,
			},
		},
		{
			path: "/negotiations/:id",
			name: "negotiation",
			component: () => import("./views/NegotiationDetailView.vue"),
			meta: { title: "Negotiation", section: "negotiations" },
		},
		{
			path: "/contracts",
			name: "contracts",
			component: () => import("./views/ContractsView.vue"),
			meta: { title: "Contracts" },
		},
		{
			path: "/contracts/:key",
			name: "contract",
			component: () => import("./views/ContractDetailView.vue"),
			meta: { title: "Contract", section: "contracts" },
		},
		{
			path: "/pipelines",
			name: "pipelines",
			component: () => import("./views/PipelinesView.vue"),
			meta: { title: "Pipelines" },
		},
		{
			path: "/pipelines/:id",
			name: "pipeline",
			component: () => import("./views/PipelineDetailView.vue"),
			meta: { title: "Pipeline", section: "pipelines" },
		},
		{
			path: "/remote-pipelines",
			name: "remote-pipelines",
			component: () => import("./views/RemotePipelinesView.vue"),
			meta: { title: "Remote pipelines" },
		},
		{
			path: "/system",
			name: "system",
			component: () => import("./views/SystemView.vue"),
			meta: { title: "System" },
		},
		{
			path: "/:path(.*)*",
			name: "not-found",
			component: () => import("./views/NotFoundView.vue"),
			meta: { title: "Not found" },
		},
	],
	scrollBehavior: (to, from) => (to.path === from.path ? false : { top: 0 }),
});

router.beforeEach((to) =>
	to.meta.disabled
		? { name: "not-found", params: { path: to.path.slice(1).split("/") } }
		: true,
);
