package utils.JDBC;

import java.io.IOException;
import java.net.*;
import java.nio.file.*;

/** No external service. Verify refusal before any managed files or migrations are created. */
public final class ManagedPortTest {
    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("managed-port-test");
        Path data = home.resolve("profile-b");
        var local = InetAddress.getByName("127.0.0.1");
        try (ServerSocket existing = new ServerSocket(0, 1, local);
             ServerSocket raft = new ServerSocket(0, 1, local)) {
            System.setProperty("database.type", "RQLITE_MANAGED");
            System.setProperty("rqlite.directory", data.toString());
            System.setProperty("rqlite.http.port", String.valueOf(existing.getLocalPort()));
            System.setProperty("rqlite.raft.port", String.valueOf(raft.getLocalPort()));
            try {
                DatabaseService.getInstance().initialize();
                throw new AssertionError("Unexpected attachment to occupied port");
            } catch (IOException expected) {
                if (!expected.getMessage().contains("127.0.0.1:" + existing.getLocalPort())) throw expected;
            }
            if (Files.exists(data) || DatabaseService.getInstance().isInitialized()
                    || JDBCDependencyHandler.getProcessId() >= 0)
                throw new AssertionError("Managed startup touched another store");
            System.out.println("PASS occupied loopback service rejected before store initialization");
        } finally {
            Files.deleteIfExists(home);
        }
    }
}
