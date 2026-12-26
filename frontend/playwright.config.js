import {defineConfig} from "@playwright/test";

const baseURL = "http://127.0.0.1:4180";

export default defineConfig({
    testDir: "./browser",
    outputDir: "../build/browser-results",
    use: {baseURL, trace: "retain-on-failure"},
    webServer: {
        command: "node browser/start-app.js",
        url: `${baseURL}/client-config`,
        timeout: 300_000,
        env: {
            PRESSWERK_BIND: new URL(baseURL).host,
            GRAPHQL_PATH: "/graphql",
            PRESSWERK_DEFAULT_LOCALE: "en",
            PRESSWERK_CURRENCY: "USD"
        },
        gracefulShutdown: {signal: "SIGTERM", timeout: 30_000}
    }
});
