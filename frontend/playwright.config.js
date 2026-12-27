import {defineConfig} from "@playwright/test";

const baseURL = "http://127.0.0.1:4180";

export default defineConfig({
    testDir: "./browser",
    outputDir: "../build/browser-results",
    use: {baseURL, trace: "retain-on-failure"},
    webServer: {
        command: "node browser/start-app.js",
        url: baseURL,
        timeout: 300_000,
        env: {
            PRESSWERK_BIND: new URL(baseURL).host,
            PRESSWERK_PUBLIC_ORIGIN: "",
            VITE_DEFAULT_LANGUAGES: "fr, en, de",
            VITE_DEFAULT_CURRENCY: "USD"
        },
        gracefulShutdown: {signal: "SIGTERM", timeout: 30_000}
    }
});
