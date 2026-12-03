package ru.itmo.soa.agency.service;

import ru.itmo.soa.agency.model.Flat;

@jakarta.ejb.Remote
public interface AgencyBusiness {
    Flat findWithBalcony(String cheapest, String balcony);

    Flat getMostExpensive(String id1, String id2, String id3);
}
