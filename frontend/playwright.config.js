import {defineConfig} from "@playwright/test";

const baseURL = "http://127.0.0.1:4180";

export default defineConfig({
    testDir: "./browser",
    outputDir: "../build/browser-results",
    use: {baseURL, trace: "retain-on-failure"},
    webServer: {
        command: "node browser/start-app.js",
        url: baseURL,
        env: {
            PORT: new URL(baseURL).port,
            MICRONAUT_SERVER_HOST: "127.0.0.1",
            PRESSWERK_DEFAULT_LOCALE: "en",
            PRESSWERK_CURRENCY: "USD"
        },
        gracefulShutdown: {signal: "SIGTERM", timeout: 5000}
    }
});
