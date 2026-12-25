import tailwindcss from "@tailwindcss/vite";
import vue from "@vitejs/plugin-vue";
import {defineConfig} from "vite";

const backend = `http://127.0.0.1:${process.env.PORT || "4000"}`;
const graphqlPath = process.env.GRAPHQL_PATH || "/graphql";

export default defineConfig({
    plugins: [vue(), tailwindcss()],
    server: {
        host: "127.0.0.1",
        port: Number(process.env.VITE_PORT || 5173),
        strictPort: true,
        fs: {allow: [".", "../src/main/resources"]},
        proxy: {
            "/client-config": backend,
            [graphqlPath]: backend,
            "/locale": backend
        }
    },
    build: {
        outDir: "../build/generated/vite/spa",
        emptyOutDir: true
    }
});
