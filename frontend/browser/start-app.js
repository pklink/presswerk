import {spawn} from "node:child_process";
import {mkdtempSync, rmSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
import {fileURLToPath} from "node:url";

const temp = mkdtempSync(join(tmpdir(), "presswerk-browser-"));
const executable = fileURLToPath(new URL("../../build/install/presswerk/bin/presswerk", import.meta.url));
const app = spawn(executable, [`--presswerk.database-path=${join(temp, "presswerk.db")}`], {
    env: {
        ...process.env,
        PRESSWERK_FRONTEND_DIST_DIRECTORY: fileURLToPath(new URL("../dist", import.meta.url))
    },
    stdio: "inherit"
});

app.on("error", error => console.error(error));
process.once("SIGTERM", () => app.kill("SIGTERM"));
app.once("close", (code, signal) => {
    rmSync(temp, {recursive: true, force: true});
    process.exitCode = code ?? (signal === "SIGTERM" ? 0 : 1);
});
