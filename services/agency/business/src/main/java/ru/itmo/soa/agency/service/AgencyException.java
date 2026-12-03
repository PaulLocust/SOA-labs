package ru.itmo.soa.agency.service;

@jakarta.ejb.ApplicationException(rollback = true)
public class AgencyException extends RuntimeException {
    private final int status;

    public AgencyException(int status, String message) {
        super(message);
        this.status = status;
    }

    public AgencyException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public static AgencyException badRequest(String message) {
        return new AgencyException(400, message);
    }

    public static AgencyException notFound(String message) {
        return new AgencyException(404, message);
    }

    public static AgencyException unprocessable(String message) {
        return new AgencyException(422, message);
    }

    public int getStatus() {
        return status;
    }
}
