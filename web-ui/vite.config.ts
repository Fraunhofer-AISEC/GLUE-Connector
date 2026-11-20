import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";

export default defineConfig({
	base: "./",
	plugins: [vue()],
	server: {
		proxy: { "/ui/ws": { target: "http://localhost:8080", ws: true } },
	},
});
