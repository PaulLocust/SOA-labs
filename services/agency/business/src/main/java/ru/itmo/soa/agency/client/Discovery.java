package ru.itmo.soa.agency.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;

import ru.itmo.soa.agency.service.AgencyException;

import java.io.StringReader;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

@ApplicationScoped
public class Discovery {
    private final HttpClient http =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private String url;
    private long expires;

    public synchronized String flats() {
        if (url != null && System.nanoTime() < expires) return url;
        try {
            var request =
                    HttpRequest.newBuilder(
                                    URI.create(
                                            System.getenv("CONSUL_URL")
                                                    + "/v1/health/service/flats?passing=true"))
                            .timeout(Duration.ofSeconds(3))
                            .GET()
                            .build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200)
                throw new IllegalStateException("Consul status " + response.statusCode());
            try (var reader = Json.createReader(new StringReader(response.body()))) {
                var nodes = reader.readArray();
                if (nodes.isEmpty()) throw new IllegalStateException("No healthy flats service");
                var service = nodes.getJsonObject(0).getJsonObject("Service");
                url =
                        "https://"
                                + service.getString("Address")
                                + ":"
                                + service.getInt("Port")
                                + "/api";
                expires = System.nanoTime() + Duration.ofSeconds(2).toNanos();
                return url;
            }
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new AgencyException(503, "Flats service discovery is unavailable");
        }
    }
}
