import { reactive, ref } from "vue";
import type { ConnectionStatus, State, Tone } from "./model";

const SOCKET_URL = new URL("/ui/ws", location.href.replace(/^http/, "ws"));
const RECONNECT_DELAY = 3_000;

export const state = reactive({} as State);
export const loaded = ref(false);
export const connection = ref<ConnectionStatus>("DISCONNECTED");
export const toasts = ref<{ id: number; message: string; tone: Tone }[]>([]);
export const readOnly = true;

let nextToastId = 0;

export function connect() {
	const socket = new WebSocket(SOCKET_URL);
	connection.value = "CONNECTING";
	socket.onopen = () => {
		connection.value = "CONNECTED";
	};
	socket.onmessage = ({ data }) => {
		Object.assign(state, JSON.parse(data) as State);
		loaded.value = true;
	};
	socket.onclose = () => {
		connection.value = "DISCONNECTED";
		setTimeout(connect, RECONNECT_DELAY);
	};
}

export function notify(message: string, tone: Tone = "info") {
	const id = nextToastId++;
	toasts.value.push({ id, message, tone });
	setTimeout(
		() => (toasts.value = toasts.value.filter((toast) => toast.id !== id)),
		5000,
	);
}

export function sendCommand(command: string, payload?: unknown) {
	console.info("Actions are not supported yet, dropping", command, payload);
	notify(`"${command}" is not supported yet.`, "warning");
}

export const byId = <T extends { id: string }>(items: T[], id: unknown) =>
	items.find((item) => item.id === id);
