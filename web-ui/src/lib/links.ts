import type { RouteLocationRaw } from "vue-router";

export const contractKey = (id: string) =>
	btoa(id).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");

export const links = {
	negotiation: (id: string): RouteLocationRaw => ({
		name: "negotiation",
		params: { id },
	}),
	contract: (id: string): RouteLocationRaw => ({
		name: "contract",
		params: { key: contractKey(id) },
	}),
	pipeline: (id: string): RouteLocationRaw => ({
		name: "pipeline",
		params: { id },
	}),
	remotePipeline: (id: string): RouteLocationRaw => ({
		name: "remote-pipelines",
		query: { id },
	}),
};
