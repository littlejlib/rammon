package littlejlib.rammon.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import littlejlib.rammon.picture.Node;
import littlejlib.rammon.picture.win.BrowserPages;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Read-only, this computer only. The secret in the path keeps other web pages and programs that do not know it out;
 * the Host and Origin checks stop a web page that rebinds its own name to 127.0.0.1.
 */
public final class MapServer {

    static final Map<String, String> FILES = Map.of("", "index.html", "page.css", "page.css", "page.js", "page.js");
    static final Map<String, String> TYPES = Map.of("css", "text/css", "html", "text/html; charset=utf-8", "js", "text/javascript");

    final Supplier<Node> snapshot;
    final HttpServer server;
    final String prefix, host;
    volatile long lastRequest = System.nanoTime();

    public MapServer(Supplier<Node> snapshot) {
        this.snapshot = snapshot;
        var secret = new byte[16];
        new SecureRandom().nextBytes(secret);
        prefix = "/" + HexFormat.of().formatHex(secret) + "/";
        try { server = HttpServer.create(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}), 0), 16); }
        catch (IOException e) { throw new UncheckedIOException(e); }
        host = "127.0.0.1:" + server.getAddress().getPort();
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", this::handle);
        server.start();
    }

    public URI address() { return URI.create("http://" + host + prefix); }

    /** Returns, with the server stopped, once no page has asked for anything for this long. */
    public void awaitIdle(Duration idle) throws InterruptedException {
        while (System.nanoTime() - lastRequest < idle.toNanos()) Thread.sleep(1000);
        stop();
    }

    public void stop() { server.stop(0); }

    void handle(HttpExchange x) throws IOException {
        try (x) {
            var path = x.getRequestURI().getPath();
            var origin = x.getRequestHeaders().getFirst("Origin");
            if (!x.getRequestMethod().equals("GET") || !host.equals(x.getRequestHeaders().getFirst("Host"))
                || (origin != null && !origin.equals("http://" + host)) || !path.startsWith(prefix)) {
                x.sendResponseHeaders(403, -1);
                return;
            }
            lastRequest = System.nanoTime();
            var name = path.substring(prefix.length());
            if (name.equals("pages")) reply(x, "text/plain; charset=utf-8", (System.getProperty("os.name").startsWith("Mac")
                ? "naming browser pages is not available on a Mac yet" : BrowserPages.name()).getBytes(UTF_8));
            else if (name.equals("data")) reply(x, "application/json; charset=utf-8", TreeJson.of(snapshot.get()).getBytes(UTF_8));
            else if (FILES.containsKey(name)) file(x, FILES.get(name));
            else x.sendResponseHeaders(404, -1);
        }
    }

    /** The compiled page only defines main; calling it here saves a second script file and any inline script. */
    static byte[] started(byte[] script) { return (new String(script, UTF_8) + "\nmain([]);\n").getBytes(UTF_8); }

    void file(HttpExchange x, String name) throws IOException {
        try (var in = MapServer.class.getResourceAsStream("/littlejlib/rammon/web/" + name)) {
            if (in == null) x.sendResponseHeaders(404, -1);
            else if (name.endsWith(".js")) reply(x, TYPES.get("js"), started(in.readAllBytes()));
            else reply(x, TYPES.get(name.substring(name.lastIndexOf('.') + 1)), in.readAllBytes());
        }
    }

    static void reply(HttpExchange x, String type, byte[] body) throws IOException {
        var h = x.getResponseHeaders();
        h.set("Content-Type", type);
        h.set("Cache-Control", "no-store");
        h.set("Referrer-Policy", "no-referrer");
        h.set("X-Content-Type-Options", "nosniff");
        h.set("Cross-Origin-Resource-Policy", "same-origin");
        h.set("Content-Security-Policy", "default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'");
        x.sendResponseHeaders(200, body.length);
        x.getResponseBody().write(body);
    }
}
