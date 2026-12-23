import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

class Release {
    private static final Path VERSION_FILE = Path.of("gradle.properties");
    private static final Pattern VERSION = Pattern.compile("^version=(\\d+)\\.(\\d+)\\.(\\d+)(-dev)?$", Pattern.MULTILINE);

    public static void main(String[] args) throws IOException, InterruptedException {
        require(args.length == 1, "Usage: mise run release -- patch|minor|major");
        requireCleanTree();
        String properties = Files.readString(VERSION_FILE);
        var version = VERSION.matcher(properties);
        require(version.find(), "Expected a version like 0.1.0 or 0.1.1-dev in gradle.properties.");

        int major = Integer.parseInt(version.group(1));
        int minor = Integer.parseInt(version.group(2));
        int patch = Integer.parseInt(version.group(3));
        switch (args[0]) {
            case "major" -> {
                major++;
                minor = 0;
                patch = 0;
            }
            case "minor" -> {
                minor++;
                patch = 0;
            }
            case "patch" -> {
                if (version.group(4) == null) {
                    patch++;
                }
            }
            default -> throw new IllegalArgumentException("Expected patch, minor, or major.");
        }

        String release = major + "." + minor + "." + patch;
        String tag = "v" + release;
        String nextDev = major + "." + minor + "." + (patch + 1) + "-dev";
        String head = gitOutput("rev-parse", "HEAD");
        require(gitOutput("tag", "--list", tag).isEmpty(), "Tag " + tag + " already exists.");
        run("./gradlew", "check");
        requireCleanTree();
        require(gitOutput("rev-parse", "HEAD").equals(head), "HEAD changed while release checks were running.");
        require(gitOutput("tag", "--list", tag).isEmpty(), "Tag " + tag + " already exists.");

        commitVersion(version.replaceFirst("version=" + release), "chore: release " + tag);
        run("git", "tag", "-a", tag, "-m", "Release " + tag);
        commitVersion(version.replaceFirst("version=" + nextDev), "chore: start " + nextDev + " development");
        System.out.println("Created " + tag + "; now on " + nextDev + ". Push the commits and tag when ready.");
    }

    private static void commitVersion(String properties, String message) throws IOException, InterruptedException {
        Files.writeString(VERSION_FILE, properties);
        run("git", "commit", "-m", message, "--only", "--", VERSION_FILE.toString());
    }

    private static void requireCleanTree() throws IOException, InterruptedException {
        require(gitOutput("status", "--porcelain").isEmpty(), "Commit or stash all changes before releasing.");
    }

    private static String gitOutput(String... args) throws IOException, InterruptedException {
        var command = new String[args.length + 1];
        command[0] = "git";
        System.arraycopy(args, 0, command, 1, args.length);
        var process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        String output;
        try (var input = process.getInputStream()) {
            output = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        require(process.waitFor() == 0, String.join(" ", command) + " failed.");
        return output.strip();
    }

    private static void run(String... command) throws IOException, InterruptedException {
        var process = new ProcessBuilder(command).inheritIO().start();
        int status = process.waitFor();
        require(status == 0, String.join(" ", command) + " failed (exit " + status + ").");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
