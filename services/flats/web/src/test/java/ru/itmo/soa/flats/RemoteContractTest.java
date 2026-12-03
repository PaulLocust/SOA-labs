package ru.itmo.soa.flats;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import ru.itmo.soa.flats.contract.FlatRequest;
import ru.itmo.soa.flats.dto.FlatPage;
import ru.itmo.soa.flats.exception.ApiException;
import ru.itmo.soa.flats.model.*;

import java.io.*;

class RemoteContractTest {
    private static <T> T copy(T value) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        try (var in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (T) in.readObject();
        }
    }

    @Test
    void requestAndNestedResponseSurviveRemoteSerialization() throws Exception {
        var input =
                new FlatRequest(
                        "Test",
                        1.0,
                        2f,
                        50L,
                        100L,
                        true,
                        2L,
                        Furnish.NONE,
                        View.YARD,
                        Transport.FEW,
                        "House",
                        2000L,
                        null,
                        4L,
                        1);
        Flat flat = copy(input).toFlat();
        flat.setId(1L);
        flat.setCreationDate(new java.util.Date());
        var page = new FlatPage(0, 10, 1, 1, java.util.List.of(flat, flat).subList(0, 1));
        var actual = copy(page).getItems().get(0);
        assertEquals("House", actual.getHouse().getName());
        assertEquals(100, actual.getPrice());
        assertNotSame(flat, actual);
    }

    @Test
    void applicationErrorSurvivesRemoteSerialization() throws Exception {
        var error = copy(ApiException.unprocessable("Invalid area"));
        assertEquals(422, error.getStatus());
        assertEquals("Invalid area", error.getMessage());
    }
}
