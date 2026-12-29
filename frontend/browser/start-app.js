import {spawn, spawnSync} from "node:child_process";
import {randomUUID} from "node:crypto";

const project = `presswerk-browser-${randomUUID()}`;
const compose = ["compose", "--project-name", project, "--file", "docker-compose.yml"];
const options = {
    cwd: new URL("../../", import.meta.url),
    env: {...process.env, PRESSWERK_VERSION: project},
    stdio: "inherit"
};
const pull = spawnSync("docker", [...compose, "pull", "--policy", "missing", "db"], options);
if (pull.error || pull.status !== 0) {
    throw pull.error ?? new Error("Could not pull the PostgreSQL image");
}
const app = spawn("docker", [...compose, "up", "--build", "--pull", "never", "--abort-on-container-exit"], options);

app.on("error", error => console.error(error));
process.once("SIGTERM", () => app.kill("SIGTERM"));
app.once("close", (code, signal) => {
    const cleanup = spawnSync("docker", [...compose, "down", "--volumes"], options);
    if (cleanup.error) {
        console.error(cleanup.error);
    }
    spawnSync("docker", ["image", "rm",
        `ghcr.io/pklink/presswerk-backend:${project}`, `ghcr.io/pklink/presswerk-frontend:${project}`], options);
    process.exitCode = (code ?? (signal === "SIGTERM" ? 0 : 1)) || (cleanup.status ?? 1);
});
