import type { Negotiation } from "../api/model";

export type Tabs<T> = Record<
	string,
	{ label: string; match: (item: T) => boolean }
>;

const ended = (negotiation: Negotiation) =>
	negotiation.state === "FINALIZED" || negotiation.state === "TERMINATED";

export const negotiationTabs: Tabs<Negotiation> = {
	active: { label: "Active", match: (negotiation) => !ended(negotiation) },
	completed: {
		label: "Completed",
		match: (negotiation) => negotiation.state === "FINALIZED",
	},
	failed: {
		label: "Failed",
		match: (negotiation) => negotiation.state === "TERMINATED",
	},
	all: { label: "All", match: () => true },
};
