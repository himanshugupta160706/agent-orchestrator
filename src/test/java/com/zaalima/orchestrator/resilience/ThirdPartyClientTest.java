package com.zaalima.orchestrator.resilience;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class ThirdPartyClientTest {
    @Test void returnsBodyForSuccessfulResponse() throws Exception {
        withServer(200, "ok", url -> assertEquals("ok", new ThirdPartyClient(url, Duration.ofSeconds(1), Duration.ofSeconds(1)).call()));
    }

    @Test void rejectsInvalidThirdPartyUrls() {
        assertThrows(IllegalArgumentException.class,
                () -> new ThirdPartyClient("file:///tmp/data", Duration.ofSeconds(1), Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new ThirdPartyClient("http://", Duration.ofSeconds(1), Duration.ofSeconds(1)));
    }

    @Test void treatsClientAndServerErrorsAsFailures() throws Exception {
        withServer(401, "unauthorized", url -> assertThrows(IOException.class,
                () -> new ThirdPartyClient(url, Duration.ofSeconds(1), Duration.ofSeconds(1)).call()));
        withServer(503, "unavailable", url -> assertThrows(IOException.class,
                () -> new ThirdPartyClient(url, Duration.ofSeconds(1), Duration.ofSeconds(1)).call()));
    }

    private static void withServer(int status, String body, CheckedConsumer<String> test) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/external", exchange -> {
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        try {
            test.accept("http://127.0.0.1:" + server.getAddress().getPort() + "/external");
        } finally {
            server.stop(0);
        }
    }

    @FunctionalInterface
    private interface CheckedConsumer<T> {
        void accept(T value) throws Exception;
    }
}
