// Mirrors the server's de.fraunhofer.aisec.glue.ui package (UIModel.kt), so keep both in sync.

export type Tone = "neutral" | "info" | "success" | "warning" | "danger";
export type Role = "PROVIDER" | "CONSUMER";
export type ConnectionStatus = "CONNECTED" | "CONNECTING" | "DISCONNECTED";

export interface Labeled {
	iri: string;
	label: string;
}

export interface PipelineSpec {
	atlsProxyIn?: { mode: string; next?: string };
	atlsProxyOut?: { mode: string; next?: string };
	containers: { image: string; hash: string; allowNetwork: boolean }[];
}

export interface Rule {
	kind: "PERMISSION" | "PROHIBITION" | "OBLIGATION";
	action: Labeled;
	target: string;
	assigner?: string;
	assignee?: string;
	constraints: string[];
	duties: {
		action: Labeled;
		pipeline?: PipelineSpec;
		placeholders?: string[];
	}[];
}

export interface Policy {
	uid: string;
	type: "Offer" | "Agreement";
	rules: Rule[];
	raw: unknown;
}

export type NegotiationState =
	| "INITIAL"
	| "REQUESTED"
	| "OFFERED"
	| "ACCEPTED"
	| "AGREED"
	| "VERIFIED"
	| "FINALIZED"
	| "TERMINATED";

export interface Negotiation {
	id: string;
	role: Role;
	peer?: string;
	peerUrl: string;
	peerPid: string;
	callbackUrl: string;
	state: NegotiationState;
	startedAt: string;
	failureReason?: string;
	policy?: Policy;
}

export interface Contract {
	id: string;
	policy: Policy;
}

export interface Port {
	containerPort: number;
	hostAddress: string;
	protocol: string;
}

export interface Container {
	name: string;
	ipAddresses: string[];
	ports: Port[];
	status: "DOWN" | "STARTED" | "HEALTHY";
	pid?: number;
	exitCode?: number;
}

export interface Pipeline {
	id: string;
	contractId: string;
	targetId: string;
	backend: string;
	containers: Container[];
	parameters: { key: string; value: string }[];
	followUpContracts: { peer: string; contractId: string }[];
	remotePipelineIds: string[];
}

export interface RemotePipeline {
	id: string;
	remoteId: string;
	peer: string;
	contractId: string;
	targetId: string;
	action: string;
	ports: Port[];
}

export interface SystemInfo {
	name: string;
	identity: string;
	publicUrl: string;
	startedAt: string;
	edcMode: "NONE" | "COMPAT";
	atls: {
		enabled: boolean;
		cmcAddress: string;
		caCertPath: string;
		proxyImage: string;
		proxyHash: string;
	};
	docker: { publicHostname: string };
}

export interface State {
	system: SystemInfo;
	negotiations: Negotiation[];
	contracts: Contract[];
	pipelines: Pipeline[];
	remotePipelines: RemotePipeline[];
}
