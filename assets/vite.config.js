import tailwindcss from "@tailwindcss/vite";
import vue from "@vitejs/plugin-vue";
import {defineConfig} from "vite";

export default defineConfig({
    base: "/app/",
    plugins: [vue(), tailwindcss()],
    build: {
        outDir: "../build/generated/vite/spa",
        emptyOutDir: true
    }
});
