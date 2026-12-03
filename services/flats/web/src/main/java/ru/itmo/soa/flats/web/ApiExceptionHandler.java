package ru.itmo.soa.flats.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import ru.itmo.soa.flats.dto.ApiError;
import ru.itmo.soa.flats.exception.ApiException;
import ru.itmo.soa.flats.model.DateAdapter;
import ru.itmo.soa.flats.model.House;

import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.stream.Collectors;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Log log = LogFactory.getLog(ApiExceptionHandler.class);
    private static final JAXBContext ERROR_CONTEXT = createContext();

    @ExceptionHandler(ApiException.class)
    public void handleApiException(
            ApiException e, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        write(response, request, e.getStatus(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public void handleTypeMismatch(
            MethodArgumentTypeMismatchException e,
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {
        write(response, request, 400, invalidValue(e.getName(), e.getRequiredType()));
    }

    @ExceptionHandler(BindException.class)
    public void handleBindException(
            BindException e, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String message =
                e.getFieldErrors().stream()
                        .map(ApiExceptionHandler::invalidValue)
                        .collect(Collectors.joining("; "));
        write(response, request, 400, message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public void handleConstraintViolation(
            ConstraintViolationException e,
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {
        String message =
                e.getConstraintViolations().stream()
                        .map(ApiExceptionHandler::describe)
                        .sorted()
                        .collect(Collectors.joining("; "));
        write(response, request, 422, message);
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public void handleNotAcceptable(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        write(response, request, 406, "Only application/xml is supported");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public void handleMethodNotSupported(
            HttpRequestMethodNotSupportedException e,
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {
        if (e.getSupportedHttpMethods() != null) {
            response.setHeader(
                    HttpHeaders.ALLOW,
                    e.getSupportedHttpMethods().stream()
                            .map(HttpMethod::name)
                            .collect(Collectors.joining(", ")));
        }
        write(response, request, 405, "Method " + e.getMethod() + " is not supported for this URL");
    }

    @ExceptionHandler(Exception.class)
    public void handleOther(Exception e, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (e instanceof ErrorResponse error) {
            int status = error.getStatusCode().value();
            String message =
                    status == 404
                            ? "Resource " + request.getRequestURI() + " not found"
                            : error.getBody().getDetail();
            write(response, request, status, message);
            return;
        }
        log.error("Unexpected error: " + request.getMethod() + " " + request.getRequestURI(), e);
        write(response, request, 500, "Internal server error");
    }

    private static String invalidValue(FieldError error) {
        TypeMismatchException mismatch =
                error.contains(TypeMismatchException.class)
                        ? error.unwrap(TypeMismatchException.class)
                        : null;
        return invalidValue(error.getField(), mismatch == null ? null : mismatch.getRequiredType());
    }

    private static String invalidValue(String name, Class<?> type) {
        String prefix = "Parameter '" + name + "' ";
        if (type == null) {
            return prefix + "has an invalid value";
        }
        if (type.isEnum()) {
            return prefix
                    + "must be one of: "
                    + Arrays.stream(type.getEnumConstants())
                            .map(String::valueOf)
                            .collect(Collectors.joining(", "));
        }
        if (type == Boolean.class || type == boolean.class) {
            return prefix + "must be a boolean (true or false)";
        }
        if (type == Instant.class) {
            return prefix + "must be a date-time in ISO 8601 format, e.g. 2026-09-25T12:00:00Z";
        }
        if (type == Double.class || type == Float.class) {
            return prefix + "must be a number";
        }
        if (Number.class.isAssignableFrom(type) || type.isPrimitive()) {
            return prefix + "must be an integer";
        }
        return prefix + "has an invalid value";
    }

    private static String describe(ConstraintViolation<?> violation) {
        String field = violation.getPropertyPath().toString();
        if (violation.getRootBean() instanceof House) {
            field = "house." + field;
        }
        return "Field '" + field + "' " + violation.getMessage();
    }

    private static void write(
            HttpServletResponse response, HttpServletRequest request, int status, String message)
            throws IOException {
        ApiError error =
                new ApiError(
                        DateAdapter.format(Instant.now()),
                        status,
                        reasonPhrase(status),
                        message,
                        request.getRequestURI());
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_XML_VALUE);
        response.setCharacterEncoding("UTF-8");
        try {
            ERROR_CONTEXT.createMarshaller().marshal(error, response.getOutputStream());
        } catch (JAXBException e) {
            throw new IOException("Failed to write error response", e);
        }
    }

    private static String reasonPhrase(int status) {
        // в спецификации 422 называется по-старому: Unprocessable Entity
        if (status == 422) {
            return "Unprocessable Entity";
        }
        HttpStatus httpStatus = HttpStatus.resolve(status);
        return httpStatus == null ? "Error" : httpStatus.getReasonPhrase();
    }

    private static JAXBContext createContext() {
        try {
            return JAXBContext.newInstance(ApiError.class);
        } catch (JAXBException e) {
            throw new IllegalStateException(e);
        }
    }
}
