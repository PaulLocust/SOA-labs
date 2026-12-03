package ru.itmo.soa.agency.client;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.ClientBuilder;
import jakarta.ws.rs.client.WebTarget;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import ru.itmo.soa.agency.model.ApiError;
import ru.itmo.soa.agency.model.Flat;
import ru.itmo.soa.agency.model.FlatPage;
import ru.itmo.soa.agency.service.AgencyException;
import ru.itmo.soa.agency.service.FlatsGateway;

import java.io.InputStream;
import java.net.SocketTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

@ApplicationScoped
public class FlatsServiceClient implements FlatsGateway {

    private static final Logger log = Logger.getLogger(FlatsServiceClient.class.getName());

    private Client client;
    @jakarta.inject.Inject Discovery discovery;

    private WebTarget flats() {
        return client.target(discovery.flats()).path("flats");
    }

    @PostConstruct
    void init() {
        // RESTEasy по умолчанию создаёт пул соединений, поэтому один Client безопасно делить между
        // запросами
        client =
                ClientBuilder.newBuilder()
                        .sslContext(
                                sslContext(
                                        System.getProperty("flats.service.truststore"),
                                        System.getProperty(
                                                "flats.service.truststore.password", "")))
                        .connectTimeout(5, TimeUnit.SECONDS)
                        .readTimeout(15, TimeUnit.SECONDS)
                        .build();
    }

    @PreDestroy
    void close() {
        client.close();
    }

    @Override
    public Optional<Flat> findFirstByBalconyOrderedByPrice(boolean balcony, boolean ascending) {
        WebTarget target =
                flats().queryParam("balcony", balcony)
                        .queryParam("sort", "price," + (ascending ? "asc" : "desc"))
                        .queryParam("pageNumber", 0)
                        .queryParam("pageSize", 1);
        return call(
                target,
                response -> {
                    expectOk(response);
                    return response.readEntity(FlatPage.class).getItems().stream().findFirst();
                });
    }

    @Override
    public Optional<Flat> findById(long id) {
        return call(
                flats().path(Long.toString(id)),
                response -> {
                    if (response.getStatus() == Response.Status.NOT_FOUND.getStatusCode()) {
                        return Optional.empty();
                    }
                    expectOk(response);
                    return Optional.of(response.readEntity(Flat.class));
                });
    }

    private static <T> T call(WebTarget target, Function<Response, T> handler) {
        try (Response response = target.request(MediaType.APPLICATION_XML_TYPE).get()) {
            return handler.apply(response);
        } catch (ProcessingException e) {
            if (hasCause(e, SocketTimeoutException.class)) {
                throw new AgencyException(504, "Flats service did not respond in time", e);
            }
            log.log(Level.WARNING, "Flats service call failed", e);
            throw new AgencyException(503, "Flats service is unavailable", e);
        }
    }

    private static void expectOk(Response response) {
        if (response.getStatus() == Response.Status.OK.getStatusCode()) {
            return;
        }
        String details = "";
        try {
            ApiError error = response.readEntity(ApiError.class);
            if (error != null && error.getMessage() != null) {
                details = ": " + error.getMessage();
            }
        } catch (RuntimeException ignored) {
            // тело не в формате Error - сообщаем только код
        }
        throw new AgencyException(
                502, "Flats service responded with status " + response.getStatus() + details);
    }

    private static boolean hasCause(Throwable e, Class<? extends Throwable> type) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
        }
        return false;
    }

    private static SSLContext sslContext(String trustStorePath, String password) {
        try {
            if (trustStorePath == null) {
                return SSLContext.getDefault();
            }
            KeyStore trustStore = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(Path.of(trustStorePath))) {
                trustStore.load(in, password.toCharArray());
            }
            TrustManagerFactory tmf =
                    TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(trustStore);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, tmf.getTrustManagers(), null);
            return context;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot load trust store " + trustStorePath, e);
        }
    }
}
