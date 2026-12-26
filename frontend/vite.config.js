import {readFileSync} from "node:fs";
import {parseEnv} from "node:util";
import tailwindcss from "@tailwindcss/vite";
import vue from "@vitejs/plugin-vue";
import {defineConfig} from "vite";

const backend = `http://127.0.0.1:${process.env.PORT || "4000"}`;
const {version} = parseEnv(readFileSync(new URL("../gradle.properties", import.meta.url), "utf8"));
if (!version) {
    throw new Error("Missing version in gradle.properties");
}

export default defineConfig({
    plugins: [vue(), tailwindcss()],
    define: {"import.meta.env.PRESSWERK_VERSION": JSON.stringify(version)},
    optimizeDeps: {
        // Vite must transform the Monaco worker imports instead of prebundling them.
        exclude: ["@graphiql/react/setup-workers/vite"]
    },
    build: {
        rolldownOptions: {
            input: ["index.html", "graphiql.html"]
        }
    },
    server: {
        host: "127.0.0.1",
        port: Number(process.env.VITE_PORT || 5173),
        strictPort: true,
        fs: {allow: [".", "../src/main/resources"]},
        proxy: {
            "/graphql": {
                target: backend,
                headers: {"X-Forwarded-Proto": "http"}
            }
        }
    }
});
