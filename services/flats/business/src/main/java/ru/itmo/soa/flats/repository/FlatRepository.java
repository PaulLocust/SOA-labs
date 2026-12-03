package ru.itmo.soa.flats.repository;

import jakarta.ejb.*;

import ru.itmo.soa.flats.model.Flat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

@Singleton
@Lock(LockType.WRITE)
@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
public class FlatRepository {

    private final Map<Long, Flat> flats = new TreeMap<>();
    private long nextId = 1;

    public Flat insert(Flat flat) {
        Flat stored = flat.copy();
        stored.setId(nextId++);
        flats.put(stored.getId(), stored);
        return stored.copy();
    }

    public Flat mutate(long id, java.util.function.UnaryOperator<Flat> operation) {
        Flat current = flats.get(id);
        if (current == null)
            throw ru.itmo.soa.flats.exception.ApiException.notFound(
                    "Flat with id " + id + " not found");
        Flat changed = operation.apply(current.copy());
        flats.put(id, changed.copy());
        return changed.copy();
    }

    public Optional<Flat> findById(long id) {
        return Optional.ofNullable(flats.get(id)).map(Flat::copy);
    }

    public List<Flat> findAll() {
        return flats.values().stream().map(Flat::copy).toList();
    }

    public boolean deleteById(long id) {
        return flats.remove(id) != null;
    }

    public long deleteIf(Predicate<Flat> predicate) {
        int before = flats.size();
        flats.values().removeIf(predicate);
        return before - flats.size();
    }
}
