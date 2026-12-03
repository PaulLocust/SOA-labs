package ru.itmo.soa.agency.service;

import ru.itmo.soa.agency.model.Flat;

import java.util.Optional;

public interface FlatsGateway {

    Optional<Flat> findFirstByBalconyOrderedByPrice(boolean balcony, boolean ascending);

    Optional<Flat> findById(long id);
}
