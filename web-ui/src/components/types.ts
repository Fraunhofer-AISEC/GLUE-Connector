import type { RouteLocationRaw } from "vue-router";

export type CellType = "badge" | "time" | "id" | "code";

export interface Column<T> {
	key: string;
	label: string;
	value?: (row: T) => unknown;
	type?: CellType;
	// Gets the cell's text, which is the ID for "id" cells
	to?: (value: string, row: T) => RouteLocationRaw | undefined;
	sortable?: boolean;
}

export interface Tab {
	id: string;
	label: string;
	count?: number;
}

export interface FlowNode {
	title: string;
	subtitle?: string;
	status?: string;
}

export interface TreeNode {
	label: string;
	status?: string;
	to?: RouteLocationRaw;
	current?: boolean;
	children: TreeNode[];
}
