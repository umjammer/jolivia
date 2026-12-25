package org.dyndns.jkiddo.logic.desk;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.json.JSONArray;
import org.json.JSONObject;


/**
 * Solves the "n" parameter of YouTube stream urls, urls are refused (403) without it.
 * <p>
 * the solver is <a href="https://github.com/yt-dlp/ejs">yt-dlp/ejs</a> bundled in yt-dlp,
 * run by <a href="https://deno.com">deno</a> without any permission, so nothing is sent to outside.
 * when YouTube changes the player and this stops working, update yt-dlp.
 * <p>
 * system properties
 * <ul>
 *  <li>{@code ytmusic.ejs} ... directory containing "lib.min.js" and "core.min.js", default is the one in yt-dlp</li>
 *  <li>{@code ytmusic.ytdlp} ... yt-dlp command path used for finding ejs, default is "yt-dlp"</li>
 *  <li>{@code ytmusic.deno} ... deno command path, default is "deno"</li>
 * </ul>
 */
class YouTubePlayerCipher {

    private static final Logger logger = System.getLogger(YouTubePlayerCipher.class.getName());

    private static final Pattern JS_URL = Pattern.compile("\"(?:jsUrl|PLAYER_JS_URL)\":\"([^\"]+)\"");
    private static final Pattern TIMESTAMP = Pattern.compile("(?:signatureTimestamp|sts):(\\d{5})");
    private static final Pattern N = Pattern.compile("(?<=[?&]n=)[^&]+");

    private static final Duration PLAYER_TTL = Duration.ofHours(1);
    private static final int SOLVER_TIMEOUT_SECONDS = 60;

    private final HttpClient client;
    private final String origin;
    private final String userAgent;

    private String playerUrl;
    private int signatureTimestamp;
    private Instant loaded = Instant.MIN;
    /** the player script, replaced by a much faster preprocessed one after the first solving */
    private String player;
    private boolean preprocessed;

    YouTubePlayerCipher(HttpClient client, String origin, String userAgent) {
        this.client = client;
        this.origin = origin;
        this.userAgent = userAgent;
    }

    /** the player and the request of a stream url must be the same version, pass this to the "player" endpoint */
    synchronized int getSignatureTimestamp() throws IOException, InterruptedException {
        if (Instant.now().isAfter(loaded.plus(PLAYER_TTL))) {
            String path = find(JS_URL, get(origin + "/"), "player url").replace("\\/", "/");
            String url = URI.create(origin + "/").resolve(path).toString();
            if (!url.equals(playerUrl)) {
                String script = get(url);
                signatureTimestamp = Integer.parseInt(find(TIMESTAMP, script, "signature timestamp"));
                player = script;
                preprocessed = false;
                playerUrl = url;
                logger.log(Level.DEBUG, "player: " + url);
            }
            loaded = Instant.now();
        }
        return signatureTimestamp;
    }

    /** @return url with the "n" parameter solved */
    synchronized String solve(String url) throws IOException, InterruptedException {
        Matcher matcher = N.matcher(url);
        if (!matcher.find()) return url;
        getSignatureTimestamp();
        String n = matcher.group();

        JSONObject input = new JSONObject()
                .put("requests", new JSONArray().put(new JSONObject()
                        .put("type", "n")
                        .put("challenges", new JSONArray().put(n))));
        if (preprocessed) {
            input.put("type", "preprocessed").put("preprocessed_player", player);
        } else {
            input.put("type", "player").put("player", player).put("output_preprocessed", true);
        }

        JSONObject output = new JSONObject(runSolver(input));
        if ("error".equals(output.optString("type"))) {
            throw new IOException("ejs: " + output.optString("error"));
        }
        JSONObject response = output.getJSONArray("responses").getJSONObject(0);
        if ("error".equals(response.optString("type"))) {
            throw new IOException("ejs: " + response.optString("error"));
        }
        String solved = response.getJSONObject("data").getString(n);

        String script = output.optString("preprocessed_player", "");
        if (!script.isEmpty()) {
            player = script;
            preprocessed = true;
        }
        return replaceN(url, solved);
    }

    static String replaceN(String url, String n) {
        return N.matcher(url).replaceFirst(Matcher.quoteReplacement(n));
    }

    /** same as yt-dlp yt_dlp/extractor/youtube/jsc/_builtin/ejs.py */
    private static String runSolver(JSONObject input) throws IOException, InterruptedException {
        Path ejs = findEjs();
        String script = Files.readString(ejs.resolve("lib.min.js")) + "\n" +
                "function require(name) { return (lib?.lib ?? lib)[name]; }\n" +
                Files.readString(ejs.resolve("core.min.js")) + "\n" +
                "console.log(JSON.stringify(jsc.default(" + input + ")));\n";

        Process process = new ProcessBuilder(System.getProperty("ytmusic.deno", "deno"), "run",
                "--ext=js", "--no-code-cache", "--no-prompt", "--no-remote", "--no-npm",
                "--no-lock", "--node-modules-dir=none", "--no-config", "-")
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
        process.onExit().orTimeout(SOLVER_TIMEOUT_SECONDS, TimeUnit.SECONDS).exceptionally(t -> process.destroyForcibly());
        try (OutputStream os = process.getOutputStream()) {
            os.write(script.getBytes(StandardCharsets.UTF_8));
        }
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exit = process.waitFor();
        if (exit != 0) {
            throw new IOException("deno failed: exit " + exit);
        }
        return output;
    }

    private static Path findEjs() throws IOException {
        String ejs = System.getProperty("ytmusic.ejs");
        if (ejs != null) return Path.of(ejs);

        // <prefix>/bin/yt-dlp -> <prefix>/[libexec/]lib/python*/site-packages/yt_dlp_ejs/yt/solver
        Path prefix = findCommand(System.getProperty("ytmusic.ytdlp", "yt-dlp")).toRealPath().getParent().getParent();
        for (String dir : new String[] {"libexec/lib", "lib"}) {
            Path lib = prefix.resolve(dir);
            if (!Files.isDirectory(lib)) continue;
            try (Stream<Path> pythons = Files.list(lib)) {
                var found = pythons.map(p -> p.resolve("site-packages/yt_dlp_ejs/yt/solver"))
                        .filter(p -> Files.exists(p.resolve("core.min.js")))
                        .findFirst();
                if (found.isPresent()) return found.get();
            }
        }
        throw new IOException("yt_dlp_ejs not found in " + prefix + ", set the system property ytmusic.ejs");
    }

    private static Path findCommand(String command) throws IOException {
        if (command.contains(File.separator)) return Path.of(command);
        for (String dir : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
            Path path = Path.of(dir, command);
            if (Files.isExecutable(path)) return path;
        }
        throw new IOException(command + " not found in PATH");
    }

    private String get(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("user-agent", userAgent)
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("server returned " + response.statusCode() + ": " + url);
        }
        return response.body();
    }

    private static String find(Pattern pattern, String text, String name) throws IOException {
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) throw new IOException(name + " not found");
        return matcher.group(1);
    }
}
