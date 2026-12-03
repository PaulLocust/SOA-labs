package ru.itmo.soa.agency.service;

import ru.itmo.soa.agency.model.Flat;

@jakarta.enterprise.context.ApplicationScoped
public class AgencyService {
    @jakarta.ejb.EJB(
            lookup =
                    "java:global/agency-ear/agency-ejb/AgencyBean!ru.itmo.soa.agency.service.AgencyBusiness")
    AgencyBusiness business;

    public Flat findWithBalcony(String cheapest, String balcony) {
        return business.findWithBalcony(cheapest, balcony);
    }

    public Flat getMostExpensive(String a, String b, String c) {
        return business.getMostExpensive(a, b, c);
    }
}
