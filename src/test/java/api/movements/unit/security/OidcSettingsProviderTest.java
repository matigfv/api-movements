package api.movements.unit.security;

import api.movements.shared.config.IdentityProperties;
import api.movements.shared.security.OidcSettingsProvider;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class OidcSettingsProviderTest {

    private static final String STORED = """
            {"issuerUrl":"https://id.example.test","jwksUrl":"http://id.internal/certs","rolesClaim":"groups",
             "scope":"openid email","clients":{"movements":"my-movements"}}""";

    private final AtomicInteger calls = new AtomicInteger();
    private HttpServer identity;

    @BeforeEach
    void start() throws IOException {
        identity = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        identity.createContext("/v1/public/oidc", exchange -> {
            calls.incrementAndGet();
            var body = STORED.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        identity.start();
    }

    @AfterEach
    void stop() {
        identity.stop(0);
    }

    private OidcSettingsProvider provider() {
        var url = "http://127.0.0.1:" + identity.getAddress().getPort();
        var properties = IdentityProperties.builder()
                .baseUrl(url)
                .connectTimeout(Duration.ofSeconds(2))
                .readTimeout(Duration.ofSeconds(2))
                .build();
        return new OidcSettingsProvider(properties);
    }

    @Test
    void takesWhatIdentityStores() {
        var provider = provider();

        var token = provider.tokenSettings();
        var client = provider.clientSettings();

        assertThat(token.jwksUrl()).isEqualTo("http://id.internal/certs");
        assertThat(token.issuerUrl()).isEqualTo("https://id.example.test");
        assertThat(client.clientId()).isEqualTo("my-movements");
        assertThat(client.issuerUrl()).isEqualTo("https://id.example.test");
        assertThat(client.rolesClaim()).isEqualTo("groups");
        assertThat(calls).hasValue(1);
    }
}
