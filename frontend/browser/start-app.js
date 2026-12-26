import {spawn, spawnSync} from "node:child_process";
import {randomUUID} from "node:crypto";

const project = `presswerk-browser-${randomUUID()}`;
const compose = ["compose", "--project-name", project, "--file", "docker-compose.yml"];
const options = {
    cwd: new URL("../../", import.meta.url),
    env: {...process.env, PRESSWERK_VERSION: project},
    stdio: "inherit"
};
const app = spawn("docker", [...compose, "up", "--build", "--pull", "never", "--abort-on-container-exit"], options);

app.on("error", error => console.error(error));
process.once("SIGTERM", () => app.kill("SIGTERM"));
app.once("close", (code, signal) => {
    const cleanup = spawnSync("docker", [...compose, "down", "--volumes", "--rmi", "all"], options);
    if (cleanup.error) {
        console.error(cleanup.error);
    }
    process.exitCode = (code ?? (signal === "SIGTERM" ? 0 : 1)) || (cleanup.status ?? 1);
});
