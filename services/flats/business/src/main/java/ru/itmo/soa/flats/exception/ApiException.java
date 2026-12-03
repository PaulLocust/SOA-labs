package ru.itmo.soa.flats.exception;

import jakarta.ejb.ApplicationException;

import java.util.List;
import java.util.stream.Collectors;

@ApplicationException(rollback = true)
public class ApiException extends RuntimeException {

    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(400, message);
    }

    public static ApiException missingParameters(List<String> names) {
        return badRequest(
                names.stream()
                        .map(name -> "Required parameter '" + name + "' is missing")
                        .collect(Collectors.joining("; ")));
    }

    public static ApiException notFound(String message) {
        return new ApiException(404, message);
    }

    public static ApiException unprocessable(String message) {
        return new ApiException(422, message);
    }

    public int getStatus() {
        return status;
    }
}
