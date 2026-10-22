package ru.itmo.soa.agency.service;

import ru.itmo.soa.agency.model.Flat;

import java.util.Optional;

/** API первого сервиса; интерфейс позволяет тестировать логику агентства без сети. */
public interface FlatsGateway {

    Optional<Flat> findFirstByBalconyOrderedByPrice(boolean balcony, boolean ascending);

    Optional<Flat> findById(long id);
}
