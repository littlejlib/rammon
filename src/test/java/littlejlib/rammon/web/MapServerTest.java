package littlejlib.rammon.web;

import littlejlib.rammon.picture.Kind;
import littlejlib.rammon.picture.Node;
import org.junit.jupiter.api.Test;

import java.net.Socket;
import java.net.URI;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class MapServerTest {

    /** A raw socket, because HTTP clients will not send a false Host header. */
    static String ask(URI at, String method, String path, String headers) throws Exception {
        try (var socket = new Socket(at.getHost(), at.getPort())) {
            socket.getOutputStream().write((method + " " + path + " HTTP/1.1\r\n" + headers + "Connection: close\r\n\r\n").getBytes(UTF_8));
            return new String(socket.getInputStream().readAllBytes(), UTF_8);
        }
    }

    @Test void answersOnlyTheSecretAddressFromThisComputersOwnPage() throws Exception {
        var server = new MapServer(() -> Node.group("all", Kind.ALL, "", List.of(Node.leaf("a\"b", 5, Kind.APPS, ""))));
        try {
            var at = server.address();
            var host = "Host: " + at.getAuthority() + "\r\n";
            var data = ask(at, "GET", at.getPath() + "data", host);
            assertTrue(data.startsWith("HTTP/1.1 200") && data.contains("\"l\":\"a\\\"b\""), data);
            assertFalse(data.toLowerCase().contains("access-control-allow"), data);
            for (var refused : List.of(ask(at, "GET", "/data", host), ask(at, "GET", at.getPath() + "data", "Host: evil.example\r\n"),
                ask(at, "GET", at.getPath() + "data", host + "Origin: http://evil.example\r\n"), ask(at, "POST", at.getPath() + "data", host)))
                assertTrue(refused.startsWith("HTTP/1.1 403"), refused);
            assertTrue(ask(at, "GET", at.getPath() + "../x", host).startsWith("HTTP/1.1 404"));
        } finally { server.stop(); }
    }
}
