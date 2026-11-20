import type { Pipeline, Policy, Port, Tone } from "../api/model";

export const humanize = (value: string) =>
	value.charAt(0).toUpperCase() +
	value.slice(1).toLowerCase().replaceAll("_", " ");

const toneGroups: Record<Exclude<Tone, "neutral">, string[]> = {
	success: [
		"CONNECTED",
		"ENABLED",
		"FINALIZED",
		"HEALTHY",
		"RUNNING",
		"STARTED",
	],
	info: ["ACCEPTED", "AGREED", "OFFERED", "REQUESTED", "VERIFIED"],
	warning: ["CONNECTING"],
	danger: ["DISABLED", "DISCONNECTED", "DOWN", "STOPPED", "TERMINATED"],
};

const tones = new Map(
	Object.entries(toneGroups).flatMap(([tone, values]) =>
		values.map((value) => [value, tone as Tone] as const),
	),
);

export const toneOf = (value: string): Tone => tones.get(value) ?? "neutral";

export const shortId = (id: string) =>
	/^(?:urn:uuid:)?([0-9a-f-]{16,})$/i.exec(id)?.[1]?.slice(0, 8) ??
	/^https?:\/\/[^/]+\/(.+)$/.exec(id)?.[1] ??
	id;

export const shortHash = (hash: string) =>
	hash.replace(/^(sha256:)?([0-9a-f]{12})[0-9a-f]+$/i, "$1$2…");

export const imageName = (image: string) => image.split("/").at(-1) ?? image;

const dateFormat = new Intl.DateTimeFormat(undefined, {
	dateStyle: "medium",
	timeStyle: "short",
});

export const formatDate = (iso: string) => dateFormat.format(new Date(iso));

const units = [
	["year", 31_536_000],
	["month", 2_592_000],
	["day", 86_400],
	["hour", 3_600],
	["minute", 60],
	["second", 1],
] as const;

const largestUnit = (seconds: number) =>
	units.find(([, size]) => Math.abs(seconds) >= size) ?? units[5];
const relativeFormat = new Intl.RelativeTimeFormat("en", { numeric: "auto" });

export function relativeTime(iso: string, now = Date.now()) {
	const seconds = (Date.parse(iso) - now) / 1000;
	if (Math.abs(seconds) < 45) return "just now";
	const [unit, size] = largestUnit(seconds);
	return relativeFormat.format(Math.round(seconds / size), unit);
}

export function duration(from: string) {
	const seconds = Math.max(0, (Date.now() - Date.parse(from)) / 1000);
	const [unit, size] = largestUnit(seconds);
	return new Intl.NumberFormat("en", {
		style: "unit",
		unit,
		unitDisplay: "long",
	}).format(Math.floor(seconds / size));
}

const formatPort = (port: Port) =>
	`${port.containerPort}/${port.protocol} → ${port.hostAddress}`;

export const formatPorts = (ports: Port[] = []) =>
	ports.map(formatPort).join(", ");

export const runningContainers = (pipeline: Pipeline) =>
	pipeline.containers.filter((container) => container.status !== "DOWN")
		.length;

// Derived from the containers, as the connector has no pipeline status of its own
export function pipelineStatus(pipeline: Pipeline) {
	const running = runningContainers(pipeline);
	if (running === pipeline.containers.length) return "RUNNING";
	return running ? "DEGRADED" : "STOPPED";
}

const unique = (values: string[]) => [...new Set(values)];

export const targetsOf = (policy: Policy) =>
	unique(policy.rules.map((rule) => shortId(rule.target)));

export const actionsOf = (policy: Policy) =>
	unique(policy.rules.map((rule) => rule.action.label));
