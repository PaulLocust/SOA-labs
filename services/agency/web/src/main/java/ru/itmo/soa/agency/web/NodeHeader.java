package ru.itmo.soa.agency.web;

@jakarta.ws.rs.ext.Provider
public class NodeHeader implements jakarta.ws.rs.container.ContainerResponseFilter {
    public void filter(
            jakarta.ws.rs.container.ContainerRequestContext request,
            jakarta.ws.rs.container.ContainerResponseContext response) {
        response.getHeaders().putSingle("X-Node-ID", System.getenv("SERVICE_HOST"));
    }
}
