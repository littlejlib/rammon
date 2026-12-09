// Serves a folder over https on localhost:8443 for the update test. Arguments: folder, PKCS12 file (password "test").
import com.sun.net.httpserver.*;
import javax.net.ssl.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.security.KeyStore;

void main(String[] args) throws Exception {
    var root = Path.of(args[0]).toRealPath();
    var password = "test".toCharArray();
    var keys = KeyStore.getInstance("PKCS12");
    try (var in = new FileInputStream(args[1])) { keys.load(in, password); }
    var factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
    factory.init(keys, password);
    var tls = SSLContext.getInstance("TLS");
    tls.init(factory.getKeyManagers(), null, null);
    var server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 8443), 16);
    server.setHttpsConfigurator(new HttpsConfigurator(tls));
    server.createContext("/", x -> {
        try (x) {
            var file = root.resolve(x.getRequestURI().getPath().substring(1)).normalize();
            IO.println(x.getRequestMethod() + " " + x.getRequestURI());
            if (!file.startsWith(root) || !Files.isRegularFile(file)) { x.sendResponseHeaders(404, -1); return; }
            var head = x.getRequestMethod().equals("HEAD");
            x.sendResponseHeaders(200, head ? -1 : Files.size(file));
            if (!head) Files.copy(file, x.getResponseBody());
        }
    });
    server.start();
}
