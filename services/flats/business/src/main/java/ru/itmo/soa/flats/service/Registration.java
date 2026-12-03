package ru.itmo.soa.flats.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.ejb.*;
import jakarta.json.Json;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;

@Singleton
@Startup
@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
public class Registration {
    private final HttpClient http =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final String consul = System.getenv("CONSUL_URL");
    private final String host = System.getenv("SERVICE_HOST");
    private final int port = Integer.getInteger("jboss.https.port", 8443);
    private final String id = "flats-" + port;

    @PostConstruct
    public void start() {
        register();
    }

    @Schedule(hour = "*", minute = "*", second = "*/15", persistent = false)
    public void register() {
        var check =
                Json.createObjectBuilder()
                        .add("HTTP", "https://" + host + ":" + port + "/api/flats?pageSize=1")
                        .add("Interval", "5s")
                        .add("Timeout", "2s")
                        .add("DeregisterCriticalServiceAfter", "1m");
        String body =
                Json.createObjectBuilder()
                        .add("ID", id)
                        .add("Name", "flats")
                        .add("Address", host)
                        .add("Port", port)
                        .add("Check", check)
                        .build()
                        .toString();
        send("register", body);
    }

    @PreDestroy
    public void stop() {
        send("deregister/" + id, "");
    }

    private void send(String path, String body) {
        try {
            var request =
                    HttpRequest.newBuilder(URI.create(consul + "/v1/agent/service/" + path))
                            .timeout(Duration.ofSeconds(3))
                            .header("Content-Type", "application/json")
                            .PUT(HttpRequest.BodyPublishers.ofString(body))
                            .build();
            var response = http.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() != 200)
                throw new IllegalStateException("Consul status " + response.statusCode());
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            java.util.logging.Logger.getLogger(getClass().getName())
                    .warning("Consul registration: " + e);
        }
    }
}
