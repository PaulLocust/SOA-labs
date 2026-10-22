package ru.itmo.soa.flats.exception;

import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.stream.Collectors;

public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    public static ApiException missingParameters(List<String> names) {
        return badRequest(names.stream()
                .map(name -> "Required parameter '" + name + "' is missing")
                .collect(Collectors.joining("; ")));
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, message);
    }

    public static ApiException unprocessable(String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }

    public HttpStatus getStatus() {
        return status;
    }
}
